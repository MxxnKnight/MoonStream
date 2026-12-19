package com.moon.moonstream.backend

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.moon.moonstream.cache.TdFileCoordinator
import com.moon.moonstream.tdlib.AuthState
import com.moon.moonstream.tdlib.TelegramManager
import com.moon.moonstream.util.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.drinkless.tdlib.TdApi

/**
 * Real Telegram backend powered by TDLib.
 * Bridges TelegramManager's AuthState into BackendAuthState,
 * and implements real channel listing, message fetching, and profile retrieval.
 */
class TdlibMoonStreamBackend(
    private val context: Context,
    private val telegramManager: TelegramManager
) : MoonStreamBackend {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _authState = MutableStateFlow(BackendAuthState.LOGGED_OUT)
    override val authState: StateFlow<BackendAuthState> = _authState.asStateFlow()

    init {
        // Mirror TelegramManager's AuthState into BackendAuthState
        scope.launch {
            telegramManager.authState.collect { tdState ->
                _authState.value = when (tdState) {
                    is AuthState.Ready -> BackendAuthState.READY
                    else -> BackendAuthState.LOGGED_OUT
                }
            }
        }
    }

    override suspend fun listChannels(): List<MsChannel> {
        return try {
            val chatsResult = telegramManager.send(TdApi.GetChats(null, 500))
            if (chatsResult.isFailure) {
                Log.e("TdlibBackend", "listChannels GetChats failed", chatsResult.exceptionOrNull())
                return emptyList()
            }
            val chatIds = chatsResult.getOrThrow().chatIds.toList()
            // Fetch chats in parallel batches. The old one-by-one loop could
            // take a long time on accounts with hundreds of chats.
            val chats = coroutineScope {
                chatIds.chunked(32).flatMap { chunk ->
                    chunk.map { chatId ->
                        async { telegramManager.send(TdApi.GetChat(chatId)).getOrNull() }
                    }.awaitAll()
                }
            }
            chats.mapNotNull { chat ->
                val type = chat?.type as? TdApi.ChatTypeSupergroup
                if (chat != null && type?.isChannel == true) {
                    MsChannel(id = chat.id, title = chat.title)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.e("TdlibBackend", "listChannels exception", e)
            emptyList()
        }
    }

    override suspend fun channelTitles(channelIds: List<Long>): Map<Long, String> {
        if (channelIds.isEmpty()) return emptyMap()
        return try {
            coroutineScope {
                channelIds.distinct().map { channelId ->
                    async {
                        val chat = telegramManager.send(TdApi.GetChat(channelId)).getOrNull()
                        if (chat == null) null else channelId to chat.title
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        } catch (e: Exception) {
            Log.e("TdlibBackend", "channelTitles exception", e)
            emptyMap()
        }
    }

    override suspend fun fetchMessages(
        channelId: Long,
        fromMessageId: Long,
        limit: Int
    ): List<MsMessage> {
        return try {
            ensureChatLoaded(channelId)
            val result = telegramManager.send(
                TdApi.GetChatHistory(channelId, fromMessageId, 0, limit, false)
            )
            if (result.isFailure) {
                Log.e("TdlibBackend", "fetchMessages failed", result.exceptionOrNull())
                return emptyList()
            }
            val messages = result.getOrThrow().messages ?: return emptyList()
            messages.mapNotNull { msg ->
                val content = msg.content
                when (content) {
                    is TdApi.MessageDocument -> {
                        val doc = content.document
                        MsMessage(
                            id = msg.id,
                            channelId = channelId,
                            fileName = doc.fileName.ifBlank { "file_${msg.id}" },
                            fileSize = doc.document?.size ?: 0L,
                            mimeType = doc.mimeType.ifBlank { null },
                            date = msg.date.toLong(),
                            caption = content.caption?.text.orEmpty(),
                            editDate = msg.editDate.toLong(),
                        )
                    }
                    is TdApi.MessageVideo -> {
                        val video = content.video
                        MsMessage(
                            id = msg.id,
                            channelId = channelId,
                            fileName = video.fileName.ifBlank { "video_${msg.id}.mp4" },
                            fileSize = video.video?.size ?: 0L,
                            mimeType = video.mimeType.ifBlank { "video/mp4" },
                            date = msg.date.toLong(),
                            caption = content.caption?.text.orEmpty(),
                            editDate = msg.editDate.toLong(),
                        )
                    }
                    else -> null // skip text, stickers, etc.
                }
            }
        } catch (e: Exception) {
            Log.e("TdlibBackend", "fetchMessages exception", e)
            emptyList()
        }
    }

    // Cache (channelId, messageId) -> fileId so seeking requests don't repeatedly
    // fetch the same message. Keyed by BOTH ids — messageIds repeat across
    // channels, so a messageId-only key returns the wrong file.
    private val messageFileIdCache = java.util.concurrent.ConcurrentHashMap<Pair<Long, Long>, Int>()

    /** Current TDLib download stretch per file: [start, endExclusive]. */
    private val activeStretch =
        java.util.concurrent.ConcurrentHashMap<Pair<Long, Long>, LongArray>()

    private companion object {
        const val DOWNLOAD_WAIT_TIMEOUT_MS = 25_000L
        const val PREFIX_POLL_MS = 100L

        /** Return as soon as this many bytes of a range are ready. */
        const val EARLY_RETURN_BYTES = 256L * 1024

        /** Ask TDLib to keep downloading this far ahead so the next reads
         *  stay inside the same stretch instead of restarting it. */
        const val MIN_STRETCH_BYTES = 8L * 1024 * 1024
    }

    override suspend fun readFileRange(
        channelId: Long,
        messageId: Long,
        offset: Long,
        length: Int
    ): ByteArray {
        if (length <= 0 || offset < 0L) return ByteArray(0)
        return try {
            TdFileCoordinator.withFileLock(channelId, messageId) {
                readFileRangeLocked(channelId, messageId, offset, length)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("TdlibBackend", "readFileRange error for msg=${messageId} offset=${offset} length=${length}", e)
            ByteArray(0)
        }
    }

    /**
     * Reads one range while holding the shared per-file lock.
     *
     * TDLib has one download window per file. Send an asynchronous
     * DownloadFile with a limit clamped to the file end, wait until
     * GetFileDownloadedPrefixSize reports the range, then read only that
     * prefix. Never read past the prefix from a sparse local file.
     */
    private suspend fun readFileRangeLocked(
        channelId: Long,
        messageId: Long,
        offset: Long,
        length: Int,
    ): ByteArray {
        val key = channelId to messageId
        val cachedId = messageFileIdCache[key]
            ?: lookupFileId(channelId, messageId).getOrElse { return ByteArray(0) }
                .also { if (it != 0) messageFileIdCache[key] = it }
        if (cachedId == 0) return ByteArray(0)

        // A file id can die: TDLib hands out new ids after a database
        // rebuild or a long gap, and a dead id answers 404 forever. Check
        // it once, and swap in the fresh id from the message when it fails
        // (moon 2026-12-19: every video showed "GetFile failed … fileId=
        // 41989: TDLib error 404: Not Found" and no chunk ever landed).
        val live = liveFile(channelId, messageId, cachedId) ?: return ByteArray(0)
        val fileId = live.first
        val initialFile = live.second
        val totalSize = initialFile.size
        if (totalSize > 0L && offset >= totalSize) return ByteArray(0)
        val remaining = if (totalSize > 0L) totalSize - offset else Long.MAX_VALUE
        val want = minOf(length.toLong(), remaining)
        if (want <= 0L) return ByteArray(0)
        val wantEnd = offset + want

        var available = downloadedPrefixSize(fileId, offset).coerceAtLeast(0L)
        if (available < want) {
            // Reuse the stretch TDLib is already downloading when it covers
            // this request. A new DownloadFile with a different offset or
            // limit cancels the one running, which starved slow files.
            val stretch = activeStretch[key]
            val covered = stretch != null &&
                stretch.size == 2 &&
                offset >= stretch[0] &&
                wantEnd <= stretch[1]
            if (!covered) {
                val stretchEnd = offset + maxOf(want, MIN_STRETCH_BYTES)
                val limit = if (totalSize > 0L) {
                    minOf(stretchEnd, totalSize) - offset
                } else {
                    stretchEnd - offset
                }
                if (limit <= 0L) return ByteArray(0)
                // Asynchronous request: TDLib returns at once and downloads
                // the stretch in its single window for this file.
                val dlRes = telegramManager.send(
                    TdApi.DownloadFile(fileId, 32, offset, limit, false),
                )
                if (dlRes.isFailure) {
                    AppLog.w(
                        "TDLOCAL",
                        "DownloadFile failed msg=$messageId offset=$offset limit=$limit: " +
                            "${dlRes.exceptionOrNull()?.message}",
                    )
                    messageFileIdCache.remove(key)
                    activeStretch.remove(key)
                    return ByteArray(0)
                }
                activeStretch[key] = longArrayOf(offset, offset + limit)
            }
            // Return as soon as a useful prefix is on disk. Waiting for the
            // whole request made slow Telegram files look stuck and tripped
            // the player's read timeout before the first chunk landed.
            val need = minOf(want, EARLY_RETURN_BYTES)
            val got = awaitDownloadedPrefix(fileId, offset, need)
            if (got > available) available = got
            if (got < need) {
                // The stretch may have been cancelled or finished without
                // the bytes. Drop it so the next call starts a new one.
                val stateRes = telegramManager.send(TdApi.GetFile(fileId))
                val local = if (stateRes.isSuccess) stateRes.getOrThrow().local else null
                if (local?.isDownloadingActive != true || got <= 0L) {
                    activeStretch.remove(key)
                }
            }
        }

        if (available <= 0L) {
            AppLog.w(
                "TDLOCAL",
                "no downloaded prefix msg=$messageId offset=$offset want=$want",
            )
            activeStretch.remove(key)
            messageFileIdCache.remove(key)
            return ByteArray(0)
        }

        // Refresh the file size after the download. Read only the ready
        // prefix through TDLib's cache reader. Reading TDLib's partial local
        // file directly is unsafe: a sparse file can return unwritten holes,
        // which Media3 sees as a malformed container.
        val freshRes = telegramManager.send(TdApi.GetFile(fileId))
        val freshFile = if (freshRes.isSuccess) freshRes.getOrThrow() else initialFile
        val sizeNow = if (freshFile.size > 0L) freshFile.size else totalSize
        val maxBySize = if (sizeNow > 0L) (sizeNow - offset).coerceAtLeast(0L) else available
        val toRead = minOf(want, available, maxBySize).toInt()
        if (toRead <= 0) return ByteArray(0)

        val readRes = telegramManager.send(TdApi.ReadFilePart(fileId, offset, toRead.toLong()))
        val data = if (readRes.isSuccess) readRes.getOrThrow().data else null
        if (data != null && data.isNotEmpty()) return data
        AppLog.w(
            "TDLOCAL",
            "ReadFilePart failed msg=$messageId offset=$offset count=$toRead: " +
                "${readRes.exceptionOrNull()?.message}",
        )
        activeStretch.remove(key)
        return ByteArray(0)
    }

    /**
     * The file id for [messageId] together with its current [TdApi.File],
     * repaired when it has gone stale.
     *
     * [cachedId] is whatever we remembered (this run, an earlier run, or a
     * saved value). `GetFile` proves it still exists; on failure the id is
     * dropped and the message is asked again with `GetMessage`, which is
     * the only source of a true id. Null means neither step worked, so the
     * caller reports "no bytes" and the window retries with a backoff.
     */
    private suspend fun liveFile(
        channelId: Long,
        messageId: Long,
        cachedId: Int,
    ): Pair<Int, TdApi.File>? {
        val key = channelId to messageId
        val id = cachedId
        if (id != 0) {
            val res = telegramManager.send(TdApi.GetFile(id))
            if (res.isSuccess) return id to res.getOrThrow()
            AppLog.w(
                "TDLOCAL",
                "fileId=$id for msg=$messageId is stale (${res.exceptionOrNull()?.message}) — asking the message again",
            )
            messageFileIdCache.remove(key)
            activeStretch.remove(key)
        }
        val fresh = lookupFileId(channelId, messageId).getOrElse {
            AppLog.w(
                "TDLOCAL",
                "could not re-resolve msg=$messageId: ${it.message}",
            )
            return null
        }
        if (fresh == 0) {
            AppLog.w("TDLOCAL", "msg=$messageId holds no file — nothing to read")
            messageFileIdCache.remove(key)
            return null
        }
        messageFileIdCache[key] = fresh
        if (fresh != cachedId) {
            AppLog.i("TDLOCAL", "file id for msg=$messageId refreshed: $cachedId -> $fresh")
        }
        val res = telegramManager.send(TdApi.GetFile(fresh))
        if (!res.isSuccess) {
            AppLog.w(
                "TDLOCAL",
                "GetFile failed msg=$messageId fileId=$fresh: ${res.exceptionOrNull()?.message}",
            )
            messageFileIdCache.remove(key)
            return null
        }
        return fresh to res.getOrThrow()
    }

    private suspend fun downloadedPrefixSize(fileId: Int, offset: Long): Long {
        val res = telegramManager.send(TdApi.GetFileDownloadedPrefixSize(fileId, offset))
        return if (res.isSuccess) res.getOrThrow().size.coerceAtLeast(0L) else -1L
    }

    private suspend fun awaitDownloadedPrefix(
        fileId: Int,
        offset: Long,
        need: Long,
    ): Long {
        val startedAt = SystemClock.elapsedRealtime()
        var best = downloadedPrefixSize(fileId, offset).coerceAtLeast(0L)
        var prefixErrors = 0
        while (best < need) {
            if (SystemClock.elapsedRealtime() - startedAt >= DOWNLOAD_WAIT_TIMEOUT_MS) break
            delay(PREFIX_POLL_MS)
            val prefix = downloadedPrefixSize(fileId, offset)
            if (prefix >= 0L) {
                prefixErrors = 0
                if (prefix > best) best = prefix
            } else {
                prefixErrors++
                if (prefixErrors >= 3) break
            }
        }
        if (best < need) {
            AppLog.w(
                "TDLOCAL",
                "DownloadFile wait ended fileId=$fileId offset=$offset got=$best need=$need",
            )
        }
        return best
    }

    /**
     * Drop TDLib's own downloaded copy of a message's file.
     *
     * The in-app player keeps its own 8 MB chunk window and deletes chunks as
     * they are watched, so without this TDLib's dir grows to the whole video
     * even though nothing in the app needs those bytes any more. Called by
     * TdByteWindow under its download mutex, and only after the chunks it
     * holds are complete — a later read simply re-downloads its range.
     *
     * [messageFileIdCache] only knows files this process has read, so after a
     * restart (exactly when Clear Cache runs) the id has to be looked up with
     * `GetMessage` first. Returning true on an unknown message would make
     * Clear Cache report success without deleting anything — that was the
     * leak. True now means either "deleted" or "the message holds no file";
     * a failed lookup or delete returns false so the caller can say so.
     */
    override suspend fun deleteCachedFile(channelId: Long, messageId: Long): Boolean {
        return try {
            activeStretch.remove(channelId to messageId)
            val lookup = fileIdFor(channelId, messageId)
            if (lookup.isFailure) {
                AppLog.w(
                    "TDSTREAM",
                    "could not look up msg=$messageId: " +
                        "${lookup.exceptionOrNull()?.message}",
                )
                return false
            }
            val fileId = lookup.getOrThrow()
            if (fileId == 0) return true
            val res = telegramManager.send(TdApi.DeleteFile(fileId))
            if (!res.isSuccess) {
                AppLog.w("TDSTREAM", "DeleteFile failed for msg=$messageId: ${res.exceptionOrNull()?.message}")
            }
            res.isSuccess
        } catch (e: Exception) {
            AppLog.w("TDSTREAM", "DeleteFile threw for msg=$messageId: ${e.message}")
            false
        }
    }

    /**
     * Stops TDLib downloading a file, then drops what it already wrote.
     *
     * A range read (`readFileRange` → `DownloadFile(offset, length)`) can
     * leave TDLib downloading the rest of the file in the background: the
     * player/addon client stops reading, but nothing tells TDLib to stop,
     * so a 700 MB file arrives for a 6 MB seek (moon's 2026-11-25, Nuvio
     * through the addon). `DeleteFile` on its own does not stop an active
     * download — it is re-fetched on the next read — so
     * `CancelDownloadFile` goes first. `onlyIfPending=false` is required:
     * `true` would only cancel downloads that have not started yet.
     *
     * `DeleteFile` still runs after the cancel, because cancelling keeps
     * the partial bytes on disk (and any file TDLib considers complete),
     * and the next play must start clean rather than read a half file.
     *
     * Same file-id lookup as [deleteCachedFile] — memory cache first, then
     * `GetMessage` — so this works for a file this process never read
     * (a restart, or a client that connected after the download began).
     */
    override suspend fun cancelDownload(channelId: Long, messageId: Long): Boolean {
        return try {
            activeStretch.remove(channelId to messageId)
            val lookup = fileIdFor(channelId, messageId)
            if (lookup.isFailure) {
                AppLog.w(
                    "TDSTREAM",
                    "cancel: could not look up msg=$messageId: " +
                        "${lookup.exceptionOrNull()?.message}",
                )
                return false
            }
            val fileId = lookup.getOrThrow()
            if (fileId == 0) {
                AppLog.i("TDSTREAM", "cancel msg=$messageId: no video/file — nothing to stop")
                return true
            }
            val cancelled = telegramManager.send(TdApi.CancelDownloadFile(fileId, false))
            if (cancelled.isSuccess) {
                AppLog.i("TDSTREAM", "cancel: stopped TDLib download fileId=$fileId (msg=$messageId)")
            } else {
                AppLog.w(
                    "TDSTREAM",
                    "CancelDownloadFile failed for msg=$messageId fileId=$fileId: " +
                        "${cancelled.exceptionOrNull()?.message}",
                )
            }
            val deleted = telegramManager.send(TdApi.DeleteFile(fileId))
            if (!deleted.isSuccess) {
                AppLog.w(
                    "TDSTREAM",
                    "DeleteFile after cancel failed for msg=$messageId fileId=$fileId: " +
                        "${deleted.exceptionOrNull()?.message}",
                )
            }
            cancelled.isSuccess && deleted.isSuccess
        } catch (e: Exception) {
            AppLog.w("TDSTREAM", "cancelDownload threw for msg=$messageId: ${e.message}")
            false
        }
    }

    /**
     * The file id both [deleteCachedFile] and [cancelDownload] act on:
     * [messageFileIdCache] first, then one `GetMessage` lookup.
     *
     * A `failure` means the lookup itself did not happen; `success(0)`
     * means the message really holds no downloadable file. Callers must
     * keep those two apart — reading a failed lookup as "no file" is how
     * a delete used to report success without freeing anything.
     */
    private suspend fun fileIdFor(channelId: Long, messageId: Long): Result<Int> {
        val key = channelId to messageId
        val cached = messageFileIdCache[key]
        if (cached != null) {
            // Delete and cancel must act on a live id too: a stale one makes
            // both calls fail and the download keeps running (moon 2026-12-19).
            val check = telegramManager.send(TdApi.GetFile(cached))
            if (check.isSuccess) return Result.success(cached)
            AppLog.w(
                "TDSTREAM",
                "fileId=$cached for msg=$messageId is stale (${check.exceptionOrNull()?.message}) — asking the message again",
            )
            messageFileIdCache.remove(key)
            activeStretch.remove(key)
        }
        return lookupFileId(channelId, messageId).onSuccess { fileId ->
            if (fileId == 0) {
                AppLog.i("TDSTREAM", "msg=$messageId holds no video/file — nothing to delete")
            } else {
                messageFileIdCache[key] = fileId
                AppLog.i("TDSTREAM", "resolved fileId=$fileId for msg=$messageId via GetMessage")
            }
        }
    }

    /**
     * Shrinks TDLib's download cache to [maxBytes] with `OptimizeStorage`.
     *
     * The per-message `DeleteFile` path can only drop files the library
     * still maps to a channel message. Everything else TDLib downloaded
     * (a file served to Stremio/Nuvio whose row is gone, an interrupted
     * download, an old library entry) stayed on disk forever — the
     * "935 MB that cannot be cleared". `OptimizeStorage` is what the
     * official Telegram clients use for Clear cache: it knows every file
     * TDLib tracks and deletes the least recently used ones until the
     * cache fits, keeping its own state consistent.
     *
     * Only video, document and audio files are considered, so poster and
     * thumbnail images (which the library shows constantly) survive.
     * [keepRecentSeconds] protects downloads that are being written right
     * now.
     */
    override suspend fun trimDownloadCache(maxBytes: Long, keepRecentSeconds: Int): Int {
        return try {
            val types = arrayOf<TdApi.FileType>(
                TdApi.FileTypeVideo(),
                TdApi.FileTypeDocument(),
                TdApi.FileTypeAudio(),
            )
            // TDLib reads -1 as its DEFAULT limits (age limit 23 hours,
            // count 40000), not as "no limit". With -1 the age pass left
            // every file touched in the last 23 hours on disk, so Clear
            // Cache freed nothing recent (moon 2026-12-17). To clear all,
            // ttl=0 and count=0 delete everything immediately; to only
            // shrink to maxBytes, ttl=Int.MAX_VALUE disables the age pass
            // so the size limit alone picks the oldest files.
            val clearingAll = maxBytes <= 0L
            val ttl = if (clearingAll) 0 else Int.MAX_VALUE
            val count = if (clearingAll) 0 else Int.MAX_VALUE
            val res = telegramManager.send(
                TdApi.OptimizeStorage(
                    maxBytes.coerceAtLeast(0L),
                    ttl,
                    count,
                    keepRecentSeconds.coerceAtLeast(0),
                    types,
                    longArrayOf(), // all chats
                    longArrayOf(), // nothing excluded
                    false,
                    0,
                ),
            )
            if (res.isFailure) {
                AppLog.w("CACHE", "OptimizeStorage failed: ${res.exceptionOrNull()?.message}")
                -1
            } else {
                val stats = res.getOrThrow()
                AppLog.i(
                    "CACHE",
                    "TDLib cache trimmed to ${maxBytes / (1024 * 1024)} MB — " +
                        "${stats.size / (1024 * 1024)} MB in ${stats.count} file(s) left",
                )
                // The count of files TDLib still tracks, of these types.
                // 0 lets Clear Cache skip its per-file lookups.
                stats.count
            }
        } catch (e: Exception) {
            AppLog.w("CACHE", "OptimizeStorage threw: ${e.message}")
            -1
        }
    }

    /** True once TDLib answered 404 for the whole list (all chats loaded). */
    @Volatile private var mainListLoaded = false
    @Volatile private var archiveListLoaded = false
    private val chatsLoadMutex = Mutex()

    private fun isChatNotFound(res: Result<*>): Boolean {
        val text = res.exceptionOrNull()?.message?.lowercase().orEmpty()
        return text.contains("chat not found") || text.contains("chat_not_found")
    }

    private fun isAllChatsLoadedError(res: Result<*>): Boolean {
        val text = res.exceptionOrNull()?.message?.lowercase().orEmpty()
        return text.contains("error 404")
    }

    /**
     * Makes sure TDLib knows [channelId] before a message/history lookup.
     *
     * A wiped or fresh TDLib database does not know the chat ids the
     * library still holds, so GetChat/GetMessage answer "Chat not found"
     * (moon 2026-12-17: every video failed after the database wipe).
     * LoadChats pulls chat list pages from the server; GetChat is tried
     * after every page so loading stops as soon as the chat is known.
     *
     * The old code set `chatsLoaded = true` before loading. Leaving the
     * Detail page cancels the warmer mid-load or the player's 90 s read
     * timeout fires, and from then on every lookup skipped loading and
     * failed with "Chat not found". Now a list is marked loaded only on
     * TDLib's 404 answer, so an interrupted load simply resumes next time.
     */
    private suspend fun ensureChatLoaded(channelId: Long): Boolean {
        val first = telegramManager.send(TdApi.GetChat(channelId))
        if (first.isSuccess) return true
        // Only an unknown chat is fixed by loading chat lists; an auth or
        // network error would just waste requests.
        if (!isChatNotFound(first)) return false
        return chatsLoadMutex.withLock {
            val again = telegramManager.send(TdApi.GetChat(channelId))
            if (again.isSuccess) return@withLock true
            if (!isChatNotFound(again)) return@withLock false
            if (!mainListLoaded && loadChatList(channelId, TdApi.ChatListMain())) {
                return@withLock true
            }
            if (!archiveListLoaded && loadChatList(channelId, TdApi.ChatListArchive())) {
                return@withLock true
            }
            telegramManager.send(TdApi.GetChat(channelId)).isSuccess
        }
    }

    /** Pulls chat list pages until [channelId] resolves or TDLib reports
     *  the list exhausted (404). Marks the list loaded only on that 404. */
    private suspend fun loadChatList(channelId: Long, list: TdApi.ChatList): Boolean {
        var guard = 0
        while (guard++ < 50) {
            val res = telegramManager.send(TdApi.LoadChats(list, 100))
            if (res.isFailure) {
                if (isAllChatsLoadedError(res)) {
                    if (list is TdApi.ChatListMain) mainListLoaded = true
                    else if (list is TdApi.ChatListArchive) archiveListLoaded = true
                    AppLog.i("TDSTREAM", "chat list exhausted while loading chat $channelId")
                } else {
                    AppLog.w(
                        "TDSTREAM",
                        "LoadChats failed while loading chat $channelId: " +
                            "${res.exceptionOrNull()?.message}",
                    )
                }
                return false
            }
            if (telegramManager.send(TdApi.GetChat(channelId)).isSuccess) {
                AppLog.i("TDSTREAM", "chat $channelId loaded from chat list")
                return true
            }
        }
        return telegramManager.send(TdApi.GetChat(channelId)).isSuccess
    }

    /**
     * Asks Telegram for one message and pulls out its file id.
     *
     * `Result.success(0)` means the message really has no downloadable file
     * (text, sticker, poll…); a `Result.failure` means the lookup itself did
     * not happen, which is a different answer and must not be read as "clean".
     * Content types match [readFileRange] on purpose: if streaming can use a
     * file here, this can delete it, and nothing else is touched.
     */
    private suspend fun lookupFileId(channelId: Long, messageId: Long): Result<Int> {
        // Load the chat first (moon 2026-12-17 Ramayana): after
        // the TDLib wipe + fresh login the channel is not in
        // TDLib's chat list yet, so GetMessage failed with
        // "Chat not found" and chunk 0 never downloaded.
        // TMPlayer loads chats on open; we must too.
        // GetChat alone cannot fetch an unknown chat; the
        // chat list must be loaded from the server first
        // (moon 2026-12-17: every video Chat not found
        // after the wipe, GetChat did not fix it).
        ensureChatLoaded(channelId)
        return telegramManager.send(TdApi.GetMessage(channelId, messageId)).map { msg ->
            when (val c = msg.content) {
                is TdApi.MessageDocument -> c.document.document?.id ?: 0
                is TdApi.MessageVideo -> c.video.video?.id ?: 0
                else -> 0
            }
        }
    }

    override suspend fun getMe(): MsProfile {
        return try {
            val result = telegramManager.send(TdApi.GetMe())
            if (result.isFailure) {
                Log.e("TdlibBackend", "getMe failed", result.exceptionOrNull())
                return MsProfile(id = 0, firstName = "Telegram User", username = null, phone = "")
            }
            val user = result.getOrThrow()
            MsProfile(
                id = user.id,
                firstName = user.firstName,
                username = user.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" },
                phone = user.phoneNumber,
            )
        } catch (e: Exception) {
            Log.e("TdlibBackend", "getMe exception", e)
            MsProfile(id = 0, firstName = "Telegram User", username = null, phone = "")
        }
    }

    override suspend fun logout() {
        telegramManager.logout()
        _authState.value = BackendAuthState.LOGGED_OUT
    }

    /**
     * Saved Messages is the private chat with yourself, so its id is our own
     * user id. (The old version also called createPrivateChat for this — one
     * useless request per backup operation.)
     */
    private suspend fun getSavedMessagesChatId(): Long? {
        val me = getMe()
        return if (me.id == 0L) null else me.id
    }

    /**
     * Uploads the backup document and WAITS until Telegram really has it
     * (moon's 2026-11-09).
     *
     * The old version deleted the temp file immediately after sendMessage()
     * returned — but sendMessage() returns the moment the message is queued;
     * TDLib is still reading the local file at that point. Deleting it killed
     * the upload, Telegram dropped the message, and the app still logged
     * "uploaded new backup msg N" while Saved Messages stayed empty.
     *
     * The file now lives in filesDir (not cacheDir, which the system can clear
     * mid-upload) and is only removed once the remote copy is complete.
     */
    /**
     * Dead-link probe: one GetMessage, and the error text is read instead of
     * swallowed. TDLib answers "Message not found" / "MESSAGE_ID_INVALID"
     * for a deleted message and something else for a failed request — the
     * two must not be confused, or a network hiccup marks the whole library
     * dead.
     */
    override suspend fun messageExists(channelId: Long, messageId: Long): Boolean? {
        return try {
            ensureChatLoaded(channelId)
            val res = telegramManager.send(TdApi.GetMessage(channelId, messageId))
            if (res.isSuccess) return true
            val text = res.exceptionOrNull()?.message?.lowercase().orEmpty()
            when {
                // An unknown chat is NOT a dead link (it only means TDLib
                // has not loaded that chat yet) — answer "unknown".
                text.contains("chat not found") || text.contains("chat_not_found") -> null
                text.contains("not found") ||
                    text.contains("message_id_invalid") ||
                    text.contains("channel_invalid") -> false
                else -> null
            }
        } catch (e: Exception) {
            Log.e("TdlibBackend", "messageExists failed", e)
            null
        }
    }

    override suspend fun uploadBackup(bytes: ByteArray, fileName: String): Long? {
        val chatId = getSavedMessagesChatId() ?: return null
        val dir = java.io.File(context.filesDir, "backup_upload").apply { mkdirs() }
        // Clear leftovers from an interrupted earlier run.
        dir.listFiles()?.forEach { if (it.name != fileName) it.delete() }
        val tempFile = java.io.File(dir, fileName)
        return try {
            tempFile.writeBytes(bytes)
            val doc = TdApi.InputMessageDocument(
                TdApi.InputFileLocal(tempFile.absolutePath),
                null,
                true,
                TdApi.FormattedText("#MoonStreamBackup MoonStream library backup", emptyArray())
            )
            val sendMsg = TdApi.SendMessage(chatId, null, null, null, null, doc)
            val res = telegramManager.send(sendMsg)
            if (res.isFailure) {
                Log.e("TdlibBackend", "uploadBackup: sendMessage failed: ${res.exceptionOrNull()?.message}")
                tempFile.delete()
                return null
            }
            val msgId = res.getOrThrow().id
            val uploaded = awaitUploadComplete(chatId, msgId)
            if (uploaded) {
                tempFile.delete()
                msgId
            } else {
                // Keep the local file: the message may still land, and keeping
                // it is what lets a later attempt reuse the same bytes.
                Log.e("TdlibBackend", "uploadBackup: msg $msgId never finished uploading")
                com.moon.moonstream.util.AppLog.e(
                    "BACKUP",
                    "Telegram never finished receiving backup msg $msgId — is the connection ok?",
                )
                null
            }
        } catch (e: Exception) {
            Log.e("TdlibBackend", "uploadBackup failed", e)
            null
        }
    }

    /**
     * Polls the just-sent message until its document reports a completed
     * remote copy. Returns false if the message disappears (the upload was
     * cancelled) or the timeout passes.
     */
    private suspend fun awaitUploadComplete(
        chatId: Long,
        messageId: Long,
        timeoutMs: Long = 120_000L,
    ): Boolean {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            val res = try {
                telegramManager.send(TdApi.GetMessage(chatId, messageId))
            } catch (e: Exception) {
                null
            }
            if (res != null) {
                if (res.isFailure) {
                    Log.w("TdlibBackend", "awaitUploadComplete: message $messageId vanished")
                    return false
                }
                val content = res.getOrThrow().content
                if (content is TdApi.MessageDocument) {
                    val remote = content.document.document?.remote
                    if (remote != null && remote.isUploadingCompleted) return true
                }
            }
            kotlinx.coroutines.delay(400)
        }
        return false
    }

    override suspend fun getBackupMessage(messageId: Long): BackupRef? {
        val chatId = getSavedMessagesChatId() ?: return null
        return try {
            // Direct fetch by id (moon's 2026-11-07 fix): unlike the
            // text search, this works the moment the message is sent.
            val res = telegramManager.send(TdApi.GetMessage(chatId, messageId))
            if (res.isFailure) return null
            val msg = res.getOrThrow()
            if (msg.content !is TdApi.MessageDocument) return null
            val doc = (msg.content as TdApi.MessageDocument).document
            val fileId = doc.document?.id ?: return null
            // A message that exists but whose file Telegram hasn't fully
            // received is not a usable backup — the old check said "verified"
            // for it, which is how a broken upload looked successful.
            if (doc.document?.remote?.isUploadingCompleted != true) return null
            BackupRef(messageId = msg.id, fileId = fileId, date = msg.date.toLong())
        } catch (e: Exception) {
            Log.e("TdlibBackend", "getBackupMessage failed", e)
            null
        }
    }

    /**
     * Backup documents found by searching Saved Messages.
     *
     * Text search is the cheap way, but Telegram's search index lags behind
     * new messages — a backup uploaded seconds ago (or, before the upload fix,
     * one that never fully arrived) simply isn't there yet, which made
     * "restore" report "No backup found" while the file was sitting in Saved
     * Messages. [recentBackupDocs] reads the chat history directly as the
     * reliable fallback.
     */
    private suspend fun searchBackupDocs(limit: Int): List<BackupRef> {
        val chatId = getSavedMessagesChatId() ?: return emptyList()
        return try {
            val query = TdApi.SearchChatMessages(
                chatId,
                null,
                "#MoonStreamBackup",
                null,
                0L,
                0,
                limit,
                null
            )
            val res = telegramManager.send(query)
            if (res.isFailure) return emptyList()
            val found = res.getOrThrow()
            (found.messages ?: emptyArray())
                .filter { it.content is TdApi.MessageDocument }
                .mapNotNull { msg ->
                    val doc = (msg.content as TdApi.MessageDocument).document
                    val fileId = doc.document?.id ?: return@mapNotNull null
                    BackupRef(messageId = msg.id, fileId = fileId, date = msg.date.toLong())
                }
        } catch (e: Exception) {
            Log.e("TdlibBackend", "searchBackupDocs failed", e)
            emptyList()
        }
    }

    /**
     * Backup documents in the newest messages of Saved Messages, found
     * without any search: neither the chat nor the message index is involved.
     */
    private suspend fun recentBackupDocs(limit: Int = 60): List<BackupRef> {
        val chatId = getSavedMessagesChatId() ?: return emptyList()
        return try {
            // from_message_id = 0 means "start from the newest message".
            val res = telegramManager.send(TdApi.GetChatHistory(chatId, 0L, 0, limit, false))
            if (res.isFailure) {
                Log.e("TdlibBackend", "recentBackupDocs failed", res.exceptionOrNull())
                return emptyList()
            }
            (res.getOrThrow().messages ?: emptyArray()).mapNotNull { msg ->
                val content = msg.content as? TdApi.MessageDocument ?: return@mapNotNull null
                val doc = content.document
                val looksLikeBackup = doc.fileName.startsWith("MoonStream_backup") ||
                    content.caption?.text.orEmpty().contains("#MoonStreamBackup")
                if (!looksLikeBackup) return@mapNotNull null
                val fileId = doc.document?.id ?: return@mapNotNull null
                BackupRef(messageId = msg.id, fileId = fileId, date = msg.date.toLong())
            }
        } catch (e: Exception) {
            Log.e("TdlibBackend", "recentBackupDocs failed", e)
            emptyList()
        }
    }

    override suspend fun findLatestBackup(): BackupRef? {
        val fromSearch = searchBackupDocs(10)
        val fromHistory = recentBackupDocs()
        return (fromSearch + fromHistory).maxByOrNull { it.date }
    }

    override suspend fun findAllBackups(): List<BackupRef> {
        return (searchBackupDocs(100) + recentBackupDocs())
            .distinctBy { it.messageId }
            .sortedByDescending { it.date }
    }

    override suspend fun deleteBackup(ref: BackupRef): Boolean {
        val chatId = getSavedMessagesChatId() ?: return false
        return try {
            val res = telegramManager.send(
                TdApi.DeleteMessages(chatId, longArrayOf(ref.messageId), true),
            )
            res.isSuccess
        } catch (e: Exception) {
            Log.e("TdlibBackend", "deleteBackup failed", e)
            false
        }
    }

    override suspend fun downloadBackup(ref: BackupRef): ByteArray? {
        return try {
            // DownloadFile returns before the bytes are on disk, so wait for
            // "downloading completed" before reading — otherwise a restore
            // could read a half-written file (same async trap as the upload).
            telegramManager.send(TdApi.DownloadFile(ref.fileId, 1, 0L, 0L, true))
            var path: String? = null
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < 120_000L) {
                val res = telegramManager.send(TdApi.GetFile(ref.fileId))
                val file = if (res.isSuccess) res.getOrThrow() else null
                if (file?.local?.isDownloadingCompleted == true) {
                    path = file.local?.path
                    break
                }
                kotlinx.coroutines.delay(300)
            }
            val localPath = path
            if (!localPath.isNullOrBlank()) {
                val downloadedFile = java.io.File(localPath)
                if (downloadedFile.exists()) downloadedFile.readBytes() else null
            } else null
        } catch (e: Exception) {
            Log.e("TdlibBackend", "downloadBackup failed", e)
            null
        }
    }
}
