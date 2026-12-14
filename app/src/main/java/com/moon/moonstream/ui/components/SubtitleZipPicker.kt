package com.moon.moonstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moon.moonstream.ui.theme.MsColors
import java.util.Locale

data class ZipSubtitleEntry(
    val path: String,
    val sizeBytes: Long,
) {
    val fileName: String get() = path.substringAfterLast('/')
    val folder: String get() = path.substringBeforeLast('/', "")
}

/**
 * MoonStream's own subtitle ZIP viewer (moon's ask 2026-12-14): season
 * packs from subtitle sites list their episode files here instead of
 * forcing a manual unzip. Matches the app's dark cards + theme accent.
 */
@Composable
fun SubtitleZipPicker(
    zipName: String,
    entries: List<ZipSubtitleEntry>,
    extractingPath: String?,
    onDismiss: () -> Unit,
    onPick: (ZipSubtitleEntry) -> Unit,
) {
    var query by remember(zipName) { mutableStateOf("") }
    val shown = remember(entries, query) {
        val sorted = entries.sortedWith(compareBy({ episodeSortKey(it.fileName) }, { it.path.lowercase() }))
        if (query.isBlank()) sorted
        else sorted.filter { it.path.contains(query, ignoreCase = true) }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { onDismiss() }
            .padding(horizontal = 18.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(MsColors.Surface)
                .border(1.dp, MsColors.CardBorder, RoundedCornerShape(24.dp))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) { /* consume taps inside the picker */ }
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MsColors.Accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Archive,
                        contentDescription = null,
                        tint = MsColors.Accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Pick subtitle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.TextPrimary,
                    )
                    Text(
                        zipName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MsColors.SurfaceAlt)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close subtitle picker",
                        tint = MsColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${entries.size} subtitle file${if (entries.size == 1) "" else "s"} in this ZIP",
                style = MaterialTheme.typography.bodySmall,
                color = MsColors.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            MsTextField(
                value = query,
                onValueChange = { query = it },
                hint = "Search episode or file name",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            if (shown.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "No subtitle files match your search.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MsColors.TextSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(shown, key = { it.path }) { entry ->
                        val extracting = extractingPath == entry.path
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (extracting) MsColors.Accent.copy(alpha = 0.16f)
                                    else MsColors.SurfaceAlt,
                                )
                                .border(
                                    1.dp,
                                    if (extracting) MsColors.Accent.copy(alpha = 0.55f)
                                    else Color.Transparent,
                                    RoundedCornerShape(16.dp),
                                )
                                .clickable(enabled = extractingPath == null) { onPick(entry) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(MsColors.Accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MsColors.Accent,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MsColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val detail = listOf(
                                    entry.folder.takeIf { it.isNotBlank() },
                                    formatZipBytes(entry.sizeBytes),
                                ).filterNotNull().joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(
                                        detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MsColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (extracting) {
                                Spacer(Modifier.width(10.dp))
                                IosSpinner(size = 20.dp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Only the subtitle you tap is extracted. Its cache copy is deleted when you close the player.",
                style = MaterialTheme.typography.bodySmall,
                color = MsColors.TextSecondary,
            )
        }
    }
}

private fun episodeSortKey(name: String): String {
    val match = Regex("(?i)s(\\d{1,2})[ ._-]*e(\\d{1,3})").find(name)
        ?: Regex("(?i)(?:ep|episode)[ ._-]*(\\d{1,3})").find(name)
    if (match != null) {
        val numbers = match.groupValues.drop(1).map { it.toIntOrNull() ?: 0 }
        return numbers.joinToString("-") { "%04d".format(it) }
    }
    return "9999-${name.lowercase()}"
}

private fun formatZipBytes(bytes: Long): String {
    if (bytes <= 0) return ""
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}
