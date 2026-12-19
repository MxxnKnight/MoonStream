package com.moon.moonstream.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.moon.moonstream.R
import com.moon.moonstream.cache.TdStreamCache
import com.moon.moonstream.ui.components.MsToast
import com.moon.moonstream.ui.player.PlayerUrls
import com.moon.moonstream.ui.player.StreamWarmer
import com.moon.moonstream.util.AppLog
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.moon.moonstream.backend.BackendProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moon.moonstream.index.db.MediaItemEntity
import com.moon.moonstream.index.db.MsDatabase
import com.moon.moonstream.index.db.isAdultTitle
import com.moon.moonstream.index.db.resolvePick
import com.moon.moonstream.index.db.StreamFileEntity
import com.moon.moonstream.index.db.SubtitleFileEntity
import com.moon.moonstream.index.db.WatchProgressEntity
import com.moon.moonstream.index.db.WatchlistEntity
import com.moon.moonstream.index.db.UnmatchedFileEntity
import com.moon.moonstream.index.match.MetadataMatcher
import com.moon.moonstream.index.parse.FilenameParser
import com.moon.moonstream.index.parse.normalizeTitle
import com.moon.moonstream.index.parse.SplitFiles
import com.moon.moonstream.index.scan.ScanManager
import com.moon.moonstream.index.scan.ScanPrefs
import com.moon.moonstream.ui.components.BareIconButton
import com.moon.moonstream.ui.components.EditMetadataSheet
import com.moon.moonstream.ui.components.FixMode
import com.moon.moonstream.ui.components.IosActionSheet
import com.moon.moonstream.ui.components.IosActionSheet
import com.moon.moonstream.ui.components.IosDialog
import com.moon.moonstream.ui.components.IosSheetButton
import com.moon.moonstream.ui.components.IosSpinner
import com.moon.moonstream.ui.components.LimePillButton
import com.moon.moonstream.ui.components.LimeTextButton
import com.moon.moonstream.ui.components.MetadataFixSheet
import com.moon.moonstream.ui.components.MetaPick
import com.moon.moonstream.ui.components.MsCard
import com.moon.moonstream.ui.components.MsOutlinePill
import com.moon.moonstream.ui.components.MsTextField
import com.moon.moonstream.ui.components.MsTagBadge
import com.moon.moonstream.ui.components.QualityChip
import com.moon.moonstream.ui.model.formatBytes
import com.moon.moonstream.ui.model.CreatePrefill
import com.moon.moonstream.ui.model.PrefillFile
import com.moon.moonstream.index.StremioIds
import com.moon.moonstream.ui.state.AppUiState
import com.moon.moonstream.ui.theme.MsColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Last Detail data, so returning from another tab paints instantly. */
private object DetailReturnCache {
    var mediaId: Long = 0L
    var media: MediaItemEntity? = null
    var files: List<StreamFileEntity> = emptyList()
    var subtitles: List<SubtitleFileEntity> = emptyList()
    var watchList: List<WatchProgressEntity> = emptyList()
}

/**
 * Title detail on REAL data (v0.7.0).
 *
 * Series/anime group streams by season: season pills → episode cards →
 * expandable file rows (copy link + delete per row). Movies keep the flat
 * file list, except split files, which group into one expandable card
 * per file (like an episode card). Subtitles indexed by the scanner show
 * per episode/file with their language; unlinked ones can be attached
 * by hand.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    mediaId: Long,
    onBack: () -> Unit,
    onOpenCreate: (CreatePrefill) -> Unit = {},
    onOpenDetail: (Long) -> Unit = {},
    onPlayInApp: (
        videoUrl: String, title: String, mediaTitle: String,
        mediaId: Long, streamFileId: Long,
    ) -> Unit = { _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val db = remember { MsDatabase.get(context) }
    val scope = rememberCoroutineScope()

    val cached = DetailReturnCache.takeIf { it.mediaId == mediaId }
    val media by db.mediaDao().observeById(mediaId)
        .collectAsState(initial = cached?.media)
    val files by db.streamDao().observeByMedia(mediaId)
        .collectAsState(initial = cached?.files ?: emptyList())
    val subtitles by db.subtitleDao().observeByMedia(mediaId)
        .collectAsState(initial = cached?.subtitles ?: emptyList())
    val channelId = media?.channelId
    // All unlinked subtitles, every channel (moon's 2026-11-22): the
    // list used to be scoped to this entry's channel, so an entry whose
    // channel held no subtitles showed nothing at all.
    val unlinkedSubs by db.subtitleDao().observeUnlinkedAll()
        .collectAsState(initial = emptyList())
    // Search (moon's 2026-11-15): the library can hold hundreds of
    // unlinked subtitles — a query filters them by filename.
    var unlinkedQuery by remember { mutableStateOf("") }
    val unlinkedFiltered = remember(unlinkedSubs, unlinkedQuery) {
        if (unlinkedQuery.isBlank()) unlinkedSubs
        else unlinkedSubs.filter { matchesName(it.fileName, unlinkedQuery) }
    }
    // "watched X ago" per file (moon's design 2026-11-02) — newest entry wins.
    val watchList by db.watchProgressDao().observeByMedia(mediaId)
        .collectAsState(initial = cached?.watchList ?: emptyList())
    LaunchedEffect(media, files, subtitles, watchList) {
        if (media != null) {
            DetailReturnCache.mediaId = mediaId
            DetailReturnCache.media = media
            DetailReturnCache.files = files
            DetailReturnCache.subtitles = subtitles
            DetailReturnCache.watchList = watchList
        }
    }
    var watchedAt by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    LaunchedEffect(watchList) {
        watchedAt = withContext(Dispatchers.Default) {
            watchList.groupBy { it.streamFileId }
                .mapValues { (_, rows) -> rows.maxOf { it.playedAt } }
        }
    }

    var fixMode by remember { mutableStateOf<FixMode?>(null) }
    var fixFile by remember { mutableStateOf<StreamFileEntity?>(null) }
    // Subtitle delete (moon 2026-12-17): popup like file delete —
    // move to unmatched (unlinked pool), delete, or cancel.
    var subToDelete by remember { mutableStateOf<SubtitleFileEntity?>(null) }
    subToDelete?.let { sub ->
        IosDialog(
            onDismiss = { subToDelete = null },
            title = "Delete subtitle",
            buttons = listOf(
                IosSheetButton(
                    label = "Move to unmatched",
                    onClick = {
                        scope.launch {
                            db.subtitleDao().unlink(sub.id)
                            MsToast.show("Moved to unmatched")
                        }
                        subToDelete = null
                    },
                ),
                IosSheetButton(
                    label = "Delete permanently",
                    isDestructive = true,
                    onClick = {
                        scope.launch {
                            db.subtitleDao().delete(sub.id)
                            MsToast.show("Subtitle removed")
                        }
                        subToDelete = null
                    },
                ),
                IosSheetButton(
                    label = "Cancel",
                    onClick = { subToDelete = null },
                ),
            ),
            content = {
                Text(
                    text = sub.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            },
        )
    }

    // Manual episode assignment dialog (moon's pick 2026-11-02).
    var setEpisodeFile by remember { mutableStateOf<StreamFileEntity?>(null) }
    var showAddStream by remember { mutableStateOf(false) }
    var showAddSubtitle by remember { mutableStateOf(false) }
    var attachSub by remember { mutableStateOf<SubtitleFileEntity?>(null) }
    var seasonIdx by remember { mutableStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    // Manual metadata editor, custom entries only (moon's 2026-11-14).
    var showEditMetadata by remember { mutableStateOf(false) }
    // "Move to" sheet + file-delete dialog (moon's 2026-11-15).
    var showMoveSheet by remember { mutableStateOf(false) }
    var fileToDelete by remember { mutableStateOf<StreamFileEntity?>(null) }
    // Instant play (moon's 2026-11-19): file ids already warmed this
    // Detail open, so a files re-emission never re-warms the same file.
    // Plain set, not state — nothing on screen reads it.
    val warmedIds = remember(mediaId) { mutableSetOf<Long>() }

    var detailLoaded by remember(mediaId) { mutableStateOf(false) }
    LaunchedEffect(mediaId) { kotlinx.coroutines.delay(400); detailLoaded = true }
    val m = media
    if (m == null && !detailLoaded) {
        Column(
            Modifier.fillMaxSize().background(MsColors.Bg).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)).background(MsColors.Surface))
            Box(Modifier.fillMaxWidth(0.6f).height(24.dp).clip(RoundedCornerShape(8.dp)).background(MsColors.Surface))
            Box(Modifier.fillMaxWidth(0.4f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(MsColors.Surface))
            Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(MsColors.Surface))
        }
        return
    }
    if (m == null) {
        // Entry was deleted (e.g. channel removed) — nothing fake to show.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MsColors.Bg),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "This entry no longer exists.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MsColors.TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "It may have been removed from its channel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                MsOutlinePill(
                    text = "Back",
                    onClick = onBack,
                    fontSize = 12,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        return
    }

    val isSeries = m.type == "series" || m.type == "anime"
    val isAnime = m.type == "anime"
    val totalsLine = if (isSeries) {
        "${m.episodeCount} EP · ${formatBytes(m.totalSize)}"
    } else {
        "${m.fileCount} file${if (m.fileCount == 1) "" else "s"} · ${formatBytes(m.totalSize)}"
    }
    // Watch dropdown (moon's 2026-12-16): button in the empty area
    // right of year/totals; menu = Mark as watched (whole entry) /
    // Wish to watch (watchlist toggle).
    val inWatchlist by db.watchlistDao().observeIsInWatchlist(mediaId)
        .collectAsState(initial = false)

    // Mark files watched (whole entry or one season): every file gets
    // a finished stamp, resume cleared. Files never played get a fresh
    // finished row so episode grey-out + stats see them.
    fun markFilesWatched(targets: List<StreamFileEntity>, label: String) {
        scope.launch(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val existing = watchList.associateBy { it.streamFileId }
                targets.forEach { f ->
                    val row = existing[f.id]
                    if (row != null) {
                        db.watchProgressDao().updatePosition(f.id, 0L, row.durationMs, now)
                        db.watchProgressDao().markFinished(f.id, now)
                    } else {
                        db.watchProgressDao().upsert(
                            WatchProgressEntity(
                                mediaId = mediaId,
                                streamFileId = f.id,
                                title = m.title,
                                episodeLabel = if (f.season != null && f.episode != null) {
                                    "S${f.season} E${f.episode}"
                                } else null,
                                posterUrl = m.posterUrl,
                                playedAt = now,
                                positionMs = 0L,
                                durationMs = 0L,
                                finishedAt = now,
                            ),
                        )
                    }
                }
                withContext(Dispatchers.Main) { MsToast.show(label) }
            } catch (e: Exception) {
                AppLog.e("DETAIL", "markWatched FAILED: ${e.message}")
            }
        }
    }

    // Landscape backdrop for the header (moon's 2026-11-06): Cinemeta
    // `background`, fetched once per entry and cached in the DB — the header
    // then recomposes from the observeById flow. Free, no key, and never
    // re-fetched once stored.
    LaunchedEffect(m.id, m.imdbId, m.backdropUrl) {
        if (m.backdropUrl != null || m.imdbId.isNullOrBlank()) return@LaunchedEffect
        val url = withContext(Dispatchers.IO) {
            MetadataMatcher.fetchBackdrop(m.imdbId!!, m.type)
        }
        if (url != null) db.mediaDao().updateBackdropUrl(m.id, url)
    }

    // Instant play (moon's 2026-11-19): while the user is looking at
    // this title, quietly warm the file they are most likely to play —
    // the continue-watch target, else the first file (part 1 for a
    // split file) — so the first frame comes from local disk instead
    // of waiting on Telegram. Silent, best effort, and cancelled the
    // moment the user leaves the page. Keyed on the files list going
    // from empty to loaded, so later re-emissions never restart it.
    LaunchedEffect(files.isNotEmpty()) {
        if (files.isEmpty()) return@LaunchedEffect
        val latest = try {
            withContext(Dispatchers.IO) { db.watchProgressDao().latestForMedia(m.id) }
        } catch (e: Exception) { null }
        // Warm pick (moon 2026-12-18): resume file first;
        // else the biggest 1080p file (the one he plays),
        // else the biggest file. Series: resume episode
        // file wins the same way.
        val target = latest?.let { rec -> files.find { it.id == rec.streamFileId } }
            ?: files.filter { it.quality.contains("1080", ignoreCase = true) }
                .maxByOrNull { it.fileSize }
            ?: files.maxByOrNull { it.fileSize }
            ?: return@LaunchedEffect
        // Split file: warm part 1 edges, plus the part containing the
        // estimated resume offset (moon's 2026-12-11).
        val sequence = SplitFiles.sequenceFor(files, target)
        val first = sequence.first()
        if (!warmedIds.add(first.id)) return@LaunchedEffect
        var resumeFile: StreamFileEntity? = null
        var resumeOffset: Long? = null
        if (latest != null && latest.positionMs > 10_000L && latest.durationMs > 0L) {
            val totalSize = sequence.sumOf { it.fileSize.coerceAtLeast(0L) }
            if (totalSize > 0L) {
                var remaining = (
                    totalSize.toDouble() * latest.positionMs.toDouble() /
                        latest.durationMs.toDouble()
                    ).toLong().coerceIn(0L, totalSize - 1L)
                for (part in sequence) {
                    if (remaining < part.fileSize) {
                        resumeFile = part
                        resumeOffset = remaining
                        break
                    }
                    remaining -= part.fileSize
                }
            }
        }
        StreamWarmer.warm(
            context,
            first,
            resumeOffset = if (resumeFile?.id == first.id) resumeOffset else null,
        )
        val resumePart = resumeFile
        if (resumePart != null && resumePart.id != first.id && warmedIds.add(resumePart.id)) {
            StreamWarmer.warm(
                context,
                resumePart,
                resumeOffset = resumeOffset,
                warmEdges = false,
            )
        }
    }

    // Instant play cleanup (moon's 2026-11-19): the moment the user
    // leaves this page WITHOUT playing, the warmed chunks are deleted
    // right here — they never wait for the next player close. A file
    // that IS played is unmarked in playInApp/playContinue before
    // navigation, so the sweep skips it. The player-close sweep stays
    // as a backstop (e.g. app killed while on Detail).
    DisposableEffect(mediaId) {
        onDispose { TdStreamCache.clearWarmed(context) }
    }

    // Stream URLs served by the in-phone server: /stream/file/<mediaId>/<fileId>
    // (same shape the server advertises in its /stream responses).
    val streamBase = "http://${AppUiState.currentIp}:${AppUiState.port}"

    fun copyLink(file: StreamFileEntity) {
        clipboard.setText(AnnotatedString("$streamBase/stream/file/${m.id}/${file.id}"))
        MsToast.show("Stream link copied")
    }

    /** Open the system "Play with" sheet so the phone's own video players
     *  (VLC, mpvRx, …) handle the stream. Needs the server running.
     *  Custom-added subtitles are passed via intent extras so mpvRx/VLC
     *  can load them (moon's question 2026-11-01). */
    fun playTitle(file: StreamFileEntity): String =
        if (file.season != null && file.episode != null) {
            "${m.title} S${file.season}E${file.episode}"
        } else {
            m.title
        }

    /**
     * Record the watch — WITHOUT losing the saved position (resume fix
     * 2026-11-09). This used to be delete-then-insert, which zeroed the row at
     * the same moment the player was reading it: every play from Detail
     * started at 0:00 and the Resume button never showed. It is also not
     * container-related — MKV saves exactly like MP4, the position was simply
     * being wiped a few milliseconds after being read.
     */
    fun recordWatch(file: StreamFileEntity) {
        scope.launch(Dispatchers.IO) {
            try {
                val epLabel = if (file.season != null && file.episode != null) {
                    "S${file.season} E${file.episode}" +
                        (if (file.episodeEnd != null) "-${file.episodeEnd}" else "")
                } else null
                val dao = db.watchProgressDao()
                val now = System.currentTimeMillis()
                val touched = dao.touchOpened(
                    streamFileId = file.id, mediaId = m.id, title = m.title,
                    episodeLabel = epLabel, posterUrl = m.posterUrl, playedAt = now,
                )
                // First ever play of this file: create the row (position 0).
                if (touched == 0) {
                    dao.upsert(
                        com.moon.moonstream.index.db.WatchProgressEntity(
                            mediaId = m.id,
                            streamFileId = file.id,
                            title = m.title,
                            episodeLabel = epLabel,
                            posterUrl = m.posterUrl,
                            playedAt = now,
                        )
                    )
                }
            } catch (e: Exception) { /* never break playback for logging */ }
        }
    }

    /** Per-file play: the player auto-resumes when a position is saved
     *  (moon's pick 2026-11-06 — no prompt box).
     *  0.15.0: plays via tdfile:// when the DB knows the size — no server needed. */
    fun playInApp(file: StreamFileEntity) {
        if (!com.moon.moonstream.util.isOnline(context)) {
            MsToast.show("No internet connection — cannot play")
            return
        }
        // Split file (.001, .002, … — moon's 2026-11-15): always play
        // from part 1, so the resume position and watch row live on one
        // file. The player joins the parts either way.
        val sequence = SplitFiles.sequenceFor(files, file)
        val first = sequence.first()
        // Instant play: this file IS being played, so the Detail-exit
        // sweep must leave its warmed chunks alone (the player reads
        // them). Unmark every warmed part, including the resume part,
        // BEFORE navigating — dispose fires on the way out.
        sequence.forEach { TdStreamCache.unmarkWarmed(it.channelId, it.messageId) }
        onPlayInApp(
            PlayerUrls.stream(m.id, first.id), playTitle(first), m.title,
            m.id, first.id,
        )
        recordWatch(first)
    }

    /**
     * Header Play = continue watching (moon's pick 2026-11-02): opens the
     * episode/file he last watched and resumes exactly where he left —
     * no prompt, the button itself means "continue".
     */
    fun playContinue() {
        // 0.15.0: in-app playback via tdfile:// needs no server.
        scope.launch(Dispatchers.IO) {
            val latest = try {
                db.watchProgressDao().latestForMedia(m.id)
            } catch (e: Exception) { null }
            val target = latest?.let { rec -> files.find { it.id == rec.streamFileId } }
                ?: files.firstOrNull()
            withContext(Dispatchers.Main) {
                if (target == null) {
                    MsToast.show("No files to play yet")
                    return@withContext
                }
                // Split file: play from part 1 (same as playInApp).
                val sequence = SplitFiles.sequenceFor(files, target)
                val first = sequence.first()
                // Instant play: played, not abandoned — keep its warmed
                // chunks, including the resume part (see playInApp).
                sequence.forEach { TdStreamCache.unmarkWarmed(it.channelId, it.messageId) }
                onPlayInApp(
                    PlayerUrls.stream(m.id, first.id), playTitle(first), m.title,
                    m.id, first.id,
                )
                recordWatch(first)
            }
        }
    }

    fun playExternal(file: StreamFileEntity) {
        if (!AppUiState.serverOn) {
            MsToast.show("Turn the server on first, then play")
            return
        }
        val uri = Uri.parse("$streamBase/stream/file/${m.id}/${file.id}")
        val mime = mimeForFile(file.fileName)
        // Build subtitle URIs for external players (mpvRx, VLC).
        // Only custom-added subtitles (not MKV-embedded) — those come from
        // our /subtitles endpoint.
        val subUris = subtitles.mapNotNull { sub ->
            try {
                Uri.parse("$streamBase/sub/${sub.id}")
            } catch (e: Exception) { null }
        }.toTypedArray()
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // mpv-android / mpvRx: "subs" extra (array of Uri).
            if (subUris.isNotEmpty()) {
                putExtra("subs", subUris)
                // VLC: also try "subtitles" extra.
                putExtra("subtitles", subUris)
            }
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Play with"))
            // Record the watch (one row per file — delete-then-insert).
            scope.launch(Dispatchers.IO) {
                try {
                    val epLabel = if (file.season != null && file.episode != null) {
                        "S${file.season} E${file.episode}" +
                            (if (file.episodeEnd != null) "-${file.episodeEnd}" else "")
                    } else null
                    val dao = db.watchProgressDao()
                    dao.deleteByStreamFile(file.id)
                    dao.upsert(
                        com.moon.moonstream.index.db.WatchProgressEntity(
                            mediaId = m.id,
                            streamFileId = file.id,
                            title = m.title,
                            episodeLabel = epLabel,
                            posterUrl = m.posterUrl,
                            playedAt = System.currentTimeMillis(),
                        )
                    )
                } catch (e: Exception) { /* never break playback for logging */ }
            }
        } catch (e: ActivityNotFoundException) {
            MsToast.show("No video player found on this phone")
        }
    }

    fun deleteFile(file: StreamFileEntity) {
        scope.launch {
            db.streamDao().deleteById(file.id)
            db.mediaDao().refreshAggregates(m.id, System.currentTimeMillis())
            // Same as a move (moon's 2026-11-10): don't leave an entry
            // with zero files behind.
            db.mediaDao().deleteIfEmpty(m.id)
            AppLog.i("DETAIL", "Delete file: '${file.fileName}' from '${m.title}'")
            MsToast.show("File removed")
        }
    }

    /**
     * Move one file back to the unmatched list (moon's 2026-11-15): the
     * file stays in Telegram and can be re-attached from Channels
     * (Re-check / manual attach) instead of being gone for good.
     */
    fun moveFileToUnmatched(file: StreamFileEntity) {
        scope.launch(Dispatchers.IO) {
            db.unmatchedDao().insert(
                UnmatchedFileEntity(
                    channelId = file.channelId,
                    messageId = file.messageId,
                    fileName = file.fileName,
                    fileSize = file.fileSize,
                    editDate = file.editDate,
                ),
            )
            db.streamDao().deleteById(file.id)
            db.mediaDao().refreshAggregates(m.id, System.currentTimeMillis())
            db.mediaDao().deleteIfEmpty(m.id)
            AppLog.i("DETAIL", "Move to unmatched: '${file.fileName}' from '${m.title}'")
            withContext(Dispatchers.Main) {
                MsToast.show("Moved to unmatched")
            }
        }
    }

    /** FIX_TITLE apply: re-run the matcher on the picked title, update the row. */
    fun applyFixTitle(picked: MetaPick) {
        scope.launch(Dispatchers.IO) {
            val key = ScanPrefs.getTmdbKey(context)
            val omdbKey = ScanPrefs.getOmdbKey(context)
            // Use the PICKED type (the tab the result came from), not the
            // entry's old type — fixing a wrongly-typed entry (e.g. a series
            // indexed as a movie) must re-match as the correct type,
            // otherwise the matcher finds the old wrong title again and the
            // update appears to do nothing (moon's #Love case 2026-11-02).
            val targetType = picked.type ?: m.type
            // Pass the PICKED IMDb id (moon's 2026-11-22): without it the
            // matcher re-searches by title+year and re-finds the same wrong
            // film — two "Beautiful" 2011s, and Fix Title "updated" the
            // entry with the same wrong description and poster. The id
            // makes it a direct lookup of the film he actually picked.
            val full = MetadataMatcher.match(picked.title, picked.year, targetType, isAnime, key, imdbId = picked.imdbId, omdbKey = omdbKey)
                ?.let { MetadataMatcher.enrichFromCinemeta(it, targetType) }
            db.mediaDao().updateMetadata(
                id = m.id,
                title = full?.title ?: picked.title,
                norm = normalizeTitle(full?.title ?: picked.title),
                year = full?.year ?: picked.year,
                imdbId = full?.imdbId ?: picked.imdbId,
                tmdbId = full?.tmdbId ?: picked.tmdbId,
                posterUrl = full?.posterUrl ?: picked.posterUrl,
                backdropUrl = full?.backdropUrl ?: m.backdropUrl,
                overview = full?.overview ?: picked.overview,
                // A fixed title may now have a real tt ID — the Stremio ID
                // follows it; otherwise keep the stable synthetic one.
                stremioId = StremioIds.forNewItem(
                    m.channelId,
                    normalizeTitle(full?.title ?: picked.title),
                    full?.imdbId ?: picked.imdbId,
                ),
                type = targetType,
                genres = full?.genres?.takeIf { it.isNotEmpty() }?.joinToString(",") ?: m.genres,
                originalLanguage = full?.originalLanguage ?: m.originalLanguage,
                country = full?.country ?: m.country,
                isAdult = full?.isAdult ?: picked.isAdult ?: m.isAdult,
                now = System.currentTimeMillis(),
            )
            AppLog.i("DETAIL", "Fix Metadata: '${m.title}' -> '${full?.title ?: picked.title}' (${full?.imdbId ?: picked.imdbId ?: "no id"})")
            withContext(Dispatchers.Main) {
                MsToast.show(
                    if (targetType != m.type) "Metadata updated — now listed as ${targetType.replaceFirstChar { it.uppercase() }}"
                    else "Metadata updated"
                )
            }
        }
    }

    /** Refresh button: re-run the matcher on THIS entry's own title and
     *  fill in whatever is missing (genre, language, country, fresher
     *  poster/overview). Files untouched, type untouched. Passing the
     *  stored IMDb id makes the matcher do a direct lookup when it has one
     *  (more accurate, fewer calls). A field the lookup has nothing for
     *  keeps its current value — refresh never wipes data. */
    fun refreshMetadata() {
        if (refreshing) return
        refreshing = true
        scope.launch(Dispatchers.IO) {
            val key = ScanPrefs.getTmdbKey(context)
            val omdbKey = ScanPrefs.getOmdbKey(context)
            val full = MetadataMatcher.match(
                m.title, m.year, m.type, isAnime, key,
                imdbId = m.imdbId, omdbKey = omdbKey,
            )?.let { MetadataMatcher.enrichFromCinemeta(it, m.type) }
            if (full == null) {
                withContext(Dispatchers.Main) {
                    refreshing = false
                    MsToast.show("No fresh data found")
                }
                return@launch
            }
            db.mediaDao().updateMetadata(
                id = m.id,
                title = full.title,
                norm = normalizeTitle(full.title),
                year = full.year ?: m.year,
                imdbId = full.imdbId ?: m.imdbId,
                tmdbId = full.tmdbId ?: m.tmdbId,
                posterUrl = full.posterUrl ?: m.posterUrl,
                backdropUrl = full.backdropUrl ?: m.backdropUrl,
                overview = full.overview ?: m.overview,
                stremioId = StremioIds.forNewItem(
                    m.channelId,
                    normalizeTitle(full.title),
                    full.imdbId ?: m.imdbId,
                ),
                type = m.type,
                genres = full.genres?.takeIf { it.isNotEmpty() }?.joinToString(",") ?: m.genres,
                originalLanguage = full.originalLanguage ?: m.originalLanguage,
                country = full.country ?: m.country,
                isAdult = full.isAdult ?: m.isAdult,
                now = System.currentTimeMillis(),
            )
            AppLog.i("DETAIL", "Refresh metadata: '${m.title}' (re-matched as '${full.title}')")
            withContext(Dispatchers.Main) {
                refreshing = false
                MsToast.show("Metadata refreshed")
            }
        }
    }

    /** Move this entry to another tab (Series <-> Anime). Just flips the
     *  type — title, poster and files stay exactly as they are. The
     *  Library (which watches the DB) moves the card to the new tab
     *  by itself. */
    fun moveToType(newType: String) {
        if (newType == m.type) return
        scope.launch(Dispatchers.IO) {
            db.mediaDao().updateType(m.id, newType)
            AppLog.i("DETAIL", "Move to: '${m.title}' ${m.type} -> $newType")
            withContext(Dispatchers.Main) {
                MsToast.show("Moved to ${newType.replaceFirstChar { it.uppercase() }}")
            }
        }
    }

    /**
     * "Move to Custom" (moon's 2026-11-15): turn a wrongly-matched entry
     * into a local one — files stay, wrong provider data goes, and the
     * edit pencil appears so he can set his own title/poster.
     */
    fun makeLocal() {
        scope.launch(Dispatchers.IO) {
            db.mediaDao().convertToLocal(m.id, System.currentTimeMillis())
            AppLog.i("DETAIL", "Move to Custom: '${m.title}'")
            withContext(Dispatchers.Main) {
                MsToast.show("Moved to Custom — use the pencil to set your poster")
            }
        }
    }

    /** FIX_FILE apply: move one file to the picked title (find or create). */
    fun applyFixFile(file: StreamFileEntity, picked: MetaPick) {
        scope.launch(Dispatchers.IO) {
            val norm = normalizeTitle(picked.title)
            val now = System.currentTimeMillis()
            // Use the picked type, not the source entry's type (same fix as
            // applyFixTitle — a file moved to a series must match as series).
            val targetType = picked.type ?: m.type
            // Resolve by identity, strongest first (moon's 2026-11-22):
            // a same-title entry from another year is a different work,
            // not the target.
            var target = db.mediaDao().resolvePick(
                picked.mediaId, picked.imdbId, norm, picked.year,
            )
            // FIX 2026-11-05: if target exists but lacks IMDb ID, update it
            // (needed for Skip Intro via IntroDB)
            if (target != null && target.imdbId.isNullOrBlank() && !picked.imdbId.isNullOrBlank()) {
                db.mediaDao().updateImdbId(target.id, picked.imdbId!!)
                target = db.mediaDao().getById(target.id)
            }
            // Same entry the file is already under — moving would be a
            // no-op, so say so instead of a fake "moved" toast.
            if (target != null && target.id == m.id) {
                AppLog.i("DETAIL", "Move file: '${file.fileName}' already under '${m.title}' — no move")
                withContext(Dispatchers.Main) {
                    MsToast.show("Already under ${m.title}")
                }
                return@launch
            }
            if (target == null) {
                val key = ScanPrefs.getTmdbKey(context)
                val omdbKey = ScanPrefs.getOmdbKey(context)
                // Same picked-id lookup as Fix Title (moon's 2026-11-22):
                // a title re-search here could build the new entry from
                // the wrong same-title film instead of the picked one.
                val full = MetadataMatcher.match(picked.title, picked.year, targetType, isAnime, key, imdbId = picked.imdbId, omdbKey = omdbKey)
                    ?.let { MetadataMatcher.enrichFromCinemeta(it, targetType) }
                val newId = db.mediaDao().upsert(
                    MediaItemEntity(
                        channelId = m.channelId,
                        title = full?.title ?: picked.title,
                        normalizedTitle = norm,
                        year = full?.year ?: picked.year,
                        type = targetType,
                        imdbId = full?.imdbId ?: picked.imdbId,
                        tmdbId = full?.tmdbId ?: picked.tmdbId,
                        stremioId = StremioIds.forNewItem(
                            m.channelId, norm, full?.imdbId ?: picked.imdbId,
                        ),
                        posterUrl = full?.posterUrl ?: picked.posterUrl,
                        backdropUrl = full?.backdropUrl,
                        overview = full?.overview ?: picked.overview,
                        genres = full?.genres?.joinToString(","),
                        originalLanguage = full?.originalLanguage,
                        country = full?.country,
                        isAdult = full?.isAdult ?: picked.isAdult,
                        totalSize = 0L,
                        episodeCount = 0,
                        fileCount = 0,
                        updatedAt = now,
                    ),
                )
                // Re-fetch by the id just created (moon's 2026-11-22):
                // a title lookup here could return a same-title entry
                // from another year instead of the new one.
                target = db.mediaDao().getById(newId) ?: return@launch
            }
            db.streamDao().moveToMedia(file.id, target.id)
            db.mediaDao().refreshAggregates(m.id, now)
            db.mediaDao().refreshAggregates(target.id, now)
            // Bug (moon's 2026-11-10): when the moved file was the entry's
            // only stream, the old entry stayed in the library with zero
            // files. Drop entries left empty by the move.
            db.mediaDao().deleteEmpty()
            AppLog.i("DETAIL", "Move file: '${file.fileName}' '${m.title}' -> '${target.title}'")
            withContext(Dispatchers.Main) {
                MsToast.show("File moved to ${target.title}")
            }
        }
    }

    /** Merge this entry into the picked one (moon's 2026-11-28): its
     *  files, subtitles and resume spots move to the target, this
     *  entry is deleted, and the target's Detail opens in its place.
     *  (The picked entry keeps its own title and poster.) */
    fun applyMerge(picked: MetaPick) {
        val targetId = picked.mediaId ?: return
        val sourceId = m.id
        if (targetId == sourceId) return
        scope.launch(Dispatchers.IO) {
            // stream_files and subtitle_files both carry a unique
            // (channelId, messageId) index, so a plain move would throw
            // when the target already holds the same file — drop the
            // source's duplicate rows first (the target keeps its copy).
            val targetStreamKeys = db.streamDao().listByMedia(targetId)
                .map { it.channelId to it.messageId }.toSet()
            db.streamDao().listByMedia(sourceId)
                .filter { (it.channelId to it.messageId) in targetStreamKeys }
                .forEach { db.streamDao().deleteById(it.id) }
            val targetSubKeys = db.subtitleDao().listByMedia(targetId)
                .map { it.channelId to it.messageId }.toSet()
            db.subtitleDao().listByMedia(sourceId)
                .filter { (it.channelId to it.messageId) in targetSubKeys }
                .forEach { db.subtitleDao().delete(it.id) }
            db.streamDao().moveAllToMedia(sourceId, targetId)
            db.subtitleDao().moveAllToMedia(sourceId, targetId)
            // Resume spots follow the files (the Library merge doesn't
            // do this yet — the move helper exists for exactly this).
            db.watchProgressDao().moveAllToMedia(sourceId, targetId)
            db.mediaDao().deleteById(sourceId)
            db.mediaDao().refreshAggregates(targetId, System.currentTimeMillis())
            // Safety net: delete any entries left empty (moon's 2026-11-04).
            db.mediaDao().deleteEmpty()
            withContext(Dispatchers.Main) {
                MsToast.show("Merged into ${picked.title}")
                onOpenDetail(targetId)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MsColors.Bg)
            .verticalScroll(rememberScrollState()),
    ) {
        // Poster header (real art, or initial tile for title-only entries).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .background(MsColors.SurfaceAlt),
            contentAlignment = Alignment.Center,
        ) {
            // Landscape backdrop for the header (moon's 2026-11-06): the
            // portrait poster cropped into this wide box is what made the
            // zoomed look. Backdrop first, portrait poster as fallback.
            if (m.backdropUrl != null || m.posterUrl != null) {
                AsyncImage(
                    model = m.backdropUrl ?: com.moon.moonstream.util.PosterStyle.displayUrl(
                        m.posterUrl, m.imdbId,
                        com.moon.moonstream.index.scan.ScanPrefs.getPosterStyle(context),
                        com.moon.moonstream.index.scan.ScanPrefs.getPosterTemplate(context),
                    ),
                    contentDescription = m.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = m.title.take(1).uppercase(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 72.sp,
                    color = MsColors.Accent.copy(alpha = 0.6f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC000000)),
                        ),
                    ),
            )
            BareIconButton(
                icon = Icons.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Custom entries get an edit pencil instead of refresh
                // (moon's 2026-11-14): no provider knows a hand-made
                // entry, so re-fetching is useless — and a wrong re-match
                // could overwrite his own words.
                if (m.isCustom) {
                    BareIconButton(
                        icon = Icons.Outlined.Edit,
                        contentDescription = "Edit metadata",
                        tint = Color.White,
                        onClick = { showEditMetadata = true },
                    )
                } else if (refreshing) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        IosSpinner(size = 22.dp)
                    }
                } else {
                    BareIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "Refresh metadata",
                        tint = Color.White,
                        onClick = { refreshMetadata() },
                    )
                }
            }
            Text(
                text = m.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
            )
        }

        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
              ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                // One line: year/type, 18+ tag, totals. Long data
                // shrinks the text instead of overlapping/wrapping
                // (moon's 2026-12-16).
                val metaLine = "${m.year ?: "—"} · " +
                    "${m.type.replaceFirstChar { it.uppercase() }} · $totalsLine"
                val metaFontSize = when {
                    metaLine.length > 40 -> 11.sp
                    metaLine.length > 34 -> 12.sp
                    metaLine.length > 28 -> 13.sp
                    else -> 14.sp
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "${m.year ?: "—"} · ${m.type.replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = metaFontSize,
                        maxLines = 1,
                        softWrap = false,
                        color = MsColors.TextSecondary,
                    )
                    if (m.isAdultTitle()) {
                        MsTagBadge("18+", color = Color(0xFFFF453A))
                    }
                    Text(
                        "· $totalsLine",
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = metaFontSize,
                        maxLines = 1,
                        softWrap = false,
                        color = MsColors.TextSecondary,
                    )
                }
                }
              }
                if (!m.overview.isNullOrBlank()) {
                    var expanded by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.animateContentSize(
                            animationSpec = tween(durationMillis = 250),
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                    Text(
                        m.overview!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MsColors.TextPrimary,
                        maxLines = if (expanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        // No ripple on tap (moon's fix 2026-11-12): the
                        // plot expands on tap, it shouldn't flash.
                        modifier = Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                        ) { expanded = !expanded },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                        ) { expanded = !expanded },
                    ) {
                        Text(
                            if (expanded) "Show less" else "Show more",
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MsColors.Accent,
                        )
                        Icon(
                            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = MsColors.Accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    }
                }
            }

            // Play (ChatGPT mockup pick, moon 2026-12-16): wide solid
            // accent button, then all actions in one dark card row.
            // Play row, Nuvio-style (moon's video 2026-12-16):
            // expanded = Play + check (watched) + plus (wishlist) +
            // white 3-dot; tapping 3-dot collapses to wide Play +
            // horizontal dots, tapping again expands. Active icons
            // turn white with a black glyph.
            var playExpanded by remember { mutableStateOf(false) }
            val watchedAll = files.isNotEmpty() && files.all { f ->
                watchList.any { it.streamFileId == f.id && it.finishedAt != null }
            }
            // Resume label (moon 2026-12-16): half-watched movie shows
            // "Resume", series shows "Resume S03 Ep 03".
            val resumeRec = watchList
                .filter {
                    it.positionMs > 10_000 &&
                        (it.durationMs <= 0 || it.positionMs < it.durationMs * 9 / 10)
                }
                .maxByOrNull { it.playedAt }
            val resumeFile = resumeRec?.let { rec -> files.find { it.id == rec.streamFileId } }
            val playLabel = when {
                resumeRec == null -> "Play"
                resumeFile?.episode != null -> {
                    val sn = (resumeFile.season ?: 0).toString().padStart(2, '0')
                    val ep = resumeFile.episode.toString().padStart(2, '0')
                    "Resume S$sn Ep $ep"
                }
                else -> "Resume"
            }
            // Smooth width animation (moon 2026-12-16): the check/plus
            // group grows 0 -> 112dp with one tween, so Play shrinks
            // evenly with no jump at the end. Dots rotate 90 degrees
            // with the same timing instead of swapping icon suddenly.
            val groupWidth by animateDpAsState(
                if (playExpanded) 112.dp else 0.dp,
                animationSpec = tween(280),
                label = "playGroupWidth",
            )
            val groupAlpha by animateFloatAsState(
                if (playExpanded) 1f else 0f,
                animationSpec = tween(280),
                label = "playGroupAlpha",
            )
            val dotsRotation by animateFloatAsState(
                if (playExpanded) 90f else 0f,
                animationSpec = tween(280),
                label = "dotsRotation",
            )
            val dotsBg by animateColorAsState(
                if (playExpanded) Color.White else MsColors.Surface,
                animationSpec = tween(280),
                label = "dotsBg",
            )
            val dotsTint by animateColorAsState(
                if (playExpanded) Color.Black else Color.White,
                animationSpec = tween(280),
                label = "dotsTint",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LimePillButton(
                    text = playLabel,
                    onClick = { playContinue() },
                    modifier = Modifier.weight(1f).height(52.dp),
                    fontSize = 16,
                    cornerRadius = 999,
                    icon = ImageVector.vectorResource(R.drawable.ic_lucide_circle_play),
                )
                Box(
                    modifier = Modifier
                        .width(groupWidth)
                        .clipToBounds()
                        .graphicsLayer { alpha = groupAlpha },
                ) {
                  Row(
                      modifier = Modifier.width(112.dp),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (watchedAll) Color.White else MsColors.Surface)
                            .clickable {
                                if (watchedAll) {
                                    // Toggle off (moon 2026-12-16): whole
                                    // entry back to unwatched.
                                    scope.launch(Dispatchers.IO) {
                                        files.forEach { f ->
                                            db.watchProgressDao().markUnwatched(f.id)
                                        }
                                        withContext(Dispatchers.Main) {
                                            MsToast.show("Marked as unwatched")
                                        }
                                    }
                                } else {
                                    markFilesWatched(files, "Marked as watched")
                                    scope.launch(Dispatchers.IO) {
                                        db.watchlistDao().remove(mediaId)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = "Mark as watched",
                            tint = if (watchedAll) Color.Black else Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (inWatchlist) Color.White else MsColors.Surface)
                            .clickable {
                                scope.launch(Dispatchers.IO) {
                                    if (inWatchlist) {
                                        db.watchlistDao().remove(mediaId)
                                        withContext(Dispatchers.Main) {
                                            MsToast.show("Removed from wishlist")
                                        }
                                    } else {
                                        db.watchlistDao().add(
                                            WatchlistEntity(
                                                mediaId = mediaId,
                                                addedAt = System.currentTimeMillis(),
                                            ),
                                        )
                                        withContext(Dispatchers.Main) {
                                            MsToast.show("Added to wishlist")
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (inWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = "Add to wishlist",
                            tint = if (inWatchlist) Color.Black else Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                  }
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(dotsBg)
                        .clickable { playExpanded = !playExpanded },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.MoreHoriz,
                        contentDescription = "More actions",
                        tint = dotsTint,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { rotationZ = dotsRotation },
                    )
                }
            }
            // Action bar segments (moon 2026-12-16): thin dividers
            // between items; press highlight fills the whole segment
            // top-to-bottom, divider-to-divider, end segments follow
            // the card corners.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(26.dp))
                    .background(MsColors.Surface),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailActionItem(
                    "Merge",
                    Icons.Outlined.CallMerge,
                    Modifier.weight(1f),
                    RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp),
                ) {
                    fixMode = FixMode.MERGE
                }
                ActionDivider()
                DetailActionItem(
                    "Subtitle",
                    ImageVector.vectorResource(R.drawable.ic_lucide_captions),
                    Modifier.weight(1f),
                ) { showAddSubtitle = true }
                ActionDivider()
                DetailActionItem("Fix", Icons.Outlined.AutoFixHigh, Modifier.weight(1f)) {
                    fixMode = FixMode.FIX_TITLE
                }
                ActionDivider()
                DetailActionItem("Add", Icons.Outlined.AddLink, Modifier.weight(1f)) {
                    showAddStream = true
                }
                ActionDivider()
                DetailActionItem(
                    "Move to",
                    Icons.Outlined.SwapHoriz,
                    Modifier.weight(1f),
                    RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
                ) {
                    showMoveSheet = true
                }
            }

            // Thin gray divider above the season list (moon's 2026-11-06):
            // 1dp, no extra spacing — it rides the column's normal gaps.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.12f)),
            )

            if (isSeries) {
                SeriesSeasons(
                    media = m,
                    files = files,
                    subtitles = subtitles,
                    seasonIdx = seasonIdx,
                    onSeason = { seasonIdx = it },
                    onPlay = { playInApp(it) },
                    onCopy = { copyLink(it) },
                    onDelete = { fileToDelete = it },
                    onFixFile = { fixFile = it; fixMode = FixMode.FIX_FILE },
                    onOpenExternal = { playExternal(it) },
                    onUnlinkSub = { sub -> subToDelete = sub },
                    watchedAt = watchedAt,
                    watchList = watchList,
                    onSetEpisode = { setEpisodeFile = it },
                    onMarkEpisodeWatched = { season, episode ->
                        markFilesWatched(
                            files.filter {
                                (it.season ?: 0) == season && it.episode == episode
                            },
                            "Episode marked as watched",
                        )
                    },
                    onMarkEpisodeUnwatched = { season, episode ->
                        scope.launch(Dispatchers.IO) {
                            try {
                                files.filter {
                                    (it.season ?: 0) == season && it.episode == episode
                                }.forEach { f ->
                                    db.watchProgressDao().markUnwatched(f.id)
                                }
                                withContext(Dispatchers.Main) {
                                    MsToast.show("Marked as unwatched")
                                }
                            } catch (e: Exception) {
                                AppLog.e("DETAIL", "markUnwatched FAILED: ${e.message}")
                            }
                        }
                    },
                    onMarkBeforeEpisode = { season, episode ->
                        markFilesWatched(
                            files.filter {
                                (it.season ?: 0) == season &&
                                    (it.episode ?: Int.MAX_VALUE) < episode
                            },
                            "Episodes before E$episode marked as watched",
                        )
                    },
                    onMarkSeasonWatched = { season ->
                        markFilesWatched(
                            files.filter { (it.season ?: 0) == season },
                            if (season == 0) {
                                "Marked as watched"
                            } else {
                                "Season $season marked as watched"
                            },
                        )
                    },
                )
            } else {
                // Movies: flat file list + subtitles section.
                Text(
                    "Files (${files.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MsColors.TextPrimary,
                )
                if (files.isEmpty()) {
                    Text(
                        "No files indexed for this entry yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MsColors.TextSecondary,
                    )
                }
                // Split files group into one expandable card per file
                // (moon's request 2026-11-19); lone files stay flat rows.
                val fileGroups = remember(files) { SplitFiles.groupFiles(files) }
                fileGroups.forEach { group ->
                    if (group.size > 1) {
                        SplitFileCard(
                            parts = group,
                            onPlay = { playInApp(it) },
                            onCopy = { copyLink(it) },
                            onDelete = { fileToDelete = it },
                            onFixFile = { fixFile = it; fixMode = FixMode.FIX_FILE },
                            onOpenExternal = { playExternal(it) },
                            watchedAt = watchedAt,
                            onSetEpisode = { setEpisodeFile = it },
                        )
                    } else {
                        val f = group[0]
                        StreamRow(
                            stream = f,
                            onPlay = { playInApp(f) },
                            onCopy = { copyLink(f) },
                            onDelete = { fileToDelete = f },
                            onFixFile = { fixFile = f; fixMode = FixMode.FIX_FILE },
                            onOpenExternal = { playExternal(f) },
                            watchedAt = watchedAt[f.id],
                            onSetEpisode = { setEpisodeFile = f },
                        )
                    }
                }
                SubtitleSection(
                    title = "Subtitles",
                    // Every subtitle attached to this movie (moon's
                    // 2026-11-22): the old season/episode filter hid
                    // attached subtitles that carried a parsed episode
                    // number, so they couldn't be seen or deleted.
                    subs = subtitles,
                    onUnlink = { sub -> subToDelete = sub },
                )
            }

            // Unlinked subtitles from every channel — attach by hand.
            if (unlinkedSubs.isNotEmpty()) {
                Text(
                    if (unlinkedQuery.isBlank()) "Unlinked subtitles (${unlinkedSubs.size})"
                    else if (unlinkedFiltered.isEmpty()) "No subtitles match \"$unlinkedQuery\""
                    else "${unlinkedFiltered.size} match${if (unlinkedFiltered.size == 1) "" else "es"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MsColors.TextPrimary,
                )
                Text(
                    "The scanner couldn't map these to an entry. Attach them by hand.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary,
                )
                MsTextField(
                    value = unlinkedQuery,
                    onValueChange = { unlinkedQuery = it },
                    hint = "Search subtitles",
                    modifier = Modifier.fillMaxWidth(),
                )
                unlinkedFiltered.forEach { sub ->
                    SubtitleRow(
                        sub = sub,
                        actionLabel = "Attach",
                        onAction = { attachSub = sub },
                        onDelete = { subToDelete = sub },
                    )
                }
            }
        }
        Spacer(Modifier.height(120.dp))
    }

    fixMode?.let { mode ->
        // FIX_FILE opens on the FILE's own type (moon's 2026-11-22):
        // the entry's type is what we're fixing, so trusting it puts
        // a movie file's sheet on the Anime tab. A series file in an
        // anime entry keeps Anime (an episode file there is anime).
        // (fixFile is a delegated state property — capture it in a
        // local first, or the smart cast fails to compile.)
        val sheetType = if (mode == FixMode.FIX_FILE) {
            val file = fixFile
            if (file != null) {
                val fileType = FilenameParser.parse(file.fileName, false, "").type
                if (fileType == "movie") "movie" else m.type
            } else {
                m.type
            }
        } else {
            m.type
        }
        MetadataFixSheet(
            mode = mode,
            currentTitle = fixFile?.fileName ?: m.title,
            isAnime = isAnime,
            onDismiss = { fixMode = null; fixFile = null },
            mediaType = sheetType,
            initialQuery = fixFile?.fileName ?: m.title,
            excludeMediaId = m.id,
            onApply = { picked ->
                when (mode) {
                    FixMode.FIX_TITLE -> applyFixTitle(picked)
                    FixMode.FIX_FILE -> fixFile?.let { applyFixFile(it, picked) }
                    FixMode.LINK -> Unit // not used on this screen
                    FixMode.MERGE -> applyMerge(picked)
                }
                fixMode = null
                fixFile = null
            },
            onCustomContent = {
                // This file isn't a real show — open Create with it
                // pre-filled; Create moves the row on save.
                fixFile?.let { f ->
                    onOpenCreate(
                        CreatePrefill(
                            files = listOf(
                                PrefillFile(
                                    channelId = f.channelId,
                                    messageId = f.messageId,
                                    fileName = f.fileName,
                                    fileSize = f.fileSize,
                                    season = f.season,
                                    episode = f.episode,
                                    existingStreamId = f.id,
                                ),
                            ),
                        ),
                    )
                }
                fixMode = null
                fixFile = null
            },
        )
    }

    // Manual metadata editor (custom entries only).
    if (showEditMetadata) {
        EditMetadataSheet(
            media = m,
            onDismiss = { showEditMetadata = false },
        )
    }

    // "Move to" sheet (moon's 2026-11-15; iOS action sheet since 2026-11-17):
    // every destination except the one the entry already sits in. Uses
    // IosActionSheet, not IosBottomSheet — the M3 sheet's baked-in tween
    // was too slow to open and close, and the action sheet is the real
    // iOS style (floating cards + its own Cancel button).
    if (showMoveSheet) {
        IosActionSheet(
            onDismiss = { showMoveSheet = false },
            title = "Move to",
            message = if (!m.isCustom) {
                "Custom content drops the provider match — the title stays local."
            } else {
                null
            },
            buttons = buildList {
                if (m.type != "movie") {
                    add(
                        IosSheetButton(
                            label = "Movies",
                            onClick = { showMoveSheet = false; moveToType("movie") },
                        ),
                    )
                }
                if (m.type != "series") {
                    add(
                        IosSheetButton(
                            label = "Series",
                            onClick = { showMoveSheet = false; moveToType("series") },
                        ),
                    )
                }
                if (m.type != "anime") {
                    add(
                        IosSheetButton(
                            label = "Anime",
                            onClick = { showMoveSheet = false; moveToType("anime") },
                        ),
                    )
                }
                if (!m.isCustom) {
                    add(
                        IosSheetButton(
                            label = "Custom content",
                            onClick = { showMoveSheet = false; makeLocal() },
                        ),
                    )
                }
            },
        )
    }

    // File delete (moon's 2026-11-15): no more instant delete — choose
    // between removing it for good or sending it back to unmatched.
    fileToDelete?.let { f ->
        IosDialog(
            onDismiss = { fileToDelete = null },
            title = "Delete file",
            buttons = listOf(
                IosSheetButton(
                    label = "Move to unmatched",
                    onClick = { moveFileToUnmatched(f); fileToDelete = null },
                ),
                IosSheetButton(
                    label = "Delete permanently",
                    isDestructive = true,
                    onClick = { deleteFile(f); fileToDelete = null },
                ),
                IosSheetButton(
                    label = "Cancel",
                    onClick = { fileToDelete = null },
                ),
            ),
            content = {
                Text(
                    text = FilenameParser.cleanDisplayName(f.fileName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            },
        )
    }

    // Manual episode assignment (moon's pick 2026-11-02): link a file in
    // "Other files"/"Files" to a specific season + episode.
    setEpisodeFile?.let { f ->
        var seasonText by remember(f.id) {
            mutableStateOf(f.season?.toString() ?: "1")
        }
        var episodeText by remember(f.id) {
            mutableStateOf(f.episode?.toString() ?: "")
        }
        IosDialog(
            onDismiss = { setEpisodeFile = null },
            title = "Set episode",
            buttons = listOf(
                IosSheetButton(
                    label = "Save",
                    onClick = {
                        val season = seasonText.toIntOrNull()
                        val episode = episodeText.toIntOrNull()
                        if (episode == null) {
                            MsToast.show("Enter an episode number")
                            return@IosSheetButton
                        }
                        scope.launch(Dispatchers.IO) {
                            try {
                                db.streamDao().updateSeasonEpisode(
                                    f.id, season, episode
                                )
                                // Recalculate the stored counts (moon's
                                // 2026-11-19: without this the header kept
                                // the old episode count while the season
                                // list counted live — 5 up top, 6 below).
                                db.mediaDao().refreshAggregates(m.id, System.currentTimeMillis())
                                val oldEp = if (f.season != null && f.episode != null) "S${f.season}E${f.episode}" else "unset"
                                AppLog.i("DETAIL", "Set episode: '${f.fileName}' $oldEp -> S${season ?: 1}E$episode")
                                withContext(Dispatchers.Main) {
                                    MsToast.show("Linked to S${season ?: 1} E$episode")
                                    setEpisodeFile = null
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    MsToast.show("Failed: ${e.message}")
                                }
                            }
                        }
                    },
                ),
                IosSheetButton(
                    label = "Cancel",
                    onClick = { setEpisodeFile = null },
                ),
            ),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    com.moon.moonstream.index.parse.FilenameParser.cleanDisplayName(f.fileName),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF98989F),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MsTextField(
                        value = seasonText,
                        onValueChange = { seasonText = it.filter { c -> c.isDigit() } },
                        hint = "Season",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                    )
                    MsTextField(
                        value = episodeText,
                        onValueChange = { episodeText = it.filter { c -> c.isDigit() } },
                        hint = "Episode",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                    )
                }
                Text(
                    "The file moves into that episode's list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF98989F),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showAddStream) {
        AddStreamSheet(
            onDismiss = { showAddStream = false },
            onFetchFileName = { link ->
                val parsed = parseTgLink(link) ?: return@AddStreamSheet null
                val (chId, msgId) = parsed
                // TDLib history excludes fromMessageId — request msgId+1 to include it.
                (BackendProvider.backend.fetchMessages(chId, msgId + 1, 1) +
                    BackendProvider.backend.fetchMessages(chId, msgId, 1))
                    .firstOrNull { it.id == msgId }?.fileName
            },
            isSeries = isSeries,
            onSave = { link, quality, name, season, episode ->
                scope.launch(Dispatchers.IO) {
                    val parsed = parseTgLink(link)
                    if (parsed == null) {
                        withContext(Dispatchers.Main) {
                            MsToast.show("That link didn't look like a t.me/c/…/… message link")
                        }
                        return@launch
                    }
                    val (chId, msgId) = parsed
                    db.streamDao().insert(
                        StreamFileEntity(
                            mediaId = m.id,
                            channelId = chId,
                            messageId = msgId,
                            fileName = name.ifBlank { "Custom stream $msgId" },
                            fileSize = 0L,
                            season = season,
                            episode = episode,
                            quality = quality.ifBlank { "1080p" },
                        ),
                    )
                    db.mediaDao().refreshAggregates(m.id, System.currentTimeMillis())
                    AppLog.i("DETAIL", "Add Stream: '${m.title}' <- '${name.ifBlank { "Custom stream $msgId" }}'")
                    withContext(Dispatchers.Main) {
                        MsToast.show("Custom stream added")
                        showAddStream = false
                    }
                }
            },
        )
    }

    if (showAddSubtitle) {
        AddSubtitleSheet(
            unlinked = unlinkedSubs,
            isSeries = isSeries,
            onAttachExisting = { attachSub = it; showAddSubtitle = false },
            onDismiss = { showAddSubtitle = false },
            onFetchFileName = { link ->
                val parsed = parseTgLink(link) ?: return@AddSubtitleSheet null
                val (chId, msgId) = parsed
                // Pull the real filename from Telegram via the backend.
                BackendProvider.backend.fetchMessages(chId, msgId, 1)
                    .firstOrNull { it.id == msgId }?.fileName
            },
            onSaveLink = { link, language, fileName, season, episode ->
                scope.launch(Dispatchers.IO) {
                    val parsed = parseTgLink(link)
                    if (parsed == null || channelId == null) {
                        withContext(Dispatchers.Main) {
                            MsToast.show("That link didn't look like a t.me/c/…/… message link")
                        }
                        return@launch
                    }
                    val (chId, msgId) = parsed
                    val p = com.moon.moonstream.index.parse.FilenameParser.parse(
                        fileName, m.type == "anime", "",
                        com.moon.moonstream.index.scan.ScanPrefs.isAnimeAbsolute(context),
                    )
                    val useSeason = season ?: p.season
                    val useEpisode = episode ?: p.episode
                    val mediaId = ScanManager.resolveSubtitleMedia(
                        db, chId, normalizeTitle(p.title), useSeason, useEpisode,
                    ) ?: m.id
                    db.subtitleDao().insert(
                        SubtitleFileEntity(
                            channelId = chId,
                            messageId = msgId,
                            fileName = fileName,
                            fileSize = 0L,
                            mediaId = mediaId,
                            season = useSeason,
                            episode = useEpisode,
                            language = language,
                        ),
                    )
                    AppLog.i("DETAIL", "Add Subtitle: '${m.title}' <- '$fileName' ($language)")
                    withContext(Dispatchers.Main) {
                        MsToast.show("Subtitle added")
                        showAddSubtitle = false
                    }
                }
            },
        )
    }

    attachSub?.let { sub ->
        AttachSubtitleDialog(
            sub = sub,
            isSeries = isSeries,
            onDismiss = { attachSub = null },
            onAttach = { season, episode ->
                scope.launch {
                    db.subtitleDao().attach(sub.id, m.id, season, episode)
                    AppLog.i("DETAIL", "Attach Subtitle: '${sub.fileName}' -> '${m.title}'")
                    MsToast.show("Subtitle attached")
                    attachSub = null
                }
            },
        )
    }
}

/** Mime type for the ACTION_VIEW intent, guessed from the file extension. */
private fun mimeForFile(fileName: String): String {
    return when (fileName.substringAfterLast('.', "").lowercase()) {
        "mp4", "m4v", "mov" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "avi" -> "video/x-msvideo"
        "webm" -> "video/webm"
        "3gp", "3g2" -> "video/3gpp"
        "ts", "m2ts" -> "video/mp2t"
        "flv" -> "video/x-flv"
        "wmv" -> "video/x-ms-wmv"
        else -> "video/*"
    }
}


@Composable
private fun ActionDivider() {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .padding(vertical = 12.dp)
            .width(1.dp)
            .background(Color.White.copy(alpha = 0.08f)),
    )
}

@Composable
private fun DetailActionItem(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = MsColors.Accent, modifier = Modifier.size(22.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MsColors.TextSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}
