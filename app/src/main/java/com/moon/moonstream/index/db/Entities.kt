package com.moon.moonstream.index.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Phase 3: the on-phone library database.
 *
 * One [MediaItemEntity] groups every file of the same title inside one
 * channel (a movie, a series, or an anime). Individual Telegram files live
 * in [StreamFileEntity]. Files the parser couldn't identify land in
 * [UnmatchedFileEntity] for the Link-to-Title flow.
 */

/** A movie / series / anime entry in the library. */
@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelId: Long,
    val title: String,
    /** Lower-cased, punctuation-stripped title used for grouping + matching. */
    val normalizedTitle: String,
    val year: String?,
    /** "movie" | "series" | "anime" */
    val type: String,
    val imdbId: String?,
    val tmdbId: Int?,
    /** Kitsu anime ID for AniSkip intro lookup. Set at index time for anime. */
    val kitsuId: String? = null,
    /** AniList anime ID for AniSkip API. Set at index time for anime. */
    val anilistId: String? = null,
    /**
     * Stremio-facing ID: real `tt...` when matched, else synthetic `tg...`
     * (see StremioIds). Set at index time; backfilled for older rows.
     */
    val stremioId: String? = null,
    val posterUrl: String?,
    /** Landscape backdrop (Cinemeta `background` / TMDB backdrop / Kitsu cover)
     *  for the detail header. Null → header falls back to the portrait poster. */
    val backdropUrl: String? = null,
    val overview: String?,
    val totalSize: Long,
    val episodeCount: Int,
    val fileCount: Int,
    val updatedAt: Long,
    /** Unused since 2026-11-14 (Hide feature removed — moon never used it).
     *  Column retained so no migration is needed. */
    val hidden: Boolean = false,
    /** User-created via the Create screen (never auto-matched / re-matched). */
    val isCustom: Boolean = false,
    /** Comma-separated genres (e.g. "Action,Drama"), for Watch Stats.
     * Null = indexed before v15 or the provider had none. */
    val genres: String? = null,
    /** Original language ISO code (e.g. "ml", "en", "ko"), for Watch Stats
     * By language and for identifying Asian dramas. Null = indexed
     * before v16 or the provider had none. */
    val originalLanguage: String? = null,
    /** Country ISO code (e.g. "IN", "US", "KR"), for Watch Stats By
     * country. Null = indexed before v16 or the provider had none. */
    val country: String? = null,
    /** Provider says this is an adult / erotic title (moon's 2026-12-14).
     * Null = not checked yet; Detail refresh / play refresh fills it. */
    val isAdult: Boolean? = null,
)

/** 18+ for Detail + Library filter. Stored provider flag first; genre
 * names cover older entries indexed before isAdult existed. */
fun MediaItemEntity.isAdultTitle(): Boolean =
    isAdult == true || genres.orEmpty().split(',').any {
        it.trim().lowercase() in setOf("erotic", "erotica", "hentai", "adult")
    }

/** One Telegram file attached to a media item. */
@Entity(
    tableName = "stream_files",
    indices = [
        Index(value = ["channelId", "messageId"], unique = true),
        Index(value = ["mediaId"]),
    ],
)
data class StreamFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: Long,
    val channelId: Long,
    val messageId: Long,
    val fileName: String,
    val fileSize: Long,
    val season: Int?,
    val episode: Int?,
    /** Last episode for multi-episode files (e.g. "E7-8" → episode=7, episodeEnd=8). Null = single. */
    val episodeEnd: Int? = null,
    val quality: String,
    /**
     * Telegram edit stamp of the message this file came from (0 = never
     * edited). A change means the uploader fixed the caption, so the scan
     * re-indexes the file (moon's 2026-11-09).
     */
    val editDate: Long = 0,
)

/**
 * Continue-watching entry: what the user last played.
 * (moon's pick 2026-11-01 — v1 tracks "played X ago", not exact position,
 * since external players don't report position back.)
 */
@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: Long,
    val streamFileId: Long,
    val title: String,
    val episodeLabel: String?,
    val posterUrl: String?,
    val playedAt: Long,
    /** Last playback position in ms for in-player Resume (0 = none). */
    val positionMs: Long = 0,
    /** Total duration in ms for progress bar (0 = unknown). */
    val durationMs: Long = 0,
    /** When this file was watched to the end (>=90%), or null if never.
     *  The player clears positionMs to 0 on a finished watch (Kodi rule),
     *  so without this the stats can never see a finish (moon's 2026-11-13:
     *  fully-watched movies never showed as Finished). Set by the player
     *  close handler; sticky once set. */
    val finishedAt: Long? = null,
)

/**
 * Display row for the Home "Continue watching" strip (fix 2026-11-05).
 *
 * A projection of watch_progress LEFT JOIN media_items, so the poster and
 * title stay correct after a re-index (the old version copied them at insert
 * time and showed a blank letter tile when the copy was stale).
 */
data class ContinueWatchingItem(
    val mediaId: Long,
    val streamFileId: Long,
    val title: String,
    val episodeLabel: String?,
    val posterUrl: String?,
    val imdbId: String?,
    val playedAt: Long,
    val positionMs: Long,
    val durationMs: Long,
    val year: Int?,
    val type: String?,
)

/** Watchlist entry: a title saved for later (moon's 2026-12-16).
 *  Title-level, one row per media item. */
@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val mediaId: Long,
    val addedAt: Long,
)

/** Display row for the Home Watchlist strip. */
data class WatchlistItem(
    val mediaId: Long,
    val title: String,
    val posterUrl: String?,
    val imdbId: String?,
    val addedAt: Long,
    val year: Int?,
    val type: String?,
)

/** Resume cursor per channel: newest message id already scanned. */
@Entity(tableName = "scan_cursors")
data class ScanCursorEntity(
    @PrimaryKey val channelId: Long,
    val lastMessageId: Long,
)

/** Files the parser couldn't identify — shown in Channels → Unmatched. */
@Entity(
    tableName = "unmatched_files",
    indices = [Index(value = ["channelId", "messageId"], unique = true)],
)
data class UnmatchedFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelId: Long,
    val messageId: Long,
    val fileName: String,
    val fileSize: Long,
    /** See [StreamFileEntity.editDate]. */
    val editDate: Long = 0,
    /**
     * The Telegram caption at index time (moon's 2026-11-09). Manual
     * channels show this instead of the raw filename, since their
     * filenames are often random letters while the caption has the
     * real title. Blank when there was no caption, or the file was
     * moved here by a tool that had no caption to save.
     */
    val caption: String = "",
)

/** Per-channel user settings: anime flag + soft-remove + sync timestamp. */
@Entity(tableName = "channel_config")
data class ChannelConfigEntity(
    @PrimaryKey val channelId: Long,
    val title: String,
    val enabled: Boolean = true,
    val isAnime: Boolean = false,
    /**
     * Manual channel (moon's 2026-11-09): never look this channel's files up
     * online. They go straight to Unmatched, so educational clips, lectures
     * and random uploads can't be filed under a similarly named film or show.
     * Marking and re-scanning from scratch turns existing wrong entries into
     * unmatched files.
     */
    val manualOnly: Boolean = false,
    /** Set by "Remove channel" — hides it from the list even though Telegram still lists it. */
    val removed: Boolean = false,
    /** Epoch millis of the last completed scan of this channel. 0 = never. */
    val lastSyncedAt: Long = 0L,
)

/** A subtitle file found during scanning. Linked to a media item when the
 *  scanner (or the user, via Attach) can map it; otherwise mediaId is null
 *  and it waits in the unlinked list. */
@Entity(
    tableName = "subtitle_files",
    indices = [
        Index(value = ["channelId", "messageId"], unique = true),
        Index(value = ["mediaId"]),
    ],
)
data class SubtitleFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelId: Long,
    val messageId: Long,
    val fileName: String,
    val fileSize: Long,
    /** Null until the subtitle is mapped to a library entry. */
    val mediaId: Long?,
    val season: Int?,
    val episode: Int?,
    /** e.g. "Mal", "Eng", "Hin" — "unknown" when the filename gives no hint. */
    val language: String,
    /** See [StreamFileEntity.editDate]. */
    val editDate: Long = 0,
)

/**
 * Light Library-grid record (optimization 10, 2026-12-16): only the fields
 * the grid, search, filters and sort need. Full MediaItemEntity (overview,
 * backdrop, provider ids, genres text) loads only on Detail open, so the
 * always-warm LibraryCache holds far less RAM on a large library.
 * isAdultTitle is computed in SQL from the stored flag / erotic genres.
 */
data class LibraryGridItem(
    val id: Long,
    val title: String,
    val titleLower: String,
    val year: String?,
    val type: String,
    val imdbId: String?,
    val posterUrl: String?,
    val totalSize: Long,
    val episodeCount: Int,
    val fileCount: Int,
    val isCustom: Boolean,
    val originalLanguage: String?,
    val isAdultTitle: Boolean,
    val isWatched: Boolean,
)

/** Distinct season count for one library entry, for poster badges. */
data class SeasonCount(
    val mediaId: Long,
    val seasons: Int,
)

/** "X Movies · Y Shows · Z Episodes" breakdown for one channel. */
data class ChannelBreakdown(
    val movies: Int,
    val shows: Int,
    val episodes: Int,
)
