package com.moon.moonstream.ui.screens

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.moon.moonstream.R
import com.moon.moonstream.ui.components.MsToast
import com.moon.moonstream.ui.components.IosActionSheet
import com.moon.moonstream.ui.components.IosBottomSheet
import com.moon.moonstream.ui.components.IosDialog
import com.moon.moonstream.ui.components.IosSheetButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moon.moonstream.index.db.MediaItemEntity
import com.moon.moonstream.index.db.StreamFileEntity
import com.moon.moonstream.index.db.WatchProgressEntity
import com.moon.moonstream.index.db.SubtitleFileEntity
import com.moon.moonstream.index.parse.SplitFiles
import com.moon.moonstream.index.parse.normalizeTitle
import com.moon.moonstream.ui.components.BareIconButton
import com.moon.moonstream.ui.components.LimePillButton
import com.moon.moonstream.ui.components.LimeTextButton
import com.moon.moonstream.ui.components.MsCard
import com.moon.moonstream.ui.components.MsOutlinePill
import com.moon.moonstream.ui.components.MsSheetContent
import com.moon.moonstream.ui.components.MsTextField
import com.moon.moonstream.ui.components.QualityChip
import com.moon.moonstream.ui.model.formatBytes
import com.moon.moonstream.ui.model.timeAgo
import com.moon.moonstream.ui.theme.MsColors

/** t.me/c/<chat>/<msg> → (channelId, messageId). Username links can't be
 *  resolved without a contract method, so they return null. */
fun parseTgLink(link: String): Pair<Long, Long>? {
    val m = Regex("""t\.me/c/(\d+)/(\d+)""").find(link.trim()) ?: return null
    val channelId = ("-100" + m.groupValues[1]).toLongOrNull() ?: return null
    val messageId = m.groupValues[2].toLongOrNull() ?: return null
    return channelId to messageId
}

/** Precomputed Detail season data (optimization 6, 2026-12-16): grouping,
 *  missing episodes, watched/progress and totals are worked out once in
 *  the background for the opened title only — never for the whole Library.
 *  The screen then only draws ready lists. */
private data class EpisodeData(
    val episode: Int?,
    val files: List<StreamFileEntity>,
    val subtitles: List<SubtitleFileEntity>,
    val watchRows: List<WatchProgressEntity>,
    val totalBytes: Long,
    val watched: Boolean,
    val progressFraction: Float?,
    val isMissing: Boolean = false,
)

private data class SeasonData(
    val season: Int,
    val episodes: List<EpisodeData>,
    val episodeCount: Int,
    val totalBytes: Long,
    val missingLabel: String?,
)

private data class SeriesData(
    val seasons: List<Int>,
    val bySeason: Map<Int, SeasonData>,
)

private fun computeSeriesData(
    files: List<StreamFileEntity>,
    subtitles: List<SubtitleFileEntity>,
    watchList: List<WatchProgressEntity>,
): SeriesData {
    val watchByFile = watchList.groupBy { it.streamFileId }
    val subsBySeasonEpisode = subtitles.groupBy { it.season to it.episode }
    val bySeasonFiles = files.groupBy { it.season ?: 0 }
    val seasons = bySeasonFiles.keys.sorted()
    val bySeason = seasons.associateWith { season ->
        val seasonFiles = bySeasonFiles[season].orEmpty()
        val byEpisode = seasonFiles.groupBy { it.episode }
        val episodes = byEpisode.keys.sortedBy { it ?: Int.MAX_VALUE }
        val numbered = episodes.filterNotNull()
        val missingEpisodes: List<Int> = if (season == 0 || numbered.isEmpty()) {
            emptyList()
        } else {
            val first = numbered.min()
            val last = numbered.max()
            val start = if (first <= 50) 1 else first
            (start..last).filter { it !in byEpisode }
        }
        val shownEpisodes: List<Int?> = if (missingEpisodes.isEmpty()) {
            episodes
        } else {
            val first = numbered.min()
            val last = numbered.max()
            val start = if (first <= 50) 1 else first
            (start..last).toList() + episodes.filter { it == null }
        }
        SeasonData(
            season = season,
            episodes = shownEpisodes.map { ep ->
                val epFiles = byEpisode[ep].orEmpty()
                if (ep != null && epFiles.isEmpty()) {
                    EpisodeData(
                        episode = ep,
                        files = emptyList(),
                        subtitles = emptyList(),
                        watchRows = emptyList(),
                        totalBytes = 0L,
                        watched = false,
                        progressFraction = null,
                        isMissing = true,
                    )
                } else {
                    val watchRows = epFiles.flatMap { watchByFile[it.id].orEmpty() }
                    val latestWatch = watchRows.maxByOrNull { it.playedAt }
                    val progress = latestWatch?.takeIf {
                        it.positionMs > 10_000L && it.durationMs > 0L &&
                            it.positionMs < it.durationMs * 0.9f
                    }?.let {
                        (it.positionMs.toFloat() / it.durationMs.toFloat()).coerceIn(0f, 1f)
                    }
                    EpisodeData(
                        episode = ep,
                        files = epFiles,
                        subtitles = subsBySeasonEpisode[season to ep].orEmpty(),
                        watchRows = watchRows,
                        totalBytes = epFiles.sumOf { it.fileSize },
                        watched = progress == null && watchRows.any {
                            it.finishedAt != null ||
                                (it.durationMs > 0L && it.positionMs >= it.durationMs * 0.9f)
                        },
                        progressFraction = progress,
                    )
                }
            },
            episodeCount = episodes.count { it != null },
            totalBytes = seasonFiles.sumOf { it.fileSize },
            missingLabel = missingEpisodes.takeIf { it.isNotEmpty() }
                ?.let { "Missing ${formatEpisodeRanges(it)}" },
        )
    }
    return SeriesData(seasons = seasons, bySeason = bySeason)
}

/** Season selector pills + episode cards for series/anime (real data). */
@Composable
fun SeriesSeasons(
    media: MediaItemEntity,
    files: List<StreamFileEntity>,
    subtitles: List<SubtitleFileEntity>,
    seasonIdx: Int,
    onSeason: (Int) -> Unit,
    onPlay: (StreamFileEntity) -> Unit,
    onCopy: (StreamFileEntity) -> Unit,
    onDelete: (StreamFileEntity) -> Unit,
    onFixFile: (StreamFileEntity) -> Unit,
    /** Open in an external video app (mpvRx, VLC…) via the addon server. */
    onOpenExternal: (StreamFileEntity) -> Unit,
    onUnlinkSub: (SubtitleFileEntity) -> Unit,
    /** streamFileId -> last playedAt, for "watched X ago" (moon's design 2026-11-02). */
    watchedAt: Map<Long, Long> = emptyMap(),
    watchList: List<WatchProgressEntity> = emptyList(),
    /** Manual season/episode assignment (moon's pick 2026-11-02). */
    onSetEpisode: ((StreamFileEntity) -> Unit)? = null,
    /** Hold a season pill: mark that season watched (moon's 2026-12-16). */
    onMarkSeasonWatched: ((Int) -> Unit)? = null,
    /** Mark episodes before the currently-watching one (moon's 2026-12-16). */
    onMarkBeforeEpisode: ((Int, Int) -> Unit)? = null,
    onMarkEpisodeWatched: ((Int, Int?) -> Unit)? = null,
    onMarkEpisodeUnwatched: ((Int, Int?) -> Unit)? = null,
) {
    // Background precompute for this opened title only. Previous data
    // stays on screen while a refresh computes, so no flicker.
    var data by remember(media.id) { mutableStateOf<SeriesData?>(null) }
    LaunchedEffect(files, subtitles, watchList) {
        data = withContext(Dispatchers.Default) {
            computeSeriesData(files, subtitles, watchList)
        }
    }
    val ready = data ?: return
    val seasons = ready.seasons
    if (seasons.isEmpty()) {
        Text(
            "No files indexed for this entry yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MsColors.TextSecondary,
        )
        return
    }
    val season = seasons[seasonIdx.coerceIn(seasons.indices)]
    val seasonData = ready.bySeason.getValue(season)
    var seasonSheetFor by remember { mutableStateOf<Int?>(null) }

    if (seasons.isNotEmpty()) {
        // Season segmented bar (ChatGPT mockup pick, moon 2026-12-16):
        // one dark pill container, selected season filled accent.
        // Hold still opens the season sheet.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(MsColors.Surface)
                .padding(4.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            seasons.forEachIndexed { i, s ->
                val selected = i == seasonIdx.coerceIn(seasons.indices)
                val label = if (s == 0) "Other" else "Season $s"
                SeasonPill(
                    label = label,
                    selected = selected,
                    onClick = { onSeason(i) },
                    onLongClick = { seasonSheetFor = s },
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (season == 0) "Other files" else "Season $season",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MsColors.TextPrimary,
        )
        Text(
            "${seasonData.episodeCount} Episodes · ${formatBytes(seasonData.totalBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = MsColors.TextSecondary,
        )
    }

    seasonData.missingLabel?.let { label ->
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MsColors.TextSecondary,
        )
    }

    seasonSheetFor?.let { heldSeason ->
        IosActionSheet(
            onDismiss = { seasonSheetFor = null },
            title = if (heldSeason == 0) "Other files" else "Season $heldSeason",
            buttons = buildList {
                // Currently-watching episode in this season: latest
                // played file with real progress. Offer marking every
                // episode before it (moon's 2026-12-16: watching E4
                // -> mark E1-E3).
                val seasonFileIds = files
                    .filter { (it.season ?: 0) == heldSeason }
                    .associateBy { it.id }
                val currentEp = watchList
                    .filter { row ->
                        seasonFileIds.containsKey(row.streamFileId) &&
                            row.positionMs > 10_000L &&
                            (row.durationMs <= 0L || row.positionMs < row.durationMs * 0.9f)
                    }
                    .maxByOrNull { it.playedAt }
                    ?.let { seasonFileIds[it.streamFileId]?.episode }
                if (heldSeason != 0 && currentEp != null && currentEp > 1) {
                    add(
                        IosSheetButton(
                            label = "Mark episodes before E$currentEp as watched",
                            onClick = {
                                onMarkBeforeEpisode?.invoke(heldSeason, currentEp)
                                seasonSheetFor = null
                            },
                        ),
                    )
                }
                add(
                IosSheetButton(
                    label = if (heldSeason == 0) {
                        "Mark as watched"
                    } else {
                        "Mark Season $heldSeason as watched"
                    },
                    onClick = {
                        onMarkSeasonWatched?.invoke(heldSeason)
                        seasonSheetFor = null
                    },
                ),
                )
            },
        )
    }

    seasonData.episodes.forEach { epData ->
        if (epData.isMissing) {
            MissingEpisodeCard(episode = epData.episode ?: 0)
            return@forEach
        }
        EpisodeCard(
            season = season,
            episode = epData.episode,
            files = epData.files,
            subtitles = epData.subtitles,
            onPlay = onPlay,
            onCopy = onCopy,
            onDelete = onDelete,
            onFixFile = onFixFile,
            onOpenExternal = onOpenExternal,
            onUnlinkSub = onUnlinkSub,
            watchedAt = watchedAt,
            watchRows = epData.watchRows,
            precomputedWatched = epData.watched,
            precomputedProgress = epData.progressFraction,
            precomputedTotalBytes = epData.totalBytes,
            onSetEpisode = onSetEpisode,
            onMarkWatched = { onMarkEpisodeWatched?.invoke(season, epData.episode) },
            onMarkBefore = {
                epData.episode?.let { ep -> onMarkBeforeEpisode?.invoke(season, ep) }
            },
            onMarkUnwatched = { onMarkEpisodeUnwatched?.invoke(season, epData.episode) },
        )
    }
}


/** Compact missing list: 5, 6, 8–16, 18. */
private fun formatEpisodeRanges(episodes: List<Int>): String {
    if (episodes.isEmpty()) return ""
    val parts = mutableListOf<String>()
    var start = episodes.first()
    var prev = episodes.first()
    for (ep in episodes.drop(1)) {
        if (ep == prev + 1) {
            prev = ep
        } else {
            parts += if (start == prev) "$start" else "$start–$prev"
            start = ep
            prev = ep
        }
    }
    parts += if (start == prev) "$start" else "$start–$prev"
    return parts.joinToString(", ")
}

/** Dashed grey placeholder for an episode missing from the season. */
@Composable
private fun MissingEpisodeCard(episode: Int) {
    val borderColor = MsColors.CardBorder
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.62f)
            .drawBehind {
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(10f, 8f),
                            0f,
                        ),
                    ),
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            "Episode $episode",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MsColors.TextSecondary,
        )
        Text(
            "Missing",
            style = MaterialTheme.typography.bodySmall,
            color = MsColors.TextSecondary,
        )
    }
}

/** Episode card: number badge, expandable file rows + its subtitles. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun EpisodeCard(
    season: Int,
    episode: Int?,
    files: List<StreamFileEntity>,
    subtitles: List<SubtitleFileEntity>,
    onPlay: (StreamFileEntity) -> Unit,
    onCopy: (StreamFileEntity) -> Unit,
    onDelete: (StreamFileEntity) -> Unit,
    onFixFile: (StreamFileEntity) -> Unit,
    /** Open in an external video app (mpvRx, VLC…) via the addon server. */
    onOpenExternal: (StreamFileEntity) -> Unit,
    onUnlinkSub: (SubtitleFileEntity) -> Unit,
    watchedAt: Map<Long, Long> = emptyMap(),
    watchRows: List<WatchProgressEntity> = emptyList(),
    precomputedWatched: Boolean = false,
    precomputedProgress: Float? = null,
    precomputedTotalBytes: Long = 0L,
    onSetEpisode: ((StreamFileEntity) -> Unit)? = null,
    onMarkWatched: (() -> Unit)? = null,
    onMarkBefore: (() -> Unit)? = null,
    onMarkUnwatched: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    // Watched/progress precomputed in computeSeriesData (optimization 6).
    val watched = precomputedWatched
    val progressFraction = precomputedProgress

    MsCard(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (watched) 0.45f else 1f),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // No ripple on tap (moon's request 2026-11-01) — still
                    // expands. Hold opens the episode sheet (2026-12-16).
                    .combinedClickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { expanded = !expanded },
                        onLongClick = { sheetOpen = true },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Thumbnail removed (moon's request) — just the episode name.
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (episode != null) "Episode $episode" else "Files",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MsColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (subtitles.isNotEmpty()) {
                            Icon(
                                Icons.Filled.Subtitles,
                                contentDescription = "Has subtitles",
                                tint = MsColors.Accent,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(18.dp),
                            )
                        }
                    }
                    // Quality tags live on the stream file rows only,
                    // not the episode header (moon's request).
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatBytes(precomputedTotalBytes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MsColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        if (progressFraction != null) {
                            Text(
                                "${(progressFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MsColors.Accent,
                            )
                        }
                    }
                    if (progressFraction != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MsColors.TrackOff),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MsColors.Accent),
                            )
                        }
                    }
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MsColors.TextSecondary,
                )
            }

            if (sheetOpen) {
                IosActionSheet(
                    onDismiss = { sheetOpen = false },
                    title = if (episode != null) {
                        if (season == 0) "Episode $episode" else "Season $season · Episode $episode"
                    } else {
                        "Files"
                    },
                    buttons = buildList {
                        add(
                            IosSheetButton(
                                label = "Play episode",
                                onClick = {
                                    sheetOpen = false
                                    files.firstOrNull()?.let { onPlay(it) }
                                },
                            ),
                        )
                        if (!watched) {
                            add(
                                IosSheetButton(
                                    label = "Mark episode as watched",
                                    onClick = {
                                        sheetOpen = false
                                        onMarkWatched?.invoke()
                                    },
                                ),
                            )
                        } else {
                            add(
                                IosSheetButton(
                                    label = "Mark as unwatched",
                                    onClick = {
                                        sheetOpen = false
                                        onMarkUnwatched?.invoke()
                                    },
                                ),
                            )
                        }
                        if (episode != null && episode > 1 && season != 0) {
                            add(
                                IosSheetButton(
                                    label = "Mark episodes before this as watched",
                                    onClick = {
                                        sheetOpen = false
                                        onMarkBefore?.invoke()
                                    },
                                ),
                            )
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    files.forEach { f ->
                        FileRow(
                            stream = f,
                            onPlay = { onPlay(f) },
                            onCopy = { onCopy(f) },
                            onDelete = { onDelete(f) },
                            onFixFile = { onFixFile(f) },
                            onOpenExternal = { onOpenExternal(f) },
                            watchedAt = watchedAt[f.id],
                            onSetEpisode = onSetEpisode?.let { fn -> { fn(f) } },
                        )
                    }
                    if (subtitles.isNotEmpty()) {
                        SubtitleSection(
                            title = "Subtitles",
                            subs = subtitles,
                            onUnlink = onUnlinkSub,
                        )
                    }
                }
            }
        }
    }
}

/** Split-file card (movies): one row per split file — filename +
 *  Split tag + part count — expanding to its parts, like an episode
 *  card. (moon's request 2026-11-19: six .001/.002 rows were six
 *  streams.) */
@Composable
fun SplitFileCard(
    parts: List<StreamFileEntity>,
    onPlay: (StreamFileEntity) -> Unit,
    onCopy: (StreamFileEntity) -> Unit,
    onDelete: (StreamFileEntity) -> Unit,
    onFixFile: (StreamFileEntity) -> Unit,
    /** Open in an external video app (mpvRx, VLC…) via the addon server. */
    onOpenExternal: (StreamFileEntity) -> Unit,
    watchedAt: Map<Long, Long> = emptyMap(),
    onSetEpisode: ((StreamFileEntity) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val first = parts.first()
    val name = com.moon.moonstream.index.parse.FilenameParser.cleanDisplayName(
        SplitFiles.baseName(first.fileName),
    )

    MsCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // No ripple on tap (moon's request 2026-11-01) — still expands.
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    // Tag on its own line so it never squeezes the
                    // filename (moon's bug 2026-11-01).
                    QualityChip("Split")
                    Text(
                        name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${parts.size} parts · ${formatBytes(parts.sumOf { it.fileSize })}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.TextSecondary,
                    )
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MsColors.TextSecondary,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    parts.forEach { f ->
                        FileRow(
                            stream = f,
                            onPlay = { onPlay(f) },
                            onCopy = { onCopy(f) },
                            onDelete = { onDelete(f) },
                            onFixFile = { onFixFile(f) },
                            onOpenExternal = { onOpenExternal(f) },
                            watchedAt = watchedAt[f.id],
                            onSetEpisode = onSetEpisode?.let { fn -> { fn(f) } },
                            partNumber = SplitFiles.partNumber(f.fileName),
                        )
                    }
                }
            }
        }
    }
}

/** One file row inside an expanded episode / movie list. */
@Composable
fun FileRow(
    stream: StreamFileEntity,
    onPlay: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onFixFile: () -> Unit,
    /** Open in an external video app (mpvRx, VLC…) via the addon server. */
    onOpenExternal: () -> Unit,
    /** Last playedAt for this file, or null if never watched. */
    watchedAt: Long? = null,
    /** Manual season/episode assignment (moon's pick 2026-11-02). Null = hide. */
    onSetEpisode: (() -> Unit)? = null,
    /** Split part number — shows "Part N" before the size. Null = hide. */
    partNumber: Int? = null,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MsColors.Bg)
            .padding(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                com.moon.moonstream.index.parse.FilenameParser.cleanDisplayName(stream.fileName),
                style = MaterialTheme.typography.bodySmall,
                color = MsColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // "watched 4m ago" — moon's design 2026-11-02: plain text only,
            // shown on the file itself, no Library row.
            if (watchedAt != null) {
                Text(
                    "watched ${timeAgo(watchedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MsColors.TextSecondary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QualityChip(stream.quality)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (partNumber != null) "Part $partNumber · ${formatBytes(stream.fileSize)}"
                    else formatBytes(stream.fileSize),
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                BareIconButton(
                    // Lucide icons (moon's 2026-11-10 picks): circle-play.
                    icon = ImageVector.vectorResource(R.drawable.ic_lucide_circle_play),
                    contentDescription = "Play",
                    onClick = onPlay,
                )
                BareIconButton(
                    // Open in an external video app (moon's 2026-11-12):
                    // Material "open in new" — the standard external-app
                    // symbol. Moon can draw a custom one later if he wants.
                    icon = Icons.Outlined.OpenInNew,
                    contentDescription = "Open in video app",
                    onClick = onOpenExternal,
                )
                BareIconButton(
                    // Lucide icons (moon's 2026-11-10 picks): copy.
                    icon = ImageVector.vectorResource(R.drawable.ic_lucide_copy),
                    contentDescription = "Copy Link",
                    onClick = onCopy,
                )
                BareIconButton(
                    // Lucide icons (moon's 2026-11-10 picks): trash.
                    icon = ImageVector.vectorResource(R.drawable.ic_lucide_trash),
                    contentDescription = "Delete",
                    onClick = onDelete,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LimeTextButton(
                    text = "wrong title?",
                    onClick = onFixFile,
                    fontSize = 12,
                    icon = Icons.Outlined.Edit,
                )
                // Manual episode assignment (moon's pick 2026-11-02).
                if (onSetEpisode != null) {
                    LimeTextButton(
                        text = "set SxxExx",
                        onClick = onSetEpisode,
                        fontSize = 12,
                        icon = Icons.Outlined.FormatListNumbered,
                    )
                }
            }
        }
    }
}

/** Flat file row for movies. */
@Composable
fun StreamRow(
    stream: StreamFileEntity,
    onPlay: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onFixFile: () -> Unit,
    /** Open in an external video app (mpvRx, VLC…) via the addon server. */
    onOpenExternal: () -> Unit,
    /** Last playedAt for this file, or null if never watched. */
    watchedAt: Long? = null,
    /** Manual season/episode assignment (moon's pick 2026-11-02). Null = hide. */
    onSetEpisode: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    MsCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            // Quality chip on its own line so it never squeezes the filename
            // (moon's bug 2026-11-01: tags were hiding the file name).
            QualityChip(stream.quality)
            Spacer(Modifier.height(8.dp))
            Text(
                com.moon.moonstream.index.parse.FilenameParser.cleanDisplayName(stream.fileName),
                style = MaterialTheme.typography.bodyMedium,
                color = MsColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // "watched 4m ago" — moon's design 2026-11-02.
            if (watchedAt != null) {
                Text(
                    "watched ${timeAgo(watchedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MsColors.TextSecondary,
                )
            }
            Text(
                formatBytes(stream.fileSize),
                style = MaterialTheme.typography.bodySmall,
                color = MsColors.TextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                BareIconButton(
                    // Lucide icons (moon's 2026-11-10 picks): circle-play.
                    icon = ImageVector.vectorResource(R.drawable.ic_lucide_circle_play),
                    contentDescription = "Play",
                    onClick = onPlay,
                )
                BareIconButton(
                    // Open in an external video app (moon's 2026-11-12):
                    // Material "open in new" — the standard external-app
                    // symbol. Moon can draw a custom one later if he wants.
                    icon = Icons.Outlined.OpenInNew,
                    contentDescription = "Open in video app",
                    onClick = onOpenExternal,
                )
                BareIconButton(
                    // Lucide icons (moon's 2026-11-10 picks): copy.
                    icon = ImageVector.vectorResource(R.drawable.ic_lucide_copy),
                    contentDescription = "Copy Link",
                    onClick = onCopy,
                )
                BareIconButton(
                    // Lucide icons (moon's 2026-11-10 picks): trash.
                    icon = ImageVector.vectorResource(R.drawable.ic_lucide_trash),
                    contentDescription = "Delete",
                    onClick = onDelete,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LimeTextButton(
                    text = "wrong title?",
                    onClick = onFixFile,
                    fontSize = 13,
                    icon = Icons.Outlined.Edit,
                )
                // Manual episode assignment (moon's pick 2026-11-02).
                if (onSetEpisode != null) {
                    LimeTextButton(
                        text = "set SxxExx",
                        onClick = onSetEpisode,
                        fontSize = 13,
                        icon = Icons.Outlined.FormatListNumbered,
                    )
                }
            }
        }
    }
}

/** Linked subtitles with language labels. */
@Composable
fun SubtitleSection(
    title: String,
    subs: List<SubtitleFileEntity>,
    onUnlink: (SubtitleFileEntity) -> Unit,
) {
    if (subs.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "$title (${subs.size})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MsColors.TextSecondary,
        )
        subs.forEach { sub ->
            SubtitleRow(sub = sub, actionLabel = null, onAction = {}, onDelete = { onUnlink(sub) })
        }
    }
}

/** One subtitle row: language chip + filename + optional action + optional delete. */
@Composable
fun SubtitleRow(
    sub: SubtitleFileEntity,
    actionLabel: String?,
    onAction: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MsColors.SurfaceAlt)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MsColors.Accent.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                sub.language,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MsColors.Accent,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            com.moon.moonstream.index.parse.FilenameParser.cleanDisplayName(sub.fileName),
            style = MaterialTheme.typography.bodySmall,
            color = MsColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            // "Attach" on an unlinked subtitle: a paperclip says it faster
            // than the word does (moon's 2026-11-09 icon pass).
            LimeTextButton(
                text = actionLabel,
                fontSize = 13,
                onClick = onAction,
                icon = Icons.Filled.AttachFile,
            )
        }
        if (onDelete != null) {
            BareIconButton(
                icon = Icons.Outlined.Delete,
                contentDescription = "Remove subtitle",
                onClick = onDelete,
            )
        }
    }
}

/** Attach dialog: pick the season/episode an unlinked subtitle belongs to. */
@Composable
fun AttachSubtitleDialog(
    sub: SubtitleFileEntity,
    isSeries: Boolean,
    onDismiss: () -> Unit,
    onAttach: (Int?, Int?) -> Unit,
) {
    var season by remember { mutableStateOf(sub.season?.toString() ?: "") }
    var episode by remember { mutableStateOf(sub.episode?.toString() ?: "") }
    IosDialog(
        onDismiss = onDismiss,
        title = "Attach subtitle",
        buttons = listOf(
            IosSheetButton(
                label = "Attach",
                onClick = {
                    onAttach(
                        season.toIntOrNull(),
                        episode.toIntOrNull(),
                    )
                },
            ),
            IosSheetButton("Cancel", onClick = onDismiss),
        ),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    com.moon.moonstream.index.parse.FilenameParser.cleanDisplayName(sub.fileName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isSeries) {
                    MsTextField(
                        value = season,
                        onValueChange = { season = it.filter(Char::isDigit).take(2) },
                        hint = "Season",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MsTextField(
                        value = episode,
                        onValueChange = { episode = it.filter(Char::isDigit).take(4) },
                        hint = "Episode",
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text("Attaches to this movie.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStreamSheet(
    onDismiss: () -> Unit,
    onSave: (link: String, quality: String, name: String, season: Int?, episode: Int?) -> Unit,
    onFetchFileName: suspend (link: String) -> String?,
    isSeries: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf("1080p") }
    var name by remember { mutableStateOf("") }
    var seasonText by remember { mutableStateOf("") }
    var episodeText by remember { mutableStateOf("") }
    var fetching by remember { mutableStateOf(false) }
    var lastFetchedLink by remember { mutableStateOf<String?>(null) }

    // Auto-fetch the filename as soon as a valid t.me link is pasted.
    LaunchedEffect(link) {
        val trimmed = link.trim()
        if (trimmed != lastFetchedLink && parseTgLink(trimmed) != null) {
            lastFetchedLink = trimmed
            fetching = true
            try {
                val fetched = withContext(Dispatchers.IO) { onFetchFileName(trimmed) }
                if (!fetched.isNullOrBlank()) {
                    name = fetched
                    // Auto-detect quality + S/E from the filename.
                    val p = com.moon.moonstream.index.parse.FilenameParser.parse(fetched)
                    if (!p.qualityBadge.isNullOrBlank()) quality = p.qualityBadge
                    if (p.season != null) seasonText = p.season.toString()
                    if (p.episode != null) episodeText = p.episode.toString()
                }
            } catch (e: Exception) {
                // Leave the name field for manual entry.
            } finally {
                fetching = false
            }
        }
    }

    IosBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        MsSheetContent(title = "Add Custom Stream") {
            Text(
                "Paste a t.me/c/…/… message link from a channel. The file streams through the existing message id.",
                style = MaterialTheme.typography.bodySmall,
                color = MsColors.TextSecondary,
            )
            MsTextField(
                value = link, onValueChange = { link = it },
                hint = "Telegram message link (t.me/c/…/…)",
                modifier = Modifier.fillMaxWidth(),
            )
            if (fetching) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = MsColors.Accent,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Reading filename from Telegram…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.TextSecondary,
                    )
                }
            }
            MsTextField(
                value = name, onValueChange = { name = it },
                hint = "File name (optional)",
                modifier = Modifier.fillMaxWidth(),
            )
            if (isSeries) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MsTextField(
                        value = seasonText,
                        onValueChange = { seasonText = it.filter { c -> c.isDigit() }.take(4) },
                        hint = "Season",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    MsTextField(
                        value = episodeText,
                        onValueChange = { episodeText = it.filter { c -> c.isDigit() }.take(4) },
                        hint = "Episode",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            MsTextField(
                value = quality, onValueChange = { quality = it },
                hint = "Quality label (e.g. 1080p)",
                modifier = Modifier.fillMaxWidth(),
            )
            LimePillButton(
                text = "Add stream",
                onClick = {
                    onSave(
                        link, quality, name,
                        if (isSeries) seasonText.toIntOrNull() else null,
                        if (isSeries) episodeText.toIntOrNull() else null,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Case-insensitive substring, plus a normalized pass so "biggboss" finds "Bigg Boss". */
fun matchesName(name: String, query: String): Boolean {
    if (query.isBlank()) return true
    if (name.contains(query, ignoreCase = true)) return true
    val normQ = normalizeTitle(query)
    return normQ.isNotBlank() && normalizeTitle(name).contains(normQ)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSubtitleSheet(
    unlinked: List<SubtitleFileEntity>,
    isSeries: Boolean,
    onAttachExisting: (SubtitleFileEntity) -> Unit,
    onDismiss: () -> Unit,
    onFetchFileName: suspend (link: String) -> String?,
    onSaveLink: (link: String, language: String, fileName: String, season: Int?, episode: Int?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("Mal") }
    // moon only uploads English and Malayalam subtitles.
    val langOptions = listOf("Mal" to "Malayalam", "Eng" to "English")
    var fetchedName by remember { mutableStateOf<String?>(null) }
    var fetching by remember { mutableStateOf(false) }
    var seasonText by remember { mutableStateOf("") }
    var episodeText by remember { mutableStateOf("") }
    // Search (moon's 2026-11-14): the sheet only showed the first 8
    // unlinked subtitles — with dozens in a channel, the one he wants
    // might not be among them. A query searches the whole list.
    var subQuery by remember { mutableStateOf("") }
    val subFiltered = remember(unlinked, subQuery) {
        if (subQuery.isBlank()) unlinked
        else unlinked.filter { matchesName(it.fileName, subQuery) }
    }
    IosBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        MsSheetContent(title = "Add Subtitle", scrollable = false) {
            if (unlinked.isNotEmpty()) {
                Text(
                    if (subQuery.isBlank()) "Unlinked subtitles (${unlinked.size})"
                    else if (subFiltered.isEmpty()) "No subtitles match \"$subQuery\""
                    else "${subFiltered.size} match${if (subFiltered.size == 1) "" else "es"}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MsColors.TextSecondary,
                )
                MsTextField(
                    value = subQuery,
                    onValueChange = { subQuery = it },
                    hint = "Search subtitles",
                    modifier = Modifier.fillMaxWidth(),
                )
                // Only the list scrolls: search stays pinned above it and
                // the Telegram-link section stays visible below it
                // (moon's 2026-12-16).
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    subFiltered.forEach { sub ->
                        SubtitleRow(
                            sub = sub,
                            actionLabel = "Attach",
                            onAction = { onAttachExisting(sub) },
                            onDelete = null,
                        )
                    }
                }
            }
            Text(
                "Or add via Telegram link",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MsColors.TextSecondary,
            )
            MsTextField(
                value = link, onValueChange = { link = it; fetchedName = null },
                hint = "Subtitle message link (t.me/c/…/…)",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                langOptions.forEach { (code, label) ->
                    val sel = language == code
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) MsColors.Accent else MsColors.SurfaceAlt)
                            .clickable { language = code }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) MsColors.OnAccent else MsColors.TextSecondary,
                        )
                    }
                }
            }
            if (isSeries) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MsTextField(
                        value = seasonText,
                        onValueChange = { seasonText = it.filter(Char::isDigit).take(2) },
                        hint = "Season",
                        modifier = Modifier.weight(1f),
                    )
                    MsTextField(
                        value = episodeText,
                        onValueChange = { episodeText = it.filter(Char::isDigit).take(4) },
                        hint = "Episode",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            // Fetched filename preview (after Fetch).
            fetchedName?.let { name ->
                Text(
                    name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (fetchedName == null) {
                MsOutlinePill(
                    text = if (fetching) "Fetching…" else "Fetch filename",
                    onClick = {
                        if (fetching || link.isBlank()) return@MsOutlinePill
                        fetching = true
                        scope.launch(Dispatchers.IO) {
                            val name = onFetchFileName(link)
                            withContext(Dispatchers.Main) {
                                fetching = false
                                if (name != null) {
                                    fetchedName = name
                                    // Auto-parse season/episode from the filename;
                                    // user can still edit the boxes.
                                    val p = com.moon.moonstream.index.parse.FilenameParser.parse(name)
                                    if (p.season != null) seasonText = p.season.toString()
                                    if (p.episode != null) episodeText = p.episode.toString()
                                } else {
                                    MsToast.show("Couldn't read that link — you can still add it manually")
                                    // Fall through to manual add: use a placeholder
                                    // filename so the user isn't stuck.
                                    fetchedName = "subtitle_manual.srt"
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LimePillButton(
                    text = "Add subtitle",
                    onClick = {
                        onSaveLink(
                            link, language, fetchedName ?: "subtitle.srt",
                            seasonText.toIntOrNull(), episodeText.toIntOrNull(),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}


/** Season selector pill: tap selects, hold opens the season sheet
 *  (mark season watched — moon's 2026-12-16, Nuvio-style). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SeasonPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) MsColors.Accent else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            color = if (selected) Color.White else MsColors.TextSecondary,
            maxLines = 1,
        )
    }
}
