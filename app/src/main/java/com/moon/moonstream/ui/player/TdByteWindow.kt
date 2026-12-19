package com.moon.moonstream.ui.player

import android.content.Context
import android.os.StatFs
import android.os.SystemClock
import com.moon.moonstream.backend.BackendProvider
import com.moon.moonstream.cache.TdStreamCache
import com.moon.moonstream.ui.state.AppUiState
import com.moon.moonstream.util.AppLog
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/**
 * The byte window for one file being played in the app.
 *
 * Each chunk is fetched from Telegram through the backend contract
 * (`readFileRange`, which maps to TdApi.DownloadFile/ReadFilePart with an
 * offset — no addon server involved), written to disk, and handed to Media3.
 * Chunks the playhead has passed are deleted, so storage stays near
 * [LowStorageWindow.WINDOW_BYTES] no matter how long the video is.
 *
 * This is deliberately a *layer over the frozen contract* rather than new
 * TdApi calls: the contract already exposes offset/length reads, so the app
 * can stream without the Telegram module (moon's lane) changing at all.
 *
 * Two lessons carried over from TMPlayer's engine (read for reference, code
 * written fresh):
 *  - eviction is checked once per chunk crossed, not once per read — a
 *    demuxer does thousands of tiny reads and must not stat a directory each
 *    time;
 *  - TDLib keeps its own copy of every byte we ask for, so the whole file
 *    would stay on the phone even with our window in order. We ask the
 *    module to drop it periodically (see [purgeTelegramCopy]); that call is
 *    a no-op until the module implements it, and skips nothing we need.
 */
internal class TdByteWindow(
    private val context: Context,
    private val channelId: Long,
    private val messageId: Long,
    private val fileSize: Long,
    /** True for a playback window, false for the Detail-page warmer. */
    private val ownsPlayback: Boolean = true,
) {
    private val dir: File = TdStreamCache.dirFor(context, channelId, messageId)
    private val mutex = Mutex()
    private val prefetchScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var openIndex = -1L
    private var openFile: RandomAccessFile? = null

    /**
     * Bulk download for the prefetch and the reader (moon's buffer fix
     * 2026-11-13, reader switched to bulk 2026-11-15): pulls [count]
     * chunks in ONE backend request and splits them into chunk files.
     * Each Telegram request costs ~1s on moon's connection whether it
     * carries 1 MB or 8 MB (his log: every 1 MB chunk took 900-1200ms),
     * so one chunk per request capped downloads at ~1 MB/s and the
     * prefetch never got ahead of ExoPlayer's reads — only ~4s of video
     * was ever ready. One 8 MB request carries 8 chunks for the same ~1s,
     * so the prefetch runs up to 8x faster — and the reader bulk-loads
     * the same way, so a resume seek starts playback after a single
     * round-trip instead of one chunk at a time. Must be called while
     * holding [mutex].
     */
    private suspend fun downloadRange(
        fromIndex: Long,
        count: Int,
        urgent: Boolean = true,
        /** For a waiting reader: stop as soon as this chunk is on disk. */
        stopAt: Long? = null,
    ) {
        if (closed) return
        val last = LowStorageWindow.chunkCount(fileSize)
        val endExclusive = minOf(fromIndex + count, last)
        if (fromIndex >= endExclusive) return
        // Skip a leading run already on disk (a re-run may overlap).
        var first = fromIndex
        while (first < endExclusive && have(first)) first++
        if (first >= endExclusive) return
        val start = LowStorageWindow.chunkStart(first)
        val end = LowStorageWindow.chunkStart(endExclusive).coerceAtMost(fileSize)
        val want = (end - start).toInt()
        if (want <= 0) return

        val startedAt = SystemClock.elapsedRealtime()
        val buf = ByteArray(want)
        var got = 0
        var emptyReplies = 0
        var requests = 0
        while (got < want) {
            if (closed) return
            awaitRateLimit()
            requests++
            val bytes = try {
                BackendProvider.backend.readFileRange(
                    channelId = channelId,
                    messageId = messageId,
                    offset = start + got,
                    length = want - got,
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IOException("Telegram read failed at chunk $first", e)
            }
            if (bytes.isEmpty()) {
                emptyReplies++
                if (emptyReplies >= LowStorageWindow.MAX_EMPTY_REPLIES) {
                    throw IOException("No bytes for chunks $first..${endExclusive - 1} (offset ${start + got})")
                }
                registerEmptyReply(first, emptyReplies)
                continue
            }
            emptyReplies = 0
            registerBytes()
            bytes.copyInto(buf, got)
            got += bytes.size
            // Store every completed chunk now, so a slow reply can unblock
            // the reader without waiting for the rest of the batch.
            storeDownloaded(first, endExclusive, buf, got)
            if (stopAt != null && downloadedChunks.contains(stopAt)) {
                recordThroughput(got, startedAt)
                AppLog.d(
                    "TDLOCAL",
                    "chunk $stopAt ready: ${got / 1024} KB in " +
                        "${SystemClock.elapsedRealtime() - startedAt} ms " +
                        "($requests request${if (requests == 1) "" else "s"})",
                )
                return
            }
            // Seek priority (optimization 8): a blocked reader (play/seek
            // chunk) preempts background prefetch between requests. Store
            // the complete chunks already fetched, then yield the mutex
            // so the urgent chunk goes next instead of waiting for the
            // whole prefetch batch.
            if (!urgent && readerWaiting && got < want) {
                recordThroughput(got, startedAt)
                AppLog.d(
                    "TDLOCAL",
                    "prefetch yielded to reader at chunk $first " +
                        "(${got / 1024} KB stored first)",
                )
                return
            }
        }
        recordThroughput(got, startedAt)

        storeDownloaded(first, endExclusive, buf, got)
        AppLog.d(
            "TDLOCAL",
            "chunks $first..${endExclusive - 1} stored: " +
                "${want / 1024} KB in ${SystemClock.elapsedRealtime() - startedAt} ms " +
                "($requests request${if (requests == 1) "" else "s"})",
        )
    }

    /** Split downloaded bytes into per-chunk files. Only complete chunks
     *  within [got] bytes are stored; a partial tail chunk is dropped
     *  (it will be re-fetched whole). Updates the in-memory chunk set. */
    private fun storeDownloaded(first: Long, endExclusive: Long, buf: ByteArray, got: Int) {
        var off = 0
        for (idx in first until endExclusive) {
            if (closed) return
            val len = LowStorageWindow.chunkLength(idx, fileSize).toInt()
            if (off + len > got) break
            if (!downloadedChunks.contains(idx)) {
                val target = chunkFile(idx)
                if (!(target.exists() && target.length() == len.toLong())) {
                    val partial = File(dir, "chunk_${idx}.part")
                    partial.delete()
                    partial.writeBytes(buf.copyOfRange(off, off + len))
                    if (!partial.renameTo(target)) {
                        target.delete()
                        if (!partial.renameTo(target)) {
                            partial.copyTo(target, overwrite = true)
                            partial.delete()
                        }
                    }
                }
                downloadedChunks.add(idx)
            }
            off += len
        }
    }

    private fun recordThroughput(bytes: Int, startedAtMs: Long) {
        if (bytes <= 0) return
        val elapsedS = (SystemClock.elapsedRealtime() - startedAtMs) / 1000.0
        // Cached reads finish in ms and fake huge speeds
        // (moon 2026-12-18: 22.7 MB/s while stuck).
        if (elapsedS < 0.2) return
        val sample = (bytes / (1024.0 * 1024.0) / elapsedS).coerceAtMost(15.0)
        throughputMbS = if (throughputMbS <= 0.0) sample
        else throughputMbS * 0.5 + sample * 0.5
    }

    /** Chunk index the last eviction/prefetch pass ran for. */
    private var lastAdvanceIndex = -1L

    /** Bytes deleted from our window since the last Telegram-side purge. */
    private var deletedSincePurge = 0L
    private var purgeRunning = false

    /** Only one prefetch run may be alive; a seek cancels the old one. */
    private var prefetchJob: Job? = null

    /** Range the live prefetch job is covering [from, until).
     *  A normal chunk crossing inside this range does NOT cancel the job —
     *  cancelling every ~1.5s (1 MB chunks) threw away the in-flight
     *  download and the prefetch never got ahead (moon's buffer fix
     *  2026-11-13). Only a jump outside the range (a seek) cancels it. */
    private var prefetchFrom = -1L
    private var prefetchUntil = -1L

    /**
     * Rate limiting. The backend reports every failure as "no bytes", so a
     * Telegram FLOOD_WAIT is indistinguishable from "not downloaded yet".
     * Treat empty replies as pressure: slow down, then back off exponentially
     * with jitter, and never retry faster than [MIN_FETCH_GAP_MS] apart.
     */
    @Volatile
    private var nextFetchAtMs = 0L

    @Volatile
    private var backoffUntilMs = 0L

    /** A reader is blocked on the network, so prefetch should yield to it. */
    @Volatile
    private var readerWaiting = false

    /** Optimization 8 (2026-12-16): measured Telegram throughput (MB/s,
     *  EMA) drives batch size. Caps unchanged: max 8 MB per batch,
     *  max 32 MB prefetch ahead, 200 MB window. Slow links get small
     *  batches so the first frame/seek chunk lands sooner; fast links
     *  keep the full 8 MB bulk request. */
    @Volatile
    private var throughputMbS = 0.0

    fun throughputMbS(): Double = throughputMbS

    private fun adaptiveBatchChunks(): Int = when {
        throughputMbS <= 0.0 -> 4
        throughputMbS < 0.75 -> 2
        throughputMbS < 2.0 -> 4
        else -> PREFETCH_BATCH_CHUNKS
    }

    /** Free-storage tier (moon's 2026-12-16): rechecked at most every
     *  30s from the chunk folder's filesystem; shrinks prefetch/back/
     *  window caps as the phone fills. Logged on every tier change. */
    @Volatile
    private var storageTier: LowStorageWindow.StorageTier =
        LowStorageWindow.tierForFreeBytes(Long.MAX_VALUE)

    @Volatile
    private var tierCheckedAtMs = 0L

    private fun currentTier(): LowStorageWindow.StorageTier {
        val now = SystemClock.elapsedRealtime()
        if (now - tierCheckedAtMs < 30_000L) return storageTier
        tierCheckedAtMs = now
        val free = try {
            StatFs(dir.absolutePath).availableBytes
        } catch (e: Exception) {
            Long.MAX_VALUE
        }
        val tier = LowStorageWindow.tierForFreeBytes(free)
        if (tier.label != storageTier.label) {
            AppLog.i(
                "TDLOCAL",
                "storage tier ${tier.label}: ${free / (1024 * 1024)} MB free, " +
                    "prefetch max ${tier.maxPrefetchChunks} MB, " +
                    "back ${tier.backBytes / (1024 * 1024)} MB, " +
                    "window ${tier.windowBytes / (1024 * 1024)} MB",
            )
            if (tier.label == "critical") {
                AppLog.w("TDLOCAL", "phone storage critical — prefetch at minimum")
            }
        }
        storageTier = tier
        return tier
    }

    /** In-memory set of downloaded chunk indexes (optimization 8):
     *  buffer-band and have() checks no longer stat chunk files on disk
     *  every poll. Seeded once from the folder (warm-up chunks), then
     *  maintained on store/evict. */
    private val downloadedChunks: MutableSet<Long> =
        ConcurrentHashMap.newKeySet<Long>().apply {
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith("chunk_") && f.name.endsWith(".bin")) {
                    f.name.removePrefix("chunk_").removeSuffix(".bin")
                        .toLongOrNull()
                        ?.takeIf { f.length() == LowStorageWindow.chunkLength(it, fileSize) }
                        ?.let { add(it) }
                }
            }
        }

    /** Consecutive empty replies (only touched while holding [mutex]). */
    private var emptyRun = 0

    @Volatile
    private var closed = false

    init {
        // Playback windows own one active reference each. A warmer window
        // never clears the player's active flag when it closes.
        if (ownsPlayback) TdStreamCache.markActive(channelId, messageId)
        AppLog.i(
            "TDLOCAL",
            "window open msg=$messageId: ${fileSize / (1024 * 1024)} MB in " +
                "${LowStorageWindow.chunkCount(fileSize)} chunks of " +
                "${LowStorageWindow.CHUNK_BYTES / (1024 * 1024)} MB, keeping " +
                "${LowStorageWindow.WINDOW_BYTES / (1024 * 1024)} MB around the playhead",
        )
    }

    fun chunkFile(index: Long): File = File(dir, "chunk_$index.bin")

    private fun have(index: Long): Boolean {
        val want = LowStorageWindow.chunkLength(index, fileSize)
        if (want <= 0L) return false
        if (downloadedChunks.contains(index)) return true
        val f = chunkFile(index)
        val ok = f.exists() && f.length() == want
        if (ok) downloadedChunks.add(index)
        return ok
    }

    /**
     * Reads from [position] into [buffer]. Blocks while the needed chunk is
     * fetched (Media3 reads on its loading thread). Returns -1 at end of file.
     */
    fun read(
        position: Long,
        buffer: ByteArray,
        offset: Int,
        length: Int,
        /** False for header probe reads: they must not start prefetch. */
        advancePrefetch: Boolean = true,
    ): Int {
        if (position >= fileSize) return -1
        val index = LowStorageWindow.chunkIndex(position)
        ensureChunk(index)
        if (closed) return -1

        val chunkStart = LowStorageWindow.chunkStart(index)
        val chunkLen = LowStorageWindow.chunkLength(index, fileSize)
        val inChunk = position - chunkStart
        val toRead = minOf(length.toLong(), chunkLen - inChunk, fileSize - position).toInt()
        if (toRead <= 0) return -1

        val raf = handleFor(index)
        raf.seek(inChunk)
        val n = raf.read(buffer, offset, toRead)
        if (n <= 0) return -1

        if (advancePrefetch) advance(index)
        return n
    }

    /**
     * Runs once per chunk crossing: delete what has been watched, keep the
     * next chunks warm, and occasionally ask Telegram to drop its copy.
     */
    private fun advance(index: Long) {
        if (index == lastAdvanceIndex) return
        lastAdvanceIndex = index
        val tier = currentTier()
        evictBefore(LowStorageWindow.keepFromChunk(index, fileSize, tier), index)
        prefetch(index + 1, LowStorageWindow.prefetchChunks(AppUiState.playerBufferS, tier))
        if (deletedSincePurge >= PURGE_AFTER_BYTES) purgeTelegramCopy()
    }

    private fun handleFor(index: Long): RandomAccessFile {
        if (openIndex == index && openFile != null) return openFile!!
        try {
            openFile?.close()
        } catch (e: Exception) { /* never break playback */ }
        openFile = RandomAccessFile(chunkFile(index), "r")
        openIndex = index
        return openFile!!
    }

    private fun ensureChunk(index: Long) {
        if (have(index)) return
        try {
            readerWaiting = true
            runBlocking {
                withTimeout(READ_TIMEOUT_MS) {
                    mutex.withLock {
                        // Bulk-load (moon's 2026-11-15): one Telegram
                        // request costs ~1s whether it carries 1 MB or
                        // 8 MB, so the reader pulls the next 8 chunks in
                        // one go instead of one chunk per ~1s request.
                        // The old single-chunk reader waited ~9s for its
                        // first 3s of media after a resume seek — one
                        // chunk at a time, interleaved with prefetch
                        // batches on this same mutex. The following
                        // chunks land on disk with the first, so
                        // playback starts after a single round-trip.
                        if (!have(index)) {
                            downloadRange(index, adaptiveBatchChunks(), stopAt = index)
                        }
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw IOException("Telegram did not deliver chunk $index in ${READ_TIMEOUT_MS / 1000}s", e)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Cancelled while loading chunk $index")
        } finally {
            readerWaiting = false
        }
    }

    /**
     * Resume warm-up (moon's 2026-12-11): download a small window around
     * the estimated resume byte offset. Variable bitrate means the exact
     * offset is approximate, so warm 2 chunks before it and 6 after.
     */
    suspend fun warmAround(offset: Long) {
        if (closed || offset < 0L || offset >= fileSize) return
        val center = LowStorageWindow.chunkIndex(offset)
        val start = (center - 2L).coerceAtLeast(0L)
        mutex.withLock {
            if (!closed) downloadRange(start, 8)
        }
    }

    /**
     * Instant-play warm-up (moon's 2026-11-19): downloads chunk 0 and the
     * last chunk into this window's folder, so the player's first reads
     * hit disk instead of waiting on Telegram. Chunk 0 holds the
     * container header and the first frames; the last chunk holds the
     * MP4 moov or MKV cues when the index sits at the end of the file.
     * At most ~2 MB (two 1 MB chunks). Chunks already on disk are
     * skipped, so a re-warm costs nothing. Best effort: any failure just
     * means the player fetches the chunk itself, as today. No prefetch,
     * no eviction — this only fills, never trims.
     */
    suspend fun warmEdges() {
        if (closed) return
        val last = LowStorageWindow.chunkCount(fileSize)
        if (last <= 0L) return
        mutex.withLock {
            if (!closed) downloadRange(0L, 1)
        }
        if (last > 1L) {
            mutex.withLock {
                if (!closed) downloadRange(last - 1, 1)
            }
        }
    }

    /**
     * Waits until it is polite to talk to Telegram again: the pacing gap after
     * the last request, plus any backoff from empty replies. Called while
     * holding [mutex], so nothing else is fetching meanwhile.
     */
    private suspend fun awaitRateLimit() {
        while (!closed) {
            val now = SystemClock.elapsedRealtime()
            val wait = maxOf(nextFetchAtMs - now, backoffUntilMs - now)
            if (wait <= 0L) return
            delay(minOf(wait, 1_000L))
        }
    }

    /** An empty reply: assume we are being throttled and back off. */
    private fun registerEmptyReply(index: Long, attempt: Int) {
        emptyRun++
        val base = BASE_BACKOFF_MS shl minOf(emptyRun - 1, 5)
        val capped = minOf(base, MAX_BACKOFF_MS)
        val jitter = (capped / 4.0 * Math.random()).toLong()
        backoffUntilMs = SystemClock.elapsedRealtime() + capped + jitter
        AppLog.i(
            "TDLOCAL",
            "no bytes for chunk $index (attempt $attempt), backing off ${capped + jitter} ms",
        )
    }

    /** Real bytes arrived: clear the backoff and pace the next request. */
    private fun registerBytes() {
        emptyRun = 0
        backoffUntilMs = 0L
        nextFetchAtMs = SystemClock.elapsedRealtime() + MIN_FETCH_GAP_MS
    }

    /**
     * Fetches the next [count] chunks in one background run, best effort.
     * A new run replaces the old one, and a blocked reader always goes first:
     * prefetching must never make playback wait longer for its own chunk.
     */
    private fun prefetch(fromIndex: Long, count: Int) {
        if (closed) return
        // Already covering this range: let the live job run on. Cancelling
        // it here would throw away its in-flight chunk and the prefetch
        // would never get ahead of a 1 MB-chunk playhead (moon's buffer
        // fix 2026-11-13 — the old code cancelled on every chunk crossing).
        if (prefetchJob?.isActive == true && fromIndex in prefetchFrom until prefetchUntil) return
        val last = LowStorageWindow.chunkCount(fileSize)
        val todo = (0 until count)
            .map { fromIndex + it }
            .filter { it < last && !have(it) }
        if (todo.isEmpty()) return
        prefetchJob?.cancel()
        prefetchFrom = fromIndex
        prefetchUntil = fromIndex + count
        prefetchJob = prefetchScope.launch {
            // Bulk batches (moon's buffer fix 2026-11-13): 8 chunks per
            // request via downloadRange — one ~1s request carries 8 MB
            // instead of 1 MB, so the prefetch outpaces ExoPlayer's reads
            // and the buffer actually builds. Batches stop at gaps (a chunk
            // that landed meanwhile) so each batch is one contiguous range.
            var i = 0
            while (i < todo.size) {
                if (closed) return@launch
                val first = todo[i]
                var n = 1
                while (i + n < todo.size && n < adaptiveBatchChunks() && todo[i + n] == first + n) n++
                try {
                    // Yield to a blocked reader — but not forever. An
                    // unbounded yield starves the prefetch when the buffer
                    // is empty and the reader is downloading back-to-back:
                    // the prefetch never runs, so the buffer never builds
                    // (moon's "no ahead buffer" 2026-11-13). Wait up to
                    // ~500ms, then queue on the mutex like everyone else —
                    // the fair mutex still lets the reader go first when it
                    // already holds it, but the prefetch gets its turn.
                    var waitedMs = 0L
                    while (readerWaiting && !closed && waitedMs < 500L) {
                        delay(50L)
                        waitedMs += 50L
                    }
                    mutex.withLock {
                        if (!closed) downloadRange(first, n, urgent = false)
                    }
                } catch (e: Exception) {
                    // Prefetch is an optimisation — playback still works, and
                    // one failure means stop piling on extra requests.
                    AppLog.i("TDLOCAL", "prefetch chunks $first..${first + n - 1} skipped: ${e.message}")
                    return@launch
                }
                i += n
            }
        }
    }

    /**
     * End byte of the contiguous downloaded run starting at [fromByte]'s
     * chunk — i.e. how far ahead of the playhead the video is already on
     * the phone. Only finished chunk files (.bin) count; a partial (.part)
     * or missing chunk ends the run. Used by the player seekbar to show
     * the buffered band the way mpv does (moon's 2026-11-06).
     */
    fun downloadedAheadBytes(fromByte: Long): Long {
        var idx = LowStorageWindow.chunkIndex(fromByte.coerceAtLeast(0L))
        val last = LowStorageWindow.chunkCount(fileSize)
        // Skip the evicted region at the playhead (see history: ExoPlayer
        // reads ahead into RAM and advance() evicts behind the read
        // position, so the playhead chunk itself is usually deleted).
        // In-memory set check — no disk stats on the seekbar poll.
        // Cap the skip (moon 2026-12-18 seekbar bug): at
        // start only the tail chunk is downloaded, and an
        // uncapped skip ran to it, painting the whole
        // seekbar as buffered.
        var skipped = 0
        while (idx < last && !downloadedChunks.contains(idx) && skipped < 32) {
            idx++
            skipped++
        }
        if (!downloadedChunks.contains(idx)) {
            return fromByte.coerceAtLeast(0L).coerceAtMost(fileSize)
        }
        if (idx >= last) {
            return fromByte.coerceAtLeast(0L).coerceAtMost(fileSize)
        }
        while (idx < last && downloadedChunks.contains(idx)) idx++
        return minOf(LowStorageWindow.chunkStart(idx), fileSize)
    }

    /**
     * Deletes chunks below [keepFrom], then trims oldest-first until the
     * folder is back under the window cap. [current] is never evicted.
     */
    private fun evictBefore(keepFrom: Long, current: Long) {
        try {
            var freed = 0L
            var removed = 0
            dir.listFiles()?.forEach { f ->
                val idx = f.name.removePrefix("chunk_").substringBefore('.').toLongOrNull()
                if (idx != null && idx < keepFrom && idx != openIndex) {
                    freed += f.length()
                    if (f.delete()) {
                        removed++
                        downloadedChunks.remove(idx)
                    }
                }
            }
            val held = dir.listFiles()?.filter { it.name.startsWith("chunk_") } ?: return
            var heldBytes = held.sumOf { it.length() }
            val tier = currentTier()
            if (heldBytes > tier.windowBytes + LowStorageWindow.SLACK_BYTES) {
                val indexes = held.mapNotNull {
                    it.name.removePrefix("chunk_").substringBefore('.').toLongOrNull()
                }
                LowStorageWindow.chunksToEvict(heldBytes, indexes, current, tier).forEach { idx ->
                    if (idx != openIndex && idx != current) {
                        val f = chunkFile(idx)
                        freed += f.length()
                        if (f.delete()) {
                            removed++
                            downloadedChunks.remove(idx)
                        }
                    }
                }
                heldBytes -= freed
            }
            deletedSincePurge += freed
            if (removed > 0) {
                AppLog.d(
                    "TDLOCAL",
                    "deleted $removed watched chunk(s) at chunk $current: " +
                        "${freed / 1024} KB freed, window now ${heldBytes / 1024} KB " +
                        "(${deletedSincePurge / (1024 * 1024)} MB deleted since Telegram purge)",
                )
            }
        } catch (e: Exception) {
            // Eviction is best effort; never break playback over a delete.
        }
    }

    /**
     * Asks the Telegram module to drop its own downloaded copy of this file.
     *
     * Our chunks are already complete, so nothing being played depends on
     * those bytes; the next chunk download fetches its own range. Without
     * this, TDLib's dir grows to the whole video even in low-storage mode.
     * Runs under [mutex] so it can never fire between our request and its
     * reply. The contract default is a no-op, so this is safe today and
     * starts working the moment the module implements `deleteCachedFile`.
     */
    private fun purgeTelegramCopy() {
        if (closed || purgeRunning) return
        purgeRunning = true
        val watchedMb = deletedSincePurge / (1024 * 1024)
        deletedSincePurge = 0L
        AppLog.i("TDLOCAL", "purging Telegram's copy of msg=$messageId after ${watchedMb} MB watched")
        prefetchScope.launch {
            try {
                mutex.withLock {
                    if (!closed) {
                        val ok = BackendProvider.backend.deleteCachedFile(channelId, messageId)
                        if (ok) {
                            AppLog.i("TDLOCAL", "Telegram copy deleted for msg=$messageId")
                        } else {
                            AppLog.w(
                                "TDLOCAL",
                                "Telegram copy NOT deleted for msg=$messageId " +
                                    "(backend said no — it will try again at the next window)",
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                AppLog.w("TDLOCAL", "purge failed for msg=$messageId: ${e.message}")
            } finally {
                purgeRunning = false
            }
        }
    }

    /** Closes handles and stops the prefetch. Does NOT delete the chunks:
     *  ExoPlayer closes/reopens the DataSource during playback (seeks,
     *  reopens), and deleting here wiped the whole buffer every time —
     *  the 0.15.151 stall (moon's log 2026-11-13: the 11 MB window was
     *  deleted on every reopen, so the buffer never grew past 11 MB).
     *  Chunks are deleted explicitly on player close (PlayerScreen
     *  onDispose) and by eviction while playing. */
    fun release() {
        if (closed) return
        closed = true
        prefetchJob?.cancel()
        prefetchScope.cancel()
        try {
            openFile?.close()
        } catch (e: Exception) { /* ignore */ }
        openFile = null
        openIndex = -1L
        if (ownsPlayback) TdStreamCache.markInactive(channelId, messageId)
        AppLog.i("TDLOCAL", "window closed for msg=$messageId")
    }

    private companion object {
        /** Ceiling on one chunk fetch; a stalled Telegram reply must not hang playback. */
        const val READ_TIMEOUT_MS = 90_000L

        /** Delete Telegram's copy after this much of our window has been deleted. */
        const val PURGE_AFTER_BYTES = 96L * 1024 * 1024

        /** Minimum gap between two network requests, so we never spam TDLib.
         *  50ms (moon's buffer fix 2026-11-13): was 200ms, tuned for 8 MB
         *  chunks where the gap was negligible. With 1 MB chunks the 200ms
         *  gap capped downloads at ~2.5 MB/s on a fast connection and the
         *  player starved — play 3s, buffer, play 3s, buffer. 50ms still
         *  paces requests (max ~20/s, real rate is download-bound at
         *  1-7/s) and the empty-reply backoff still guards flood waits. */
        const val MIN_FETCH_GAP_MS = 50L

        /** First backoff step; doubles per consecutive empty reply. */
        const val BASE_BACKOFF_MS = 400L

        /** Ceiling on a single backoff wait (plus up to 25% jitter). */
        const val MAX_BACKOFF_MS = 8_000L

        /** Chunks per bulk prefetch request (moon's buffer fix 2026-11-13):
         *  8 x 1 MB = 8 MB per request, so one ~1s Telegram round-trip
         *  carries 8 chunks instead of 1. */
        const val PREFETCH_BATCH_CHUNKS = 8
    }
}
