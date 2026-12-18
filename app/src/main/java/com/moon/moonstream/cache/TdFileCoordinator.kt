package com.moon.moonstream.cache

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One lock per Telegram file, shared by the warmer, the in-app player, and
 * the addon server.
 *
 * TDLib has only one active download window for a file. A new DownloadFile
 * with a different offset moves that window instead of adding a second one.
 * All range reads for the same (channelId, messageId) go through
 * [withFileLock], so two readers cannot keep retargeting each other.
 */
object TdFileCoordinator {
    private val locks = ConcurrentHashMap<Pair<Long, Long>, Mutex>()

    suspend fun <T> withFileLock(
        channelId: Long,
        messageId: Long,
        block: suspend () -> T,
    ): T = locks.computeIfAbsent(channelId to messageId) { Mutex() }.withLock {
        block()
    }

    /** True while a player window is active or playback was just claimed. */
    fun isPlayingOrClaimed(channelId: Long, messageId: Long): Boolean =
        TdStreamCache.isActive(channelId, messageId) ||
            TdStreamCache.isPlayClaimed(channelId, messageId)
}
