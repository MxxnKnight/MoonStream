package com.moon.moonstream.server

import com.moon.moonstream.util.AppLog

import android.content.Context
import android.util.Log
import com.moon.moonstream.BuildConfig
import com.moon.moonstream.backend.MoonStreamBackend
import com.moon.moonstream.index.db.MediaItemEntity
import com.moon.moonstream.index.db.MsDatabase
import com.moon.moonstream.index.db.StreamFileEntity
import com.moon.moonstream.index.db.SubtitleFileEntity
import com.moon.moonstream.index.StremioIds
import com.moon.moonstream.index.parse.SplitFiles
import com.moon.moonstream.index.parse.ZipStream
import com.moon.moonstream.index.scan.ScanPrefs
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * Phase 4 (hardened): embedded Stremio addon HTTP server backed by the real
 * Room library — no fake data anywhere in the response path.
 *
 * Two sockets (per PLAN.md): the ADDON port serves manifest/catalog/meta/
 * stream-list/subtitle-list JSON; the STREAM port serves the same routes plus
 * the actual file bytes (/stream/file/…, /sub/…). Stremio only ever sees URLs
 * built with the stream port for bytes.
 *
 * Stremio id scheme: "ms_<mediaDbId>" for titles, "ms_<mediaDbId>:<s>:<e>"
 * for episodes. /meta also accepts raw IMDb ids ("tt1234567").
 */
class MoonStreamServer(
    appContext: Context,
    private val backend: MoonStreamBackend,
    private val addonPort: Int,
    private val streamPort: Int,
) {
    private val appContext = appContext.applicationContext
    private val db by lazy { MsDatabase.get(appContext) }

    private var addonSocket: ServerSocket? = null
    private var streamSocket: ServerSocket? = null
    private var executor = Executors.newFixedThreadPool(8)
    @Volatile
    private var running = false

    fun isRunning(): Boolean = running

    @Synchronized
    fun start(): Boolean {
        if (running) return true
        return try {
            if (executor.isShutdown) executor = Executors.newFixedThreadPool(8)
            // Set BEFORE bind: acceptor threads check `running` in their loop,
            // and if they wake before this flag is set they exit silently —
            // leaving a "running" but deaf server (moon's 2026-11-02 timeouts).
            running = true
            addonSocket = bind(addonPort, "addon")
            streamSocket = bind(streamPort, "stream")
            Log.i(TAG, "Server started: addon=$addonPort stream=$streamPort")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start server", e)
            stop()
            false
        }
    }

    private fun bind(port: Int, name: String): ServerSocket {
        val socket = ServerSocket(port, 50, InetAddress.getByName("0.0.0.0"))
        thread(name = "MoonStream-$name-acceptor", isDaemon = true) {
            while (running && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    executor.execute { handleClient(client) }
                } catch (e: Exception) {
                    if (!running) break
                    Log.e(TAG, "Error accepting $name connection", e)
                }
            }
        }
        return socket
    }

    @Synchronized
    fun stop() {
        if (!running && addonSocket == null && streamSocket == null) return
        running = false
        try { addonSocket?.close() } catch (_: Exception) {}
        try { streamSocket?.close() } catch (_: Exception) {}
        addonSocket = null
        streamSocket = null
        try { executor.shutdownNow() } catch (_: Exception) {}
        Log.i(TAG, "Server stopped")
    }

    fun addonManifestUrl(): String = "http://${getLocalIpAddress()}:$addonPort/manifest.json"
    fun streamBaseUrl(): String = "http://${getLocalIpAddress()}:$streamPort"

    // ------------------------------------------------------------------ HTTP

    private fun handleClient(client: Socket) {
        try {
            client.soTimeout = 15000
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
            val output = client.getOutputStream()

            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawPath = parts[1]
            val path = URLDecoder.decode(rawPath.substringBefore("?"), "UTF-8")
            val reqStart = System.currentTimeMillis()
            val clientIp = try { client.inetAddress?.hostAddress ?: "?" } catch (e: Exception) { "?" }

            // Read headers (we only care about Range).
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
                val idx = line.indexOf(':')
                if (idx > 0) headers[line.substring(0, idx).trim().lowercase()] =
                    line.substring(idx + 1).trim()
            }

            if (method == "OPTIONS") {
                sendResponse(output, 204, "No Content", "text/plain", ByteArray(0))
                return
            }
            val headOnly = method == "HEAD"
            if (method != "GET" && !headOnly) {
                sendJson(output, 405, JSONObject().put("error", "Method Not Allowed").toString(), headOnly)
                return
            }

            when {
                path == "/" || path == "/manifest.json" ->
                    sendJson(output, 200, buildManifest().toString(), headOnly)
                path.startsWith("/catalog/") ->
                    sendJson(output, 200, handleCatalog(path).toString(), headOnly)
                path.startsWith("/meta/") ->
                    sendJson(output, 200, handleMeta(path).toString(), headOnly)
                path.startsWith("/stream/") && !path.startsWith("/stream/file/") ->
                    sendJson(output, 200, handleStreamList(path).toString(), headOnly)
                path.startsWith("/subtitles/") ->
                    sendJson(output, 200, handleSubtitles(path).toString(), headOnly)
                path.startsWith("/stream/file/") ->
                    serveMediaBytes(output, path.removePrefix("/stream/file/"), headers, headOnly)
                path.startsWith("/stream/direct/") ->
                    serveDirectBytes(output, path.removePrefix("/stream/direct/"), headers, headOnly)
                path.startsWith("/sub/") ->
                    serveSubtitleBytes(
                        output, path.removePrefix("/sub/"), headOnly,
                        delayMs = queryLong(rawPath, "delayMs"),
                    )
                else ->
                    sendJson(output, 404, JSONObject().put("error", "Not Found").toString(), headOnly)
            }
            // Detailed request log (moon's pick #2, 2026-11-01).
            val elapsed = System.currentTimeMillis() - reqStart
            AppLog.i("SERVER", "$method $path <- $clientIp (${elapsed}ms)")
        } catch (e: Exception) {
            // Never leak stack traces to the client; log locally.
            Log.e(TAG, "Error handling client request", e)
        } finally {
            try { client.close() } catch (_: Exception) {}
        }
    }

    // ---------------------------------------------------------- addon routes

    private fun buildManifest(): JSONObject {
        val catalogs = JSONArray()
        // Show catalogs toggle (moon's 2026-11-18): when off, the addon
        // offers no browsable rows — search still works (each catalog
        // declares the search extra, and search doesn't need the manifest
        // to list it). Clients cache the manifest, so a toggle change
        // needs the addon re-added in Stremio/Nuvio to show.
        if (ScanPrefs.showCatalogs(appContext)) {
            catalogs.put(catalogJson("movie", "moonstream_movies", "MoonStream Movies"))
            catalogs.put(catalogJson("series", "moonstream_series", "MoonStream Series"))
            catalogs.put(catalogJson("series", "moonstream_anime", "MoonStream Anime"))
            catalogs.put(catalogJson("series", "moonstream_dramas", "MoonStream Dramas"))
            catalogs.put(catalogJson("movie", "moonstream_custom_movies", "MoonStream Custom Movies"))
            catalogs.put(catalogJson("series", "moonstream_custom_series", "MoonStream Custom Shows"))
            // Latest and Popular rows (moon's 2026-11-18): newest first by
            // updatedAt, most-played first by watch count. Typed per
            // Stremio's one-type-per-catalog rule.
            if (ScanPrefs.showLatestPopular(appContext)) {
                catalogs.put(catalogJson("movie", "moonstream_latest_movies", "MoonStream Latest Movies"))
                catalogs.put(catalogJson("series", "moonstream_latest_series", "MoonStream Latest Series"))
                catalogs.put(catalogJson("movie", "moonstream_popular_movies", "MoonStream Popular Movies"))
                catalogs.put(catalogJson("series", "moonstream_popular_series", "MoonStream Popular Series"))
            }
        }
        return JSONObject()
            .put("id", "org.moonstream.addon")
            .put("version", BuildConfig.VERSION_NAME)
            .put("name", "MoonStream")
            .put("description", "Personal Telegram media library")
            .put("resources", JSONArray(listOf("catalog", "meta", "stream", "subtitles")))
            .put("types", JSONArray(listOf("movie", "series")))
            .put("catalogs", catalogs)
            // tt = real IMDb IDs, tg = stable synthetic IDs for everything
            // else (Telegram-Stremio scheme — this is what lets clients like
            // Nuvio accept and route our items), ms_ = legacy MoonStream IDs.
            .put("idPrefixes", JSONArray(listOf("tt", "tg", "ms_")))
    }

    /** One catalog entry. Every catalog declares the search extra, so
     *  Stremio/Nuvio can search this library (moon's 2026-11-13). */
    private fun catalogJson(type: String, id: String, name: String): JSONObject =
        JSONObject()
            .put("type", type)
            .put("id", id)
            .put("name", name)
            .put(
                "extra",
                JSONArray().put(
                    JSONObject().put("name", "search").put("isRequired", false),
                ),
            )

    /** /catalog/{movie|series}/{id}[/search=QUERY].json */
    private fun handleCatalog(path: String): JSONObject {
        val trimmed = path.removePrefix("/catalog/").removeSuffix(".json")
        val segments = trimmed.split("/")
        val type = segments.getOrNull(0).orEmpty()
        val id = segments.getOrNull(1).orEmpty()
        // Stremio search: /catalog/{type}/{id}/search=QUERY.json (path is
        // already URL-decoded by handleClient).
        val search = segments.drop(2)
            .firstOrNull { it.startsWith("search=") }
            ?.removePrefix("search=")
            ?.trim()
            .orEmpty()
        val isLatest = id == "moonstream_latest_movies" || id == "moonstream_latest_series"
        val isPopular = id == "moonstream_popular_movies" || id == "moonstream_popular_series"
        // Popular order comes from play counts; Latest rides listVisible's
        // updatedAt DESC order. Both capped at 100 — a "latest" row with
        // 20k entries is no row at all.
        val popularIds = if (isPopular) {
            runBlocking { db.watchProgressDao().popularMediaIds(100) }
        } else emptyList()
        val items = runBlocking {
            db.mediaDao().listVisible().filter { m ->
                val inCatalog = when (id) {
                    "moonstream_movies" -> m.type == "movie"
                    "moonstream_series" -> m.type == "series" && !isDrama(m)
                    "moonstream_anime" -> m.type == "anime"
                    "moonstream_dramas" -> isDrama(m)
                    "moonstream_custom_movies" -> m.isCustom && m.type == "movie"
                    "moonstream_custom_series" -> m.isCustom && m.type != "movie"
                    "moonstream_latest_movies" -> m.type == "movie"
                    "moonstream_latest_series" -> m.type != "movie"
                    "moonstream_popular_movies" -> m.type == "movie"
                    "moonstream_popular_series" -> m.type != "movie"
                    // Fallback for old clients that request by type only:
                    else -> if (type == "series") (m.type == "series" || m.type == "anime") else m.type == "movie"
                }
                inCatalog && matchesSearch(m.title, search)
            }.let { list ->
                when {
                    isPopular -> list.filter { it.id in popularIds }
                        .sortedBy { popularIds.indexOf(it.id) }
                    isLatest -> list.take(100)
                    else -> list
                }
            }
        }
        val metas = JSONArray()
        for (m in items) metas.put(metaJson(m))
        return JSONObject().put("metas", metas)
    }

    /** Drama = a series in Korean, Chinese, Japanese or Thai — the same rule
     *  the stats screen's By-type split uses (WatchStatsLoader). Only
     *  entries with a saved language qualify, so this catalog looks thin
     *  until older entries are refreshed or rescanned. */
    private fun isDrama(m: MediaItemEntity): Boolean =
        m.type == "series" && m.originalLanguage in DRAMA_LANGS

    /** Title search: plain substring, plus a normalized pass so "biggboss"
     *  still finds "Bigg Boss" and punctuation/spacing differences don't
     *  matter. Blank query matches everything. */
    private fun matchesSearch(title: String, query: String): Boolean {
        if (query.isBlank()) return true
        if (title.contains(query, ignoreCase = true)) return true
        val normTitle = com.moon.moonstream.index.parse.normalizeTitle(title)
        val normQuery = com.moon.moonstream.index.parse.normalizeTitle(query)
        return normQuery.isNotBlank() && normTitle.contains(normQuery)
    }

    /** /meta/{movie|series}/{id}.json — id is tt... / tg... [:s:e], or legacy ms_<dbId>[:s:e]. */
    private fun handleMeta(path: String): JSONObject {
        val trimmed = path.removePrefix("/meta/").removeSuffix(".json")
        val rawId = trimmed.split("/").getOrNull(1).orEmpty()
        val media = runBlocking { resolveMedia(rawId) }
        if (media == null) return JSONObject().put("meta", JSONObject())

        val meta = metaJson(media)
        val sid = StremioIds.forMedia(media)
        val files = runBlocking { db.streamDao().listByMedia(media.id) }
        val videos = JSONArray()
        if (media.type == "movie") {
            for (f in files) {
                videos.put(JSONObject()
                    .put("id", sid)
                    .put("title", f.fileName)
                    .put("released", ""))
            }
        } else {
            val episodes = files
                .filter { it.season != null && it.episode != null }
                .groupBy { it.season!! to it.episode!! }
                .toSortedMap(compareBy({ it.first }, { it.second }))
            for ((se, _) in episodes) {
                val (s, e) = se
                videos.put(JSONObject()
                    .put("id", "$sid:$s:$e")
                    .put("title", if (s == 1) "Episode $e" else "S${s} E$e")
                    .put("season", s)
                    .put("episode", e))
            }
        }
        meta.put("videos", videos)
        return JSONObject().put("meta", meta)
    }

    /** /stream/{movie|series}/{id}.json - id is tt... / tg... [:s:e], or legacy ms_<dbId>[:s:e]. */
    private fun handleStreamList(path: String): JSONObject {
        val trimmed = path.removePrefix("/stream/").removeSuffix(".json")
        val rawId = trimmed.split("/").getOrNull(1).orEmpty()
        val streams = JSONArray()
        val media = runBlocking { resolveMedia(rawId) } ?: return JSONObject().put("streams", streams)
        val (season, episode) = parseSeasonEpisode(rawId)
        val files = runBlocking { db.streamDao().listByMedia(media.id) }
            .filter { f ->
                if (season != null && episode != null) f.season == season && f.episode == episode
                else true
            }

        // Group split parts (.001, .002, etc.) so they stream as a joined single stream
        val groups = files.groupBy { f ->
            val base = SplitFiles.baseName(f.fileName)
            "$base|${f.season ?: ""}|${f.episode ?: ""}"
        }

        val base = streamBaseUrl()
        for ((_, groupFiles) in groups) {
            val sorted = SplitFiles.sortParts(groupFiles)
            val first = sorted.first()
            val isSplit = sorted.size > 1 || SplitFiles.isSplitPart(first.fileName)
            val totalSize = sorted.sumOf { it.fileSize }

            val label = buildString {
                append(media.title)
                if (isSplit) append(" [MULTI-PART ${sorted.size} files]")
                else if (first.quality.isNotBlank()) append(" [${first.quality}]")
                append(" (${formatSize(totalSize)})")
            }

            streams.put(JSONObject()
                .put("name", "MoonStream")
                .put("title", label)
                .put("url", "$base/stream/file/${media.id}/${first.id}"))
        }
        return JSONObject().put("streams", streams)
    }
    private fun handleSubtitles(path: String): JSONObject {
        val trimmed = path.removePrefix("/subtitles/").removeSuffix(".json")
        val rawId = trimmed.split("/").getOrNull(1).orEmpty()
        val subs = JSONArray()
        val media = runBlocking { resolveMedia(rawId) } ?: return JSONObject().put("subtitles", subs)
        val (season, episode) = parseSeasonEpisode(rawId)
        val list = runBlocking { db.subtitleDao().listByMedia(media.id) }
            .filter { s ->
                if (season != null && episode != null) s.season == season && s.episode == episode
                else true
            }
        val base = streamBaseUrl()
        for (s in list) {
            subs.put(JSONObject()
                .put("id", s.id.toString())
                .put("url", "$base/sub/${s.id}")
                .put("lang", stremioLang(s.language)))
        }
        return JSONObject().put("subtitles", subs)
    }

    // ---------------------------------------------------------- byte routes

    /** GET/HEAD /stream/file/{mediaId}/{fileId} — real bytes via the backend, HTTP Range aware. Supports joined .001 split files. */
    private fun serveMediaBytes(output: OutputStream, rest: String, headers: Map<String, String>, headOnly: Boolean) {
        val parts = rest.split("/")
        val mediaId = parts.getOrNull(0)?.toLongOrNull() ?: 0L
        val fileId = parts.getOrNull(1)?.toLongOrNull()
        if (fileId == null) { sendJson(output, 400, errJson("Bad file id").toString(), headOnly); return }
        val targetFile = runBlocking { db.streamDao().getById(fileId) }
        if (targetFile == null) { sendJson(output, 404, errJson("File not found").toString(), headOnly); return }

        // Determine if targetFile is part of a split sequence (.001, .002, etc.)
        val allMediaFiles = runBlocking { db.streamDao().listByMedia(mediaId) }
        val sequence = SplitFiles.sequenceFor(allMediaFiles, targetFile)

        val isSplit = sequence.size > 1
        val partsList = if (isSplit) sequence else listOf(targetFile)
        val joinedTotal = partsList.sumOf { it.fileSize }
        if (joinedTotal <= 0) { sendJson(output, 502, errJson("Unknown file size").toString(), headOnly); return }

        // Zip-aware playback (moon's 2026-11-18): a STORED .zip's video
        // streams from its data offset inside the joined archive — the same
        // probe the in-app player uses. The client (Nuvio, mpvRx, Stremio)
        // sees only the video: its size, its MIME, its byte ranges.
        // Compressed/unreadable zips serve plain, as today.
        var zipOffset = 0L
        var total = joinedTotal
        var innerMime: String? = null
        // Zip by name OR by first bytes — the same ..._mkv_zip.001
        // blind spot as the player (moon's 2026-11-29 Thuruppu Gulan
        // bug): the name check alone never ran the probe, so external
        // players got raw archive bytes too.
        val zipByName = ZipStream.isZipArchive(SplitFiles.baseName(targetFile.fileName))
        val zipByMagic = if (zipByName) false else try {
            ZipStream.isZipMagic(readJoinedRange(partsList, 0L, 4))
        } catch (e: Exception) {
            false
        }
        if (zipByName || zipByMagic) {
            val first = partsList.first()
            val key = "${first.channelId}:${first.messageId}:$joinedTotal"
            val probe = try {
                ZipStream.probeCached(key, joinedTotal, partsList.map { it.fileSize }) { off, len ->
                    readJoinedRange(partsList, off, len)
                }
            } catch (e: Exception) {
                AppLog.w("SERVER", "zip probe failed for ${targetFile.fileName}: ${e.message}")
                ZipStream.Probe.Unreadable
            }
            if (probe is ZipStream.Probe.Playable) {
                zipOffset = probe.info.dataOffset
                total = probe.info.videoSize
                innerMime = mimeFor(probe.info.innerName)
                AppLog.i(
                    "SERVER",
                    "zip stream '${targetFile.fileName}': inner '${probe.info.innerName}' " +
                        "at +$zipOffset, ${total / (1024 * 1024)} MB",
                )
            }
        }

        val range = parseRange(headers["range"], total)
        val start = range?.first ?: 0L
        val end = range?.second ?: (total - 1)
        if (start >= total || end < start) {
            sendResponse(output, 416, "Range Not Satisfiable", "text/plain", ByteArray(0),
                extraHeaders = mapOf("Content-Range" to "bytes */$total"))
            return
        }
        val length = (end - start + 1).coerceAtMost(total - start)
        val mime = innerMime ?: mimeFor(targetFile.fileName)
        // Detailed stream log (moon's pick #2).
        AppLog.i(
            "STREAM",
            "Serving '${targetFile.fileName}' " +
                "bytes $start-$end/${total} (${length / 1024 / 1024} MB) " +
                (if (isSplit) "[split x${partsList.size}] " else "") +
                (if (zipOffset > 0) "[zip +$zipOffset] " else "") +
                "mime=$mime",
        )
        val extra = mutableMapOf(
            "Accept-Ranges" to "bytes",
            "Content-Type" to mime,
        )
        val status = if (range != null) {
            extra["Content-Range"] = "bytes $start-$end/$total"
            206 to "Partial Content"
        } else 200 to "OK"

        if (headOnly) {
            sendResponse(output, status.first, status.second, mime, ByteArray(0),
                contentLengthOverride = length, extraHeaders = extra)
            return
        }
        // Storage janitor (moon's 2026-11-20): serving downloads these
        // parts into TDLib's dir — remember them so the idle sweep can
        // drop their Telegram copies once playback has been quiet.
        // Active serves are counted too (moon's 2026-11-25): when the
        // last client leaves, the copies drop at once (see endServe
        // in the finally below) instead of waiting for the sweep.
        partsList.forEach { ServedFiles.beginServe(it.channelId, it.messageId) }
        ServedFiles.maybeSweep()
        try {
            val header = buildHeader(status.first, status.second, mime, length, extra)
            output.write(header.toString().toByteArray(Charsets.UTF_8))

            // Helper to read bytes across split boundaries. globalOffset is
            // a VIRTUAL (video) offset — the zip offset shifts it into the
            // joined archive's real coordinates (0 for non-zips).
            fun readGlobalRange(globalOffset: Long, requestSize: Int): ByteArray {
                val realOffset = globalOffset + zipOffset
                var currentGlobal = 0L
                for (p in partsList) {
                    val partStart = currentGlobal
                    val partEnd = currentGlobal + p.fileSize
                    if (realOffset >= partStart && realOffset < partEnd) {
                        val offsetInPart = realOffset - partStart
                        val availableInPart = (p.fileSize - offsetInPart).coerceAtMost(requestSize.toLong()).toInt()
                        val bytes = runBlocking {
                            backend.readFileRange(p.channelId, p.messageId, offsetInPart, availableInPart)
                        }
                        return bytes
                    }
                    currentGlobal += p.fileSize
                }
                return ByteArray(0)
            }

            var offset = start
            var remaining = length
            var servedSincePurge = 0L
            while (remaining > 0) {
                val chunk = minOf(CHUNK_SIZE.toLong(), remaining).toInt()
                val bytes = readChunkWithRetry(targetFile.fileName, offset, chunk, ::readGlobalRange)
                if (bytes.isEmpty()) break
                output.write(bytes)
                ServerTelemetry.addBytes(appContext, bytes.size.toLong())
                offset += bytes.size
                remaining -= bytes.size
                // Mid-stream purge (moon's 2026-11-25): drop Telegram's
                // copy every 96 MB served, like the in-app player's purge,
                // so a big addon stream never piles the whole file on disk.
                servedSincePurge += bytes.size.toLong()
                if (servedSincePurge >= ServedFiles.PURGE_AFTER_BYTES) {
                    servedSincePurge = 0
                    partsList.forEach { ServedFiles.purgeWhileServing(it.channelId, it.messageId) }
                }
            }
            output.flush()
        } catch (e: Exception) {
            Log.e(TAG, "Error streaming file ${targetFile.id}", e)
        } finally {
            partsList.forEach { ServedFiles.endServe(it.channelId, it.messageId) }
        }
    }

    /**
     * GET/HEAD /stream/direct/{channelId}/{messageId} — streams a Telegram file
     * that isn't in the library (e.g. unmatched files), straight from the
     * backend. HTTP Range aware.
     */
    private fun serveDirectBytes(output: OutputStream, rest: String, headers: Map<String, String>, headOnly: Boolean) {
        val parts = rest.split("/")
        val channelId = parts.getOrNull(0)?.toLongOrNull()
        val messageId = parts.getOrNull(1)?.toLongOrNull()
        if (channelId == null || messageId == null) {
            sendJson(output, 400, errJson("Bad channel/message id").toString(), headOnly); return
        }
        // Security: only serve files known to our library (indexed or
        // unmatched). Never fetch arbitrary Telegram messages.
        val known = runBlocking {
            db.streamDao().exists(channelId, messageId) ||
                db.unmatchedDao().exists(channelId, messageId)
        }
        if (!known) { sendJson(output, 404, errJson("File not in library").toString(), headOnly); return }
        val msg = runBlocking {
            backend.fetchMessages(channelId, messageId, 1).firstOrNull { it.id == messageId }
        }
        if (msg == null) { sendJson(output, 404, errJson("Message not found").toString(), headOnly); return }
        val total = msg.fileSize
        if (total <= 0) { sendJson(output, 502, errJson("Unknown file size").toString(), headOnly); return }

        val range = parseRange(headers["range"], total)
        val start = range?.first ?: 0L
        val end = range?.second ?: (total - 1)
        if (start >= total || end < start) {
            sendResponse(output, 416, "Range Not Satisfiable", "text/plain", ByteArray(0),
                extraHeaders = mapOf("Content-Range" to "bytes */$total"))
            return
        }
        val length = (end - start + 1).coerceAtMost(total - start)
        val mime = mimeFor(msg.fileName)
        val extra = mutableMapOf(
            "Accept-Ranges" to "bytes",
            "Content-Type" to mime,
        )
        val status = if (range != null) {
            extra["Content-Range"] = "bytes $start-$end/$total"
            206 to "Partial Content"
        } else 200 to "OK"

        if (headOnly) {
            sendResponse(output, status.first, status.second, mime, ByteArray(0),
                contentLengthOverride = length, extraHeaders = extra)
            return
        }
        // Storage janitor (moon's 2026-11-20): see serveMediaBytes.
        ServedFiles.beginServe(channelId, messageId)
        ServedFiles.maybeSweep()
        try {
            val header = buildHeader(status.first, status.second, mime, length, extra)
            output.write(header.toString().toByteArray(Charsets.UTF_8))
            var offset = start
            var remaining = length
            var servedSincePurge = 0L
            while (remaining > 0) {
                val chunk = minOf(CHUNK_SIZE.toLong(), remaining).toInt()
                val bytes = readChunkWithRetry(msg.fileName, offset, chunk) { off, size ->
                    runBlocking { backend.readFileRange(channelId, messageId, off, size) }
                }
                if (bytes.isEmpty()) break
                output.write(bytes)
                ServerTelemetry.addBytes(appContext, bytes.size.toLong())
                offset += bytes.size
                remaining -= bytes.size
                // Mid-stream purge (moon's 2026-11-25): see serveMediaBytes.
                servedSincePurge += bytes.size.toLong()
                if (servedSincePurge >= ServedFiles.PURGE_AFTER_BYTES) {
                    servedSincePurge = 0
                    ServedFiles.purgeWhileServing(channelId, messageId)
                }
            }
            output.flush()
        } catch (e: Exception) {
            Log.e(TAG, "Error streaming direct $channelId/$messageId", e)
        } finally {
            ServedFiles.endServe(channelId, messageId)
        }
    }

    /** Parse a long query param from the raw request path (e.g. ?delayMs=500). */
    private fun queryLong(rawPath: String, name: String): Long {
        val q = rawPath.substringAfter("?", "")
        if (q.isEmpty()) return 0L
        return q.split("&").firstOrNull { it.startsWith("$name=") }
            ?.removePrefix("$name=")?.toLongOrNull() ?: 0L
    }

    private fun serveSubtitleBytes(
        output: OutputStream, rest: String, headOnly: Boolean, delayMs: Long = 0L,
    ) {
        val subId = rest.split("/").firstOrNull()?.toLongOrNull()
        if (subId == null) { sendJson(output, 400, errJson("Bad subtitle id").toString(), headOnly); return }
        val sub = runBlocking { db.subtitleDao().getById(subId) }
        if (sub == null) { sendJson(output, 404, errJson("Subtitle not found").toString(), headOnly); return }
        if (sub.fileSize <= 0 || sub.fileSize > MAX_SUB_BYTES) {
            sendJson(output, 502, errJson("Bad subtitle size").toString(), headOnly); return
        }
        try {
            val bytes: ByteArray = runBlocking {
                backend.readFileRange(sub.channelId, sub.messageId, 0, sub.fileSize.toInt())
            }
            // Storage janitor (moon's 2026-11-20): see serveMediaBytes.
            ServedFiles.note(sub.channelId, sub.messageId)
            ServedFiles.maybeSweep()
            // Subtitle delay (moon's pick 2026-11-02): shift SRT/VTT cue
            // timestamps on the fly when ?delayMs= is present.
            val outBytes =
                if (delayMs != 0L) shiftSubtitleTimestamps(bytes, sub.fileName, delayMs)
                else bytes
            val mime = mimeFor(sub.fileName)
            if (headOnly) {
                sendResponse(output, 200, "OK", mime, ByteArray(0),
                    contentLengthOverride = outBytes.size.toLong())
            } else {
                sendResponse(output, 200, "OK", mime, outBytes)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error serving subtitle ${sub.id}", e)
            sendJson(output, 502, errJson("Upstream read failed").toString(), headOnly)
        }
    }

    /** Shift SRT/VTT cue timestamps by delayMs (only on "-->" timing lines). */
    private fun shiftSubtitleTimestamps(bytes: ByteArray, fileName: String, delayMs: Long): ByteArray {
        return try {
            val text = bytes.toString(Charsets.UTF_8)
            val lower = fileName.lowercase()
            val shifted = when {
                lower.endsWith(".srt") -> shiftCueLines(text, delayMs, ::shiftSrtLine)
                lower.endsWith(".vtt") -> shiftCueLines(text, delayMs, ::shiftVttLine)
                else -> text // ASS/SSA: complex format, leave untouched.
            }
            shifted.toByteArray(Charsets.UTF_8)
        } catch (e: Exception) {
            bytes
        }
    }

    private fun shiftCueLines(
        text: String, delayMs: Long, shiftLine: (String, Long) -> String,
    ): String =
        text.lineSequence()
            .map { line -> if ("-->" in line) shiftLine(line, delayMs) else line }
            .joinToString("\n")

    private fun shiftSrtLine(line: String, delayMs: Long): String {
        val ts = Regex("""\d{2}:\d{2}:\d{2},\d{3}""")
        return ts.replace(line) { m ->
            val p = m.value.split(":", ",")
            val ms = (p[0].toLong() * 3600 + p[1].toLong() * 60 + p[2].toLong()) * 1000 +
                p[3].toLong() + delayMs
            formatTs(ms.coerceAtLeast(0), ",")
        }
    }

    private fun shiftVttLine(line: String, delayMs: Long): String {
        // Long form first (HH:MM:SS.mmm), else short (MM:SS.mmm) — one pass.
        val ts = Regex("""(\d{2}:)?\d{2}:\d{2}\.\d{3}""")
        return ts.replace(line) { m ->
            val parts = m.value.split(":", ".")
            val (h, mi, s, x) =
                if (parts.size == 4) listOf(parts[0], parts[1], parts[2], parts[3])
                else listOf("0", parts[0], parts[1], parts[2])
            val ms = (h.toLong() * 3600 + mi.toLong() * 60 + s.toLong()) * 1000 +
                x.toLong() + delayMs
            val long = m.value.count { it == ':' } == 2
            formatTs(ms.coerceAtLeast(0), ".", withHours = long)
        }
    }

    private fun formatTs(ms: Long, fracSep: String, withHours: Boolean = true): String {
        val h = ms / 3600000
        val m = (ms % 3600000) / 60000
        val s = (ms % 60000) / 1000
        val x = ms % 1000
        val base =
            if (withHours) "%02d:%02d:%02d".format(h, m, s)
            else "%02d:%02d".format(m, s)
        return "$base$fracSep%03d".format(x)
    }

    // ---------------------------------------------------------------- helpers

    private fun metaJson(m: MediaItemEntity): JSONObject {
        // The Stremio-facing ID: real tt... when matched, else a stable
        // synthetic tg... — every item gets one, so clients like Nuvio
        // accept the whole library, not just matched titles.
        val sid = StremioIds.forMedia(m)
        val o = JSONObject()
        o.put("id", sid)
        o.put("imdb_id", sid)
        o.put("type", if (m.type == "anime") "series" else m.type)
        o.put("name", m.title)
        if (!m.year.isNullOrBlank()) o.put("year", m.year)
        if (!m.overview.isNullOrBlank()) o.put("description", m.overview)
        val poster = com.moon.moonstream.util.PosterStyle.displayUrl(
            m.posterUrl, m.imdbId,
            com.moon.moonstream.index.scan.ScanPrefs.getPosterStyle(appContext),
            com.moon.moonstream.index.scan.ScanPrefs.getPosterTemplate(appContext),
        )
        if (!poster.isNullOrBlank()) {
            o.put("poster", poster)
            o.put("background", m.backdropUrl ?: poster)
        }
        return o
    }

    /** "tt...[:s:e]" / "tg...[:s:e]" / "ms_<dbId>[:s:e]" → (season, episode). */
    private fun parseSeasonEpisode(rawId: String): Pair<Int?, Int?> {
        val parts = rawId.split(":")
        return parts.getOrNull(1)?.toIntOrNull() to parts.getOrNull(2)?.toIntOrNull()
    }

    /** Parses legacy ms_<id>[:s:e]; returns null when unparseable. */
    private fun parseStremioId(raw: String): Triple<Long, Int?, Int?>? {
        val id = raw.removePrefix("ms_")
        if (id == raw) return null
        val parts = id.split(":")
        val mediaId = parts.getOrNull(0)?.toLongOrNull() ?: return null
        val season = parts.getOrNull(1)?.toIntOrNull()
        val episode = parts.getOrNull(2)?.toIntOrNull()
        return Triple(mediaId, season, episode)
    }

    private suspend fun resolveMedia(rawId: String): MediaItemEntity? {
        val dao = db.mediaDao()
        // Strip any :season:episode suffix — the lookup key is parts[0].
        val base = rawId.split(":").first()
        if (base.startsWith("tt")) {
            dao.findByImdb(base)?.let { return it }
            return dao.findByStremioId(base)
        }
        if (base.startsWith("tg")) return dao.findByStremioId(base)
        // Legacy ms_<dbId> links (older installs / old copy-links).
        val parsed = parseStremioId(rawId) ?: return null
        return dao.getById(parsed.first)
    }

    /** "bytes=123-456" / "bytes=123-" → Pair(start, end) clamped to [0, total). Null = no/invalid Range. */
    private fun parseRange(header: String?, total: Long): Pair<Long, Long>? {
        if (header == null) return null
        val m = Regex("""bytes=(\d*)-(\d*)""").matchEntire(header.trim()) ?: return null
        val startStr = m.groupValues[1]
        val endStr = m.groupValues[2]
        return try {
            when {
                startStr.isNotEmpty() && endStr.isNotEmpty() ->
                    startStr.toLong() to minOf(endStr.toLong(), total - 1)
                startStr.isNotEmpty() -> startStr.toLong() to (total - 1)
                endStr.isNotEmpty() -> { // suffix range: last N bytes
                    val n = endStr.toLong().coerceAtMost(total)
                    (total - n) to (total - 1)
                }
                else -> null
            }
        } catch (_: NumberFormatException) { null }
    }

    private fun mimeFor(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "mp4", "m4v" -> "video/mp4"
        "avi" -> "video/x-msvideo"
        "webm" -> "video/webm"
        "ts", "m2ts" -> "video/mp2t"
        "mov" -> "video/quicktime"
        "srt" -> "application/x-subrip"
        "ass", "ssa" -> "text/plain"
        "vtt" -> "text/vtt"
        else -> "application/octet-stream"
    }

    /**
     * Reads the JOINED parts at a REAL global offset (zip probing: the
     * probe reads the archive's own bytes, before any video offset
     * applies). Loops across part boundaries and short reads; returns what
     * it got (short at EOF, empty on a backend failure).
     */
    private fun readJoinedRange(parts: List<StreamFileEntity>, offset: Long, size: Int): ByteArray {
        val out = ByteArray(size)
        var filled = 0
        var at = offset
        val starts = LongArray(parts.size)
        var acc = 0L
        parts.forEachIndexed { i, p -> starts[i] = acc; acc += p.fileSize }
        while (filled < size) {
            if (at < 0) break
            var idx = starts.size - 1
            while (idx > 0 && at < starts[idx]) idx--
            if (idx >= parts.size) break
            val p = parts[idx]
            val inPart = at - starts[idx]
            val avail = p.fileSize - inPart
            if (avail <= 0) break
            val want = minOf((size - filled).toLong(), avail).toInt()
            val bytes = try {
                runBlocking { backend.readFileRange(p.channelId, p.messageId, inPart, want) }
            } catch (e: Exception) {
                break
            }
            if (bytes.isEmpty()) break
            val n = minOf(bytes.size, size - filled)
            bytes.copyInto(out, filled, 0, n)
            filled += n
            at += n
        }
        return if (filled == size) out else out.copyOf(filled)
    }

    /**
     * Read one chunk from Telegram, retrying transient empty reads.
     * A single failed chunk used to end the whole stream silently — the
     * server had already promised the player the full file size, so the
     * player waited forever for bytes that never came (moon's 2026-11-06:
     * 102 MB served, then loading forever in mpvRx). The retry lives
     * inside the server, before any bytes reach a player, so it fixes
     * every player at once — mpvRx, Nuvio and Stremio all drink from
     * these same two loops.
     */
    private fun readChunkWithRetry(
        fileName: String,
        offset: Long,
        size: Int,
        read: (Long, Int) -> ByteArray,
    ): ByteArray {
        var attempt = 0
        while (true) {
            val bytes = try {
                read(offset, size)
            } catch (e: Exception) {
                ByteArray(0)
            }
            if (bytes.isNotEmpty()) return bytes
            attempt++
            if (attempt > STREAM_MAX_RETRIES) {
                AppLog.e(
                    "STREAM",
                    "Gave up on '$fileName' at offset $offset after $attempt tries — " +
                        "sent less than promised, player may stall",
                )
                return ByteArray(0)
            }
            AppLog.i("STREAM", "Chunk @$offset empty, retry $attempt/$STREAM_MAX_RETRIES for '$fileName'")
            try {
                Thread.sleep(STREAM_RETRY_DELAY_MS)
            } catch (_: InterruptedException) {
                return ByteArray(0)
            }
        }
    }

    /** Parser language tags ("Mal","Eng","unknown") → Stremio lang codes. */
    private fun stremioLang(raw: String): String = when (raw.trim().lowercase()) {
        "eng", "en", "english" -> "eng"
        "mal", "ml", "malayalam" -> "mal"
        "hin", "hi", "hindi" -> "hin"
        "tam", "ta", "tamil" -> "tam"
        "tel", "te", "telugu" -> "tel"
        "unknown", "" -> "und"
        else -> raw.trim().lowercase().take(3)
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "?"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var i = 0
        while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
        return String.format(java.util.Locale.US, "%.1f %s", v, units[i])
    }

    private fun errJson(msg: String) = JSONObject().put("error", msg)

    private fun sendJson(output: OutputStream, statusCode: Int, json: String, headOnly: Boolean) {
        val bytes = if (headOnly) ByteArray(0) else json.toByteArray(Charsets.UTF_8)
        val text = when (statusCode) {
            200 -> "OK"; 400 -> "Bad Request"; 404 -> "Not Found"
            405 -> "Method Not Allowed"; 416 -> "Range Not Satisfiable"
            502 -> "Bad Gateway"; else -> "Error"
        }
        // For HEAD, still advertise the real body length a GET would return.
        val len = if (headOnly) json.toByteArray(Charsets.UTF_8).size.toLong() else bytes.size.toLong()
        sendResponse(output, statusCode, text, "application/json; charset=utf-8", bytes,
            contentLengthOverride = len)
    }

    private fun buildHeader(
        statusCode: Int,
        statusText: String,
        contentType: String,
        contentLength: Long,
        extraHeaders: Map<String, String> = emptyMap(),
    ): StringBuilder {
        val header = StringBuilder()
        header.append("HTTP/1.1 $statusCode $statusText\r\n")
        header.append("Content-Type: $contentType\r\n")
        header.append("Content-Length: $contentLength\r\n")
        header.append("Access-Control-Allow-Origin: *\r\n")
        header.append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
        header.append("Access-Control-Allow-Headers: *\r\n")
        for ((k, v) in extraHeaders) {
            if (k.equals("Content-Type", ignoreCase = true)) continue
            header.append("$k: $v\r\n")
        }
        header.append("Connection: close\r\n\r\n")
        return header
    }

    private fun sendResponse(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        contentType: String,
        body: ByteArray,
        contentLengthOverride: Long? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ) {
        val header = buildHeader(statusCode, statusText, contentType,
            contentLengthOverride ?: body.size.toLong(), extraHeaders)
        output.write(header.toString().toByteArray(Charsets.UTF_8))
        if (body.isNotEmpty()) output.write(body)
        output.flush()
    }

    companion object {
        private const val TAG = "MoonStreamServer"
        // 8 MB per Telegram read (moon's 2026-11-25): one ~1s request
        // carries 8 MB instead of 1 MB — same batching the in-app player
        // got on 2026-11-13. The server fed Nuvio at ~1 MB/s before, so
        // it buffered on anything above that bitrate.
        private const val CHUNK_SIZE = 8_388_608
        private const val STREAM_MAX_RETRIES = 3 // empty-chunk retries before giving up
        private const val STREAM_RETRY_DELAY_MS = 1_000L // wait between retries
        private const val MAX_SUB_BYTES = 8 * 1_048_576 // sanity cap for subtitle files
        // Languages that make a series a "drama" (same set as WatchStatsLoader).
        private val DRAMA_LANGS = setOf("ko", "zh", "ja", "th")

        fun getLocalIpAddress(): String {
            try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
                for (intf in interfaces) {
                    if (intf.isLoopback || !intf.isUp) continue
                    for (addr in intf.inetAddresses) {
                        if (!addr.isLoopbackAddress && addr is Inet4Address) {
                            val host = addr.hostAddress ?: ""
                            if (host.isNotBlank() && !host.startsWith("127.")) return host
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not determine local IP", e)
            }
            return "127.0.0.1"
        }

        /** Stremio-safe URL segment. */
        fun urlEncode(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }
}
