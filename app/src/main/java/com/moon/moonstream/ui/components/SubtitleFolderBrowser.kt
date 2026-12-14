package com.moon.moonstream.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Storage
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

data class SubtitleBrowserRoot(val uri: Uri, val name: String)
data class SubtitleBrowserEntry(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
}

/**
 * MoonStream folder browser for phone subtitles (moon's ask 2026-12-14).
 * Storage roots are granted once through Android, then internal/external
 * folders, ZIP packs and subtitle files are browsed in MoonStream's UI.
 */
@Composable
fun SubtitleFolderBrowser(
    roots: List<SubtitleBrowserRoot>,
    path: List<String>,
    entries: List<SubtitleBrowserEntry>,
    loading: Boolean,
    onAddStorage: () -> Unit,
    onOpenRoot: (SubtitleBrowserRoot) -> Unit,
    onRemoveRoot: (SubtitleBrowserRoot) -> Unit,
    onOpenFolder: (SubtitleBrowserEntry) -> Unit,
    onPickFile: (SubtitleBrowserEntry) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    val atRoots = path.isEmpty()
    var query by remember(path) { mutableStateOf("") }
    val shown = remember(entries, query) {
        if (query.isBlank()) entries
        else entries.filter { it.name.contains(query, ignoreCase = true) }
    }
    BackHandler { onBack() }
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
                ) { /* consume taps inside browser */ }
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrowserCircleButton(
                    icon = if (atRoots) Icons.Filled.Storage else Icons.Filled.ArrowBack,
                    description = if (atRoots) "Storage" else "Back to previous folder",
                    accent = atRoots,
                    onClick = { if (!atRoots) onBack() },
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (atRoots) "Subtitle files" else path.last(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (atRoots) "Internal and external storage"
                        else path.joinToString("  ›  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BrowserCircleButton(
                    icon = Icons.Filled.Close,
                    description = "Close file browser",
                    accent = false,
                    onClick = onDismiss,
                )
            }
            Spacer(Modifier.height(14.dp))
            if (atRoots) {
                if (roots.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.Storage,
                            contentDescription = null,
                            tint = MsColors.Accent,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Add your storage once",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MsColors.TextPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Choose internal storage or an SD card. After that, folders and ZIP subtitle packs open inside MoonStream.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MsColors.TextSecondary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(roots, key = { it.uri.toString() }) { root ->
                            BrowserRow(
                                icon = if (root.name.contains("SD", true) ||
                                    root.name.contains("external", true)
                                ) Icons.Filled.SdCard else Icons.Filled.Storage,
                                title = root.name,
                                detail = "Tap to browse",
                                onClick = { onOpenRoot(root) },
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable { onRemoveRoot(root) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove storage",
                                            tint = MsColors.TextSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MsColors.Accent)
                        .clickable { onAddStorage() }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = MsColors.OnAccent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (roots.isEmpty()) "Add storage" else "Add another storage",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.OnAccent,
                    )
                }
            } else {
                MsTextField(
                    value = query,
                    onValueChange = { query = it },
                    hint = "Search this folder",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                when {
                    loading -> Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) { IosSpinner() }
                    shown.isEmpty() -> Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No folders, subtitles or ZIP files here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MsColors.TextSecondary,
                        )
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(shown, key = { it.uri.toString() }) { entry ->
                            BrowserRow(
                                icon = when {
                                    entry.isDirectory -> Icons.Filled.Folder
                                    entry.extension == "zip" -> Icons.Filled.Archive
                                    else -> Icons.Filled.Description
                                },
                                title = entry.name,
                                detail = when {
                                    entry.isDirectory -> "Folder"
                                    entry.extension == "zip" ->
                                        "ZIP subtitle pack · ${formatBrowserBytes(entry.sizeBytes)}"
                                    else -> formatBrowserBytes(entry.sizeBytes)
                                },
                                onClick = {
                                    if (entry.isDirectory) onOpenFolder(entry)
                                    else onPickFile(entry)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    accent: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(
                if (accent) MsColors.Accent.copy(alpha = 0.16f)
                else MsColors.SurfaceAlt,
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (accent) MsColors.Accent else MsColors.TextPrimary,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun BrowserRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MsColors.SurfaceAlt)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MsColors.Accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MsColors.Accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MsColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
        trailing?.invoke()
    }
}

private fun formatBrowserBytes(bytes: Long): String {
    if (bytes <= 0) return ""
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}
