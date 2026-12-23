package com.moon.moonstream.backend

import kotlinx.coroutines.flow.StateFlow

/**
 * The socket between MoonStream's screens and Telegram.
 *
 * Plain-words version: the app never talks to Telegram directly. It only
 * talks to THIS contract. The real [TdlibMoonStreamBackend] is plugged in
 * via [BackendProvider], and every screen keeps working without changing
 * a single line — because
 * they only ever spoke to this contract.
 *
 * The contract is deliberately Telegram-agnostic: no TDLib types, no
 * session strings, no API keys anywhere in it. The real implementation
 * lives in its own module and is none of the UI's business.
 */

/** What the app needs to know about the Telegram connection. */
enum class BackendAuthState {
    LOGGED_OUT, // show the login screen
    READY,      // session is live; channels/messages/files are readable
}

/** One file-bearing message inside a channel. */
data class MsMessage(
    /** Telegram message id (unique inside its channel). */
    val id: Long,
    val channelId: Long,
    /** e.g. "[S01 E16] Seven Deadly Sins [1080p].mkv" */
    val fileName: String,
    /** bytes, as reported by Telegram */
    val fileSize: Long,
    /** e.g. "video/x-matroska"; null when unknown */
    val mimeType: String?,
    /** epoch seconds */
    val date: Long,
    /** Telegram message caption (often has the clean release name); "" when none. */
    val caption: String = "",
    /**
     * Epoch seconds of the last edit (caption included); 0 = never edited.
     * Used to re-index a file when the uploader fixes its caption
     * (moon's 2026-11-09).
     */
    val editDate: Long = 0,
)

/** The logged-in Telegram user (for the Account screen). */
data class MsProfile(
    val id: Long,
    val firstName: String,
    /** "@username"; null when the user has none */
    val username: String?,
    /** "+9199…" — masked for display by the UI */
    val phone: String,
)

interface MoonStreamBackend {
    /** Observed by the app to decide login screen vs main screens. */
    val authState: StateFlow<BackendAuthState>

    /** Live titles for already-added channels only; never lists every chat
     *  (the old all-chats listing was removed 2026-12-22 — only added
     *  channels are ever looked at). */
    suspend fun channelTitles(channelIds: List<Long>): Map<Long, String> = emptyMap()

    /**
     * Up to [limit] file-bearing messages from [channelId], newest first,
     * starting *below* [fromMessageId] (pass 0 or Long.MAX_VALUE for the
     * newest page; pass the last seen id to page backwards).
     * Non-file messages (text, stickers…) are skipped by the implementation.
     */
    suspend fun fetchMessages(
        channelId: Long,
        fromMessageId: Long,
        limit: Int,
    ): List<MsMessage>

    /**
     * Same as [fetchMessages], but a Telegram failure THROWS instead of
     * looking like an empty channel. The scanner uses this: a frozen or
     * deleted account must stop the scan with an error, never read as
     * "nothing new" (moon 2026-12-23).
     */
    suspend fun fetchMessagesChecked(
        channelId: Long,
        fromMessageId: Long,
        limit: Int,
    ): List<MsMessage> = fetchMessages(channelId, fromMessageId, limit)

    /**
     * Raw bytes of a file, for the future streaming server (Phase 4/5).
     * Reads [length] bytes starting at [offset]. The implementation may
     * return fewer bytes at end-of-file, but never more than asked.
     */
    suspend fun readFileRange(
        channelId: Long,
        messageId: Long,
        offset: Long,
        length: Int,
    ): ByteArray

    /** The logged-in user. Only called when [authState] is READY. */
    suspend fun getMe(): MsProfile

    /** Ends the session and returns [authState] to LOGGED_OUT. */
    suspend fun logout()

    /** Upload raw bytes as a document to Saved Messages. Returns messageId or null. */
    suspend fun uploadBackup(bytes: ByteArray, fileName: String): Long?

    /** The newest #MoonStreamBackup document in Saved Messages, or null. */
    suspend fun findLatestBackup(): BackupRef?

    /**
     * Fetch one backup message by its id (direct lookup, no text search).
     * Used to verify an upload: a just-sent message isn't in Telegram's
     * search index yet, so the search-based check missed it every time.
     */
    suspend fun getBackupMessage(messageId: Long): BackupRef? = null

    /** ALL #MoonStreamBackup documents in Saved Messages (newest first). */
    suspend fun findAllBackups(): List<BackupRef> = emptyList()

    /** Delete one backup message from Saved Messages. */
    suspend fun deleteBackup(ref: BackupRef): Boolean = false

    /** Download a backup document's full bytes. */
    suspend fun downloadBackup(ref: BackupRef): ByteArray?

    /**
     * Delete the locally downloaded bytes of a file (moon's pick 2026-11-02:
     * auto-delete the stream cache after watching). Default no-op returning
     * false — the TDLib backend overrides this with TdApi.DeleteFile.
     */
    suspend fun deleteCachedFile(channelId: Long, messageId: Long): Boolean = false

    /**
     * Stop TDLib from downloading this file any further, and drop the
     * bytes it already wrote to disk.
     *
     * `deleteCachedFile` alone is not enough while a download is running:
     * TDLib re-opens/re-fetches the file on the next read, and a range
     * request can leave a whole-file download running in the background
     * long after the player or addon client stopped reading (moon's
     * 2026-11-25: playing through Nuvio's addon player pulled the entire
     * file). So this sends `CancelDownloadFile` first and then
     * `DeleteFile`, using the same file-id lookup as [deleteCachedFile].
     *
     * Safe to call for a file that is not downloading. Returns true when
     * Telegram acknowledged the cancel and the local copy is gone (or the
     * message holds no downloadable file); false when the lookup or one of
     * the requests failed. Default no-op returning false, so a backend
     * without download control keeps compiling.
     */
    suspend fun cancelDownload(channelId: Long, messageId: Long): Boolean = false

    /**
     * Ask Telegram to shrink its own downloaded-file cache (video,
     * document and audio files only — posters and thumbnails are left
     * alone) down to at most [maxBytes], dropping the least recently
     * used files first. Files touched in the last [keepRecentSeconds]
     * seconds are spared, so an in-flight download is never killed.
     *
     * This is the only way to reclaim bytes TDLib downloaded but the
     * library no longer maps to a message — a file streamed to an
     * external player, a deleted library row, an interrupted download.
     * [deleteCachedFile] cannot reach those, which is why a cache could
     * grow to hundreds of MB and survive Clear Cache.
     *
     * Returns how many of those files TDLib kept after the trim — 0 means
     * none are left on disk. A backend that cannot trim returns -1 (the
     * default no-op), which callers must read as "unknown", never as
     * "empty": -1 must not be used to skip the per-file deletes.
     */
    suspend fun trimDownloadCache(maxBytes: Long, keepRecentSeconds: Int = 60): Int = -1

    /**
     * Does this message still exist in the channel? Used by the Dead-links
     * tool.
     *
     * `true` = it is there, `false` = Telegram says it is gone (deleted, or
     * the whole channel is gone), `null` = the check could not be made
     * (network, flood wait, unknown error). The null case matters: the old
     * tool inferred "deleted" from an empty history page, which is also what
     * a failed request returns, so a hiccup made every file look dead.
     */
    suspend fun messageExists(channelId: Long, messageId: Long): Boolean? = null
}

/** A backup document found in Saved Messages. */
data class BackupRef(
    val messageId: Long,
    val fileId: Int,
    val date: Long,
)
