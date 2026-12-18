package com.moon.moonstream.ui.screens

import com.moon.moonstream.ui.components.pressScale
import com.moon.moonstream.ui.components.elasticRow

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.moon.moonstream.ui.components.MsToast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.moon.moonstream.server.ServerTelemetry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moon.moonstream.index.db.MsDatabase
import com.moon.moonstream.index.db.ContinueWatchingItem
import com.moon.moonstream.index.db.WatchlistItem
import com.moon.moonstream.ui.components.IosActionSheet
import com.moon.moonstream.ui.components.IosSheetButton
import com.moon.moonstream.ui.components.MsCard
import com.moon.moonstream.ui.state.AppUiState
import com.moon.moonstream.ui.stats.StatsRange
import com.moon.moonstream.ui.stats.WatchStatsLoader
import com.moon.moonstream.ui.theme.Doto
import com.moon.moonstream.ui.theme.MsColors
import com.moon.moonstream.ui.theme.doto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Server home screen.
 *
 * One unified server card: gold gradient border (with a single slow sheen
 * sweep while ON — the only looping animation on this screen, so it stays
 * light on battery), the power switch, and — NoxMedia-style — the manifest
 * URL drawer that slides down INSIDE the same card when the server is on.
 * Tapping the manifest row copies the link. Everything below appears only
 * while the server is ON.
 */

/**
 * Signature glow palette for the server card — follows the active accent
 * (MsColors.GlowLight / GlowDeep / GlowDark), so the card's aura matches
 * the theme. Works with AMOLED on or off.
 */

@Composable
fun ServerScreen(
    onOpenLibrary: () -> Unit = {},
    onOpenDetail: (Long) -> Unit = {},
    onOpenStats: () -> Unit = {},
) {
    val context = LocalContext.current
    val on = AppUiState.serverOn
    // Android 13+ needs the notification permission at runtime; without it the
    // foreground service runs but its notification (with the Stop button) is
    // silently hidden. Ask the moment the user turns the server on.
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        AppUiState.toggleServer(context)
        if (!granted) {
            MsToast.show("Server starting — allow notifications to see its status and Stop button.")
        } else {
            MsToast.show("Starting server…")
        }
    }

    // Restore scroll after rows load (moon 2026-12-18): content
    // height is small on first frame, clamping scroll to top.
    LaunchedEffect(Unit) {
        val target = HomeScrollState.saved
        if (target > 0) {
            delay(50)
            HomeScrollState.state.scrollTo(target)
            delay(250)
            HomeScrollState.state.scrollTo(target)
        }
    }
    DisposableEffect(Unit) {
        onDispose { HomeScrollState.saved = HomeScrollState.state.value }
    }

    val onToggle = {
        // serverOn is written only by the foreground service, so the toggle
        // always reflects the real state — but it flips asynchronously, so
        // base the toast on the intended action, not the stale value.
        val turningOn = !AppUiState.serverOn
        if (turningOn && needsNotifPermission(context)) {
            // Android 13+: without this grant the service's notification is
            // silently suppressed — the exact "no notification" bug.
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            AppUiState.toggleServer(context)
            MsToast.show(if (turningOn) "Starting server…" else "Stopping server…")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MsColors.Bg)
            .verticalScroll(HomeScrollState.state)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "MoonStream",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MsColors.TextPrimary,
            )
            MsSectionEyebrow(if (on) "RUNNING" else "IDLE")
        }

        ServerCard(on = on, onToggle = onToggle)

        // Library + Recently Added: always visible, like NoxMedia —
        // they don't need the server running. No "LIBRARY" eyebrow above
        // the card (moon's 2026-11-28): the card itself says "Library ›".
        LibraryDashboardCard(onOpenLibrary = onOpenLibrary)

        // Watch Stats (moon's pick 2026-11-10): a simple card under the
        // Library card — this week's hours, titles finished, streak.
        // Tapping it opens the full stats screen.
        StatsSummaryCard(onOpenStats = onOpenStats)

        RecentlyAddedRow(onOpenLibrary = onOpenLibrary, onOpenDetail = onOpenDetail)

        ContinueWatchingRow(onOpenDetail = onOpenDetail)

        WatchlistRow(onOpenDetail = onOpenDetail)

        // Room for the floating pill: last content scrolls fully into view.
        Spacer(Modifier.height(106.dp))
    }
}

/** Small caps section eyebrow for the home screen hierarchy. */
@Composable
private fun MsSectionEyebrow(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MsColors.TextSecondary,
        letterSpacing = 1.5.sp,
    )
}

/**
 * The unified server card.
 *
 * - Outer wrapper draws the gradient border (gold when ON, flat dark when
 *   OFF) via the background+padding trick — no Canvas needed.
 * - When ON, a single slow sheen sweeps across the gold border. This is the
 *   ONLY looping animation on the screen: one animated float driving one
 *   brush, GPU-composited, so it stays cheap on a budget phone.
 * - The manifest drawer slides down inside the same card (separator line +
 *   tap-to-copy row) when the server is on — NoxMedia style.
 */
/**
 * Server card v4 — cinematic "Swipe to awaken" (moon's design 2026-11-04,
 * v4 polish 2026-11-04: soft wipe, URL from behind, progress-tied glow).
 *
 * - Fixed card height (no OFF/ON jump).
 * - SOFT WIPE: the pill is a light edge. ON content fades in left-to-right
 *   as the pill moves (feathered, not hard-clipped — no mid-letter cuts).
 *   OFF content fades out as the pill approaches. No ghosting.
 * - URL is PART OF THE CARD: slides down from behind, rounded bottom
 *   corners, top tucked behind the main card.
 * - Static mesh-style gradient inside. Outline sheen runs only when
 *   waking/wake, intensity tied to swipe progress (0=dark, 1=full glow).
 * - Metrics (uptime/speed/session/total) clean layout, visible when ON.
 * - 70% snap threshold both ways; left 20% magnetic catch. Swipe-only.
 * - States: IDLE → STARTING → RUNNING → STOPPING → IDLE.
 */
private enum class ServerCardState { IDLE, STARTING, RUNNING, STOPPING }

/** Soft horizontal wipe: content fades in left of [revealX], out right of it.
 *  Offscreen compositing isolates the DstIn blend so it can't punch through
 *  to the card background (moon's 2026-11-05: recents thumbnail showed the
 *  wallpaper through the card). */
private fun Modifier.softWipe(revealX: Float, featherPx: Float, widthPx: Float) =
    this.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
        drawContent()
        if (widthPx <= 0f) return@drawWithContent
        val startFrac = ((revealX - featherPx) / widthPx).coerceIn(0f, 1f)
        val endFrac = ((revealX + featherPx) / widthPx).coerceIn(0f, 1f)
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Black,
                startFrac to Color.Black,
                endFrac to Color.Transparent,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/** Inverse soft wipe: content fades in right of [revealX], out left of it.
 *  Offscreen compositing isolates the DstIn blend (same recents fix). */
private fun Modifier.softWipeInverse(revealX: Float, featherPx: Float, widthPx: Float) =
    this.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
        drawContent()
        if (widthPx <= 0f) return@drawWithContent
        val startFrac = ((revealX - featherPx) / widthPx).coerceIn(0f, 1f)
        val endFrac = ((revealX + featherPx) / widthPx).coerceIn(0f, 1f)
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                startFrac to Color.Transparent,
                endFrac to Color.Black,
                1f to Color.Black,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun ServerCard(on: Boolean, onToggle: () -> Unit) {
    // Optimization 4 (2026-12-16): one uptime tick loop, owned by this
    // card and running only while the server is on. The old screen had
    // two 1s loops, one ticking even when off, recomposing the screen.
    var uptimeSecs by remember(on) {
        mutableIntStateOf(if (on) ServerTelemetry.uptimeSecs() else 0)
    }
    LaunchedEffect(on) {
        if (!on) return@LaunchedEffect
        while (true) {
            delay(1000)
            val next = ServerTelemetry.uptimeSecs()
            if (next != uptimeSecs) uptimeSecs = next
        }
    }
    // Sheen only while server on (moon 2026-12-17 heat/battery):
    // the infinite transition recomposed this card every frame even
    // when off, keeping GPU busy on Home.
    val sheenAnim = remember { Animatable(0.5f) }
    LaunchedEffect(on) {
        if (!on) {
            sheenAnim.snapTo(0.5f)
            return@LaunchedEffect
        }
        while (true) {
            sheenAnim.animateTo(1f, tween(3000, easing = LinearEasing))
            sheenAnim.animateTo(0f, tween(3000, easing = LinearEasing))
        }
    }
    val sheenX = sheenAnim.value

    // Start in the real state (moon's 2026-11-06): on a fresh composition —
    // first open or back from another screen — an already-running server
    // must render RUNNING at once, not flip IDLE→RUNNING and replay the
    // wake-up animation. Also fixes the drag handler reading the wrong
    // branch if the user swipes in the first instant after returning.
    var cardState by remember { mutableStateOf(if (on) ServerCardState.RUNNING else ServerCardState.IDLE) }
    LaunchedEffect(on) {
        cardState = if (on) ServerCardState.RUNNING else ServerCardState.IDLE
    }

    // Swipe-pill state.
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var pillOffsetPx by remember { mutableFloatStateOf(0f) }
    val pillWidthPx = with(density) { 84.dp.toPx() }
    val featherPx = with(density) { 48.dp.toPx() }
    val maxOffset = (trackWidthPx - pillWidthPx).coerceAtLeast(0f)

    // Progress 0f (OFF) → 1f (ON), driven by the pill.
    val progress = if (maxOffset > 0f) (pillOffsetPx / maxOffset).coerceIn(0f, 1f) else 0f
    val widthPxF = trackWidthPx.toFloat()

    // Sync pill if server flips externally (notification Stop button).
    // Fresh composition (first open, or back from another screen) SNAPS to
    // the real state instead of sliding — the slide IS the wake-up
    // animation, and replaying it on every return is the bug moon reported
    // 2026-11-06. Real flips while the screen is visible still animate.
    var pillSettled by remember { mutableStateOf(false) }
    LaunchedEffect(on, maxOffset) {
        if (maxOffset <= 0f) return@LaunchedEffect
        val target = if (on) maxOffset else 0f
        if (pillOffsetPx != target && cardState != ServerCardState.STARTING && cardState != ServerCardState.STOPPING) {
            if (!pillSettled) {
                pillOffsetPx = target
            } else {
                Animatable(pillOffsetPx).animateTo(target, tween(300)) { pillOffsetPx = value }
            }
        }
        pillSettled = true
    }

    val dragState = rememberDraggableState { delta ->
        pillOffsetPx = (pillOffsetPx + delta).coerceIn(0f, maxOffset)
    }

    // Border: dark when OFF, animated sheen when waking/ON.
    // Intensity follows the swipe progress (moon's point 3).
    val borderBrush: Brush = if (progress > 0.02f) {
        val c = sheenX
        val a = progress.coerceIn(0f, 1f)
        Brush.linearGradient(
            0.00f to MsColors.GlowDark.copy(alpha = a),
            (c - 0.30f).coerceIn(0.001f, 0.999f) to MsColors.GlowDeep.copy(alpha = a),
            c.coerceIn(0.001f, 0.999f) to MsColors.GlowLight.copy(alpha = a),
            (c + 0.30f).coerceIn(0.001f, 0.999f) to MsColors.GlowDeep.copy(alpha = a),
            1.00f to MsColors.GlowDark.copy(alpha = a),
        )
    } else {
        Brush.linearGradient(listOf(Color(0xFF26262C), Color(0xFF26262C)))
    }

    // Fixed card height.
    val cardHeight = 240.dp
    // URL drawer reveal (moon's 2026-11-06): NO boolean gate — the drawer
    // slides down progressively AS the pill moves (reveal = progress,
    // 0 = hidden, 1 = fully down), instead of popping in at 50%.
    // Its full height is measured once fully open; before that a 58dp
    // estimate (1dp divider + 18dp padding + one text line) is close
    // enough that the slide looks right from the first swipe.
    var drawerFullHeightPx by remember {
        mutableIntStateOf(with(density) { 58.dp.toPx() }.roundToInt())
    }
    // URL only once the swipe has basically committed (past the 70%
    // on-threshold) — never while merely dragging with server off
    // (moon's 2026-12-16 video).
    val drawerReveal = ((progress - 0.7f) / 0.3f).coerceIn(0f, 1f)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Main card.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(borderBrush)
                .padding(1.5.dp)
                .clip(RoundedCornerShape(26.5.dp))
                .background(
                    // Inner gradient as the card's OWN background (moon's
                    // 2026-11-05: "still no gradient inside" — the child
                    // gradient Boxes weren't rendering). Accent blended over
                    // #131316, top-strong, fading down; OFF = plain #131316.
                    Brush.verticalGradient(
                        colors = listOf(
                            MsColors.Accent.copy(alpha = 0.38f * progress)
                                .compositeOver(Color(0xFF131316)),
                            MsColors.Accent.copy(alpha = 0.14f * progress)
                                .compositeOver(Color(0xFF131316)),
                            Color(0xFF131316),
                        ),
                    ),
                ),
        ) {

            // Content: track on top, URL below it — all inside the card.
            Column(modifier = Modifier.fillMaxWidth()) {
                // The swipe track.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight)
                        .onSizeChanged { trackWidthPx = it.width },
                ) {
                    if (trackWidthPx > 0) {
                        // OFF layer: Starting/Stopping labels (inverse wipe).
                        if (cardState != ServerCardState.IDLE || progress >= 0.1f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .softWipeInverse(pillOffsetPx, featherPx, widthPxF)
                                    .alpha((1f - progress).coerceIn(0f, 1f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val label = when (cardState) {
                                    ServerCardState.STARTING -> "Starting\u2026"
                                    ServerCardState.STOPPING -> "Stopping\u2026"
                                    else -> null
                                }
                                if (label != null) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = Doto),
                                        color = MsColors.TextSecondary,
                                        modifier = Modifier.padding(start = 84.dp, end = 16.dp),
                                    )
                                }
                            }
                        }

                        // ON layer: fades in left-to-right as the pill moves.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .softWipe(pillOffsetPx, featherPx, widthPxF)
                                .alpha(progress.coerceIn(0f, 1f)),
                        ) {
                            // ON content is CENTERED in the card MINUS the swipe
                            // pill (moon's 2026-11-06: the session pill looked
                            // centre-aligned while the title and uptime/speed
                            // sat left). The 84dp end padding reserves the
                            // pill's width, so CenterHorizontally lands on the
                            // centre of the pill-excluded area, not the card.
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 22.dp, top = 22.dp, bottom = 22.dp, end = 22.dp + 84.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val statusLabel = when (cardState) {
                                    ServerCardState.STARTING -> "Server Starting"
                                    ServerCardState.STOPPING -> "Server Stopping"
                                    else -> "Server Awaked"
                                }
                                Text(
                                    statusLabel,
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = Doto),
                                    color = Color.White,
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.wrapContentWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(
                                            formatUptime(uptimeSecs),
                                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Doto),
                                            color = Color.White,
                                        )
                                        Text("uptime", style = MaterialTheme.typography.bodySmall, color = MsColors.TextSecondary)
                                    }
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(
                                            formatBytes(ServerTelemetry.averageSpeedBps()) + "/s",
                                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Doto),
                                            color = Color.White,
                                        )
                                        Text("speed", style = MaterialTheme.typography.bodySmall, color = MsColors.TextSecondary)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                // Session-only pill (moon's 2026-11-05: "remove
                                // that all time data transfer, just session wise
                                // only needed"). Clears the swipe pill.
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.35f))
                                        .padding(vertical = 10.dp, horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "session ${formatBytes(ServerTelemetry.sessionBytes)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Hint — INSIDE the track, full-size overlay, centred.
                    // Drawn before the pill so the pill stays on top (draggable).
                    if (cardState == ServerCardState.IDLE || cardState == ServerCardState.STARTING) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .softWipeInverse(pillOffsetPx, featherPx, widthPxF)
                                .alpha((1f - progress).coerceIn(0f, 1f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Swipe to awaken",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = Doto),
                                color = MsColors.TextPrimary,
                                modifier = Modifier.padding(start = 100.dp, end = 16.dp),
                            )
                        }
                    }

                    // The pill — the light edge (on top, draggable).
                    val pillColor = androidx.compose.ui.graphics.lerp(
                        Color.White.copy(alpha = 0.92f),
                        MsColors.Accent,
                        progress.coerceIn(0f, 1f),
                    )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(pillOffsetPx.roundToInt(), 0) }
                            .width(84.dp)
                            .fillMaxHeight()
                            .padding(vertical = 10.dp, horizontal = 8.dp)
                            .clip(RoundedCornerShape(34.dp))
                            .background(pillColor)
                            .draggable(
                                state = dragState,
                                orientation = Orientation.Horizontal,
                                onDragStopped = {
                                    val fraction = if (maxOffset > 0f) pillOffsetPx / maxOffset else 0f
                                    scope.launch {
                                        if (cardState == ServerCardState.IDLE) {
                                            if (fraction >= 0.7f) {
                                                cardState = ServerCardState.STARTING
                                                Animatable(pillOffsetPx).animateTo(maxOffset, tween(300)) { pillOffsetPx = value }
                                                onToggle()
                                            } else {
                                                val duration = if (fraction <= 0.2f) 150 else 300
                                                Animatable(pillOffsetPx).animateTo(0f, tween(duration)) { pillOffsetPx = value }
                                            }
                                        } else if (cardState == ServerCardState.RUNNING) {
                                            if (fraction <= 0.3f) {
                                                cardState = ServerCardState.STOPPING
                                                Animatable(pillOffsetPx).animateTo(0f, tween(300)) { pillOffsetPx = value }
                                                onToggle()
                                            } else {
                                                Animatable(pillOffsetPx).animateTo(maxOffset, tween(300)) { pillOffsetPx = value }
                                            }
                                        }
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = androidx.compose.material.icons.Icons.Filled.ChevronRight,
                            contentDescription = if (progress > 0.5f) "Swipe to stop" else "Swipe to awaken",
                            tint = if (progress > 0.5f) Color.White else Color.Black.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    rotationZ = progress * 180f
                                },
                        )
                    }
                }

                // URL row INSIDE the card, below the track, behind a divider.
                // Height grows with the pill (clipped, so it slides down
                // from behind the divider) and fades in at the same time.
                // Slides back up when the pill returns.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            clip = true
                            alpha = drawerReveal
                        }
                        .height(with(density) { (drawerFullHeightPx * drawerReveal).toDp() }),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                // Only trust the measurement when fully open
                                // (otherwise the clip itself shrinks it).
                                if (drawerReveal >= 1f && size.height > 0) {
                                    drawerFullHeightPx = size.height
                                }
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.08f)),
                        )
                        ManifestDrawer(
                            active = cardState == ServerCardState.RUNNING,
                            starting = cardState == ServerCardState.STARTING,
                        )
                    }
                }
            }
        }
    }
}


/**
 * URL text with a scramble animation (moon's 2026-11-06 rework):
 * - "URL: " is a STATIC prefix — never part of the animation, so it
 *   never looks like it's typing.
 * - Only letters/digits randomize; separators (. : / etc.) stay fixed.
 * - ALL chars randomize TOGETHER on every step and resolve TOGETHER at
 *   the end — no left-to-right reveal. 10 steps x 100ms = ~1s, starting
 *   once the server is actually RUNNING.
 * - While the server is STARTING the URL scrambles continuously (moon's
 *   2026-11-15: the plain URL showed first and only THEN scrambled,
 *   which looked broken — the scramble is the reveal, not a garble).
 */
@Composable
private fun ScrambleUrlText(
    url: String,
    active: Boolean,
    starting: Boolean,
    modifier: Modifier = Modifier,
) {
    var display by remember { mutableStateOf(url) }
    // Only scramble on a real OFF→ON flip while this screen is visible.
    // A fresh composition with the server already on must show the plain
    // URL at once (moon's 2026-11-06: the scramble replayed on every return).
    var wasActive by remember { mutableStateOf(active) }
    LaunchedEffect(url, active, starting) {
        if (url.isEmpty()) { display = ""; wasActive = false; return@LaunchedEffect }
        if (starting) {
            // Server still waking: keep the URL scrambling so the plain
            // URL never flashes before the reveal. The effect restarts
            // (and this loop is cancelled) when STARTING ends.
            wasActive = false
            while (true) {
                display = scrambleUrl(url)
                delay(100)
            }
        }
        if (!active) { display = url; wasActive = false; return@LaunchedEffect }
        if (!wasActive) {
            repeat(10) {
                display = scrambleUrl(url)
                delay(100)
            }
            display = url
        }
        wasActive = true
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            "URL: ",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Doto),
            color = MsColors.TextSecondary,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            display,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Doto),
            color = MsColors.TextSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** One scramble frame: letters/digits randomized, separators fixed. */
private fun scrambleUrl(url: String): String {
    val pool = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    return buildString {
        url.forEach { c ->
            if (c.isLetterOrDigit()) append(pool.random()) else append(c)
        }
    }
}

/**
 * The manifest URL row. The WHOLE row is tappable and copies the link
 * (not just an icon) — a short gold flash confirms the copy.
 */
@Composable
private fun ManifestDrawer(active: Boolean, starting: Boolean) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val url = AppUiState.manifestLink
    var copied by remember { mutableStateOf(false) }
    val flash by animateColorAsState(
        targetValue = if (copied) MsColors.GlowLight.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = tween(250),
        label = "copyFlash",
    )
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.25f))
            .background(flash)
            .clickable {
                clipboard.setText(AnnotatedString(url))
                copied = true
                MsToast.show("Manifest URL copied")
            }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScrambleUrlText(url = url, active = active, starting = starting, modifier = Modifier.weight(1f))
        // NoxMedia-style "copied" feedback (moon's request 2026-11-01).
        AnimatedVisibility(
            visible = copied,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(300)),
        ) {
            Text(
                "copied",
                style = MaterialTheme.typography.bodySmall,
                color = MsColors.GlowLight,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (!copied) {
            Icon(
                Icons.Filled.ContentCopy,
                contentDescription = "Copy URL",
                tint = MsColors.TextSecondary,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(18.dp),
            )
        }
    }
}


private data class LibraryStats(
    val titles: Int = 0,
    val files: Int = 0,
    val sizeBytes: Long = 0,
    val movies: Int = 0,
    val shows: Int = 0,
    val episodes: Int = 0,
)

/**
 * Library dashboard card: purple gradient with a gradient outline, fed by
 * REAL Room stats (no more fake numbers). The count-up replays on every
 * return to the home screen, like the Stats card (moon's 2026-11-28) —
 * no looping animation, so it costs nothing after the first second.
 * (Reverses moon's 2026-11-06 "must NOT replay from 0" — he now wants
 * the replay, same as the watch-time stats.)
 */

@Composable
private fun LibraryDashboardCard(onOpenLibrary: () -> Unit) {
    val context = LocalContext.current
    var stats by remember { mutableStateOf(LibraryStats()) }
    var latest by remember { mutableStateOf(emptyList<String>()) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val db = MsDatabase.get(context)
            val movies = db.mediaDao().countByType("movie")
            val series = db.mediaDao().countByType("series")
            val anime = db.mediaDao().countByType("anime")
            LibraryStats(
                titles = db.mediaDao().countAll(),
                files = db.streamDao().countAll(),
                sizeBytes = db.streamDao().totalSize(),
                movies = movies,
                shows = series + anime,
                episodes = db.mediaDao().episodeTotal(),
            ) to db.mediaDao().latestTitles()
        }
        stats = loaded.first
        latest = loaded.second
    }

    // Count-ups toward the real values. The numbers animate from 0 on
    // every return to the home screen, like the Stats card (moon's
    // 2026-11-28): a fresh composition starts the Animatables at 0, so
    // animateTo replays the count-up; a real change while the screen is
    // visible glides from the current value instead (no snap to 0).
    // The values themselves are the already-loaded counts — the animation
    // never re-counts, it only plays the numbers that are set.
    val titles = remember { Animatable(0f) }
    val files = remember { Animatable(0f) }
    LaunchedEffect(stats) {
        if (stats.titles > 0 || stats.files > 0) {
            titles.animateTo(stats.titles.toFloat(), tween(1100))
            files.animateTo(stats.files.toFloat(), tween(1100))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                // Richer "mesh-like" gradient: layered radial glows over a
                // linear base (moon's request 2026-11-03). True mesh gradients
                // aren't in Compose, this is the closest.
                Brush.linearGradient(
                    listOf(
                        MsColors.GlowLight,
                        MsColors.GlowDeep,
                        MsColors.GlowDeep.copy(alpha = 0.7f),
                        MsColors.Bg,
                    ),
                ),
            )
            .clickable(onClick = onOpenLibrary)
            .padding(1.5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.5.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MsColors.GlowDeep.copy(alpha = 0.75f),
                            MsColors.GlowDeep.copy(alpha = 0.35f),
                            MsColors.Bg,
                            MsColors.Bg,
                        ),
                        center = androidx.compose.ui.geometry.Offset(0.15f, 0.1f),
                        radius = 900f,
                    ),
                )
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Library",
                            style = MaterialTheme.typography.titleMedium.doto(),
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                        Text(
                            "›",
                            style = MaterialTheme.typography.titleLarge.doto(),
                            fontWeight = FontWeight.Light,
                            color = MsColors.TextSecondary,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    Text(
                        text = formatBytes(stats.sizeBytes),
                        style = MaterialTheme.typography.bodyMedium.doto(),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // The number + "files" live in their own weighted Row: it
                    // takes ALL space left by the titles, and inside it the
                    // number may only shrink against "files" — never against
                    // a spacer. (0.15.119 put weight(1f) on the number AND on
                    // the spacer, splitting the space in half — "18,359"
                    // clipped to "18…".)
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = formatCount(files.value.toInt()),
                            style = MaterialTheme.typography.displaySmall.doto(),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = "files",
                            style = MaterialTheme.typography.bodyMedium.doto(),
                            color = MsColors.TextSecondary,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Text(
                        text = "${formatCount(titles.value.toInt())} titles",
                        style = MaterialTheme.typography.bodyMedium.doto(),
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }

                // Breakdown owns the FULL width now — nothing competes with it.
                // Structured row (moon's 2026-11-06): even gaps, and only the
                // last group shrinks — Movies/Shows are never cut mid-number.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val breakStyle = MaterialTheme.typography.bodySmall.doto()
                    Text(
                        text = "${formatCount(stats.movies)} Movies",
                        style = breakStyle,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(text = "·", style = breakStyle, color = MsColors.TextSecondary)
                    Text(
                        text = "${formatCount(stats.shows)} Shows",
                        style = breakStyle,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(text = "·", style = breakStyle, color = MsColors.TextSecondary)
                    Text(
                        text = "${formatCount(stats.episodes)} Ep",
                        style = breakStyle,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                // Latest indexed titles — one line, NoxMedia-style.
                if (latest.isNotEmpty()) {
                    Text(
                        text = "New: " + latest.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.TextSecondary.copy(alpha = 0.75f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun formatCount(n: Int): String =
    String.format(Locale.US, "%,d", n)

/**
 * Watch Stats summary card (moon's pick 2026-11-10): a simple card under
 * the Library card — this week's hours, titles finished, current streak.
 * Tapping it opens the full stats screen.
 *
 * Styled to MATCH the Library card (moon's fix 2026-11-11 — the plain
 * grey MsCard looked flat next to it): the same linear-gradient border
 * (the glow/outline), the same radial-gradient inner, and Doto for the
 * title and the big numbers.
 */
@Composable
private fun StatsSummaryCard(onOpenStats: () -> Unit) {
    val context = LocalContext.current
    var weekHours by remember { mutableStateOf<Long?>(null) }
    var weekEpisodes by remember { mutableStateOf<Int?>(null) }
    var weekMovies by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf<Int?>(null) }
    var streak by remember { mutableStateOf<Int?>(null) }
    var todayMs by remember { mutableStateOf<Long?>(null) }
    var prevHoursMs by remember { mutableStateOf<Long?>(null) }
    var chart by remember { mutableStateOf<List<Pair<String, Float>>>(emptyList()) }
    // One-shot count-up of the big number (moon's 2026-11-11): it reads the
    // animation inside the Text, so only that line recomposes while it runs.
    val hoursAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(weekHours) {
        hoursAnim.snapTo(0f)
        hoursAnim.animateTo(
            1f,
            androidx.compose.animation.core.tween(
                700,
                easing = androidx.compose.animation.core.FastOutSlowInEasing,
            ),
        )
    }
    // " · ↑12%" against the previous week, or "" when there is nothing to
    // compare with yet. Huge rises stay a real percentage, compacted
    // (moon's 2026-12-11): "↑42.1k%", not "↑42085%" or "↑422x".
    val deltaSuffix = run {
        val now = weekHours
        val prev = prevHoursMs
        if (now == null || prev == null || prev <= 0L) "" else {
            val pct = (now - prev) * 100f / prev
            when {
                pct >= 1000f -> " · ↑${String.format(java.util.Locale.US, "%.1f", pct / 1000f)}k%"
                pct >= 0f -> " · ↑${pct.toInt()}%"
                else -> " · ↓${(-pct).toInt()}%"
            }
        }
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val db = MsDatabase.get(context)
            val week = WatchStatsLoader.load(db, StatsRange.WEEK)
            val all = WatchStatsLoader.load(db, StatsRange.ALL)
            StatsSummaryData(
                weekHoursMs = week.hoursWatchedMs,
                weekEpisodes = week.episodesWatched,
                weekMovies = week.moviesWatched,
                finished = all.titlesFinished,
                streak = all.currentStreakDays,
                todayMs = week.todayMs,
                prevHoursMs = week.prevHoursMs,
                chartBars = week.chartBars,
            )
        }
        weekHours = loaded.weekHoursMs
        weekEpisodes = loaded.weekEpisodes
        weekMovies = loaded.weekMovies
        finished = loaded.finished
        streak = loaded.streak
        todayMs = loaded.todayMs
        prevHoursMs = loaded.prevHoursMs
        chart = loaded.chartBars
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MsColors.GlowLight,
                        MsColors.GlowDeep,
                        MsColors.GlowDeep.copy(alpha = 0.7f),
                        MsColors.Bg,
                    ),
                ),
            )
            .clickable(
                // No Android ripple (moon's fix 2026-11-11): the grey flash
                // on tap looked wrong on the gradient card.
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onOpenStats,
            )
            .padding(1.5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.5.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MsColors.GlowDeep.copy(alpha = 0.75f),
                            MsColors.GlowDeep.copy(alpha = 0.35f),
                            MsColors.Bg,
                            MsColors.Bg,
                        ),
                        center = Offset(0.15f, 0.1f),
                        radius = 900f,
                    ),
                )
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Your Stats",
                            style = MaterialTheme.typography.titleMedium.doto(),
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                        Text(
                            "›",
                            style = MaterialTheme.typography.titleLarge.doto(),
                            fontWeight = FontWeight.Light,
                            color = MsColors.TextSecondary,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    Text(
                        text = if (streak == null) "" else "${streak}d streak",
                        style = MaterialTheme.typography.bodyMedium.doto(),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Big number + period only (moon's 2026-11-16): "0 finished"
                // used to sit in this row too, and the two fixed texts left
                // the wide Doto number ~120px — "1h 24m" rendered as "1...".
                // Finished moved down to the counts line.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (weekHours == null) "…"
                        else formatStatHours((weekHours!! * hoursAnim.value).toLong()),
                        style = MaterialTheme.typography.displaySmall.doto(),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "this week" + deltaSuffix,
                        style = MaterialTheme.typography.bodyMedium.doto(),
                        color = MsColors.TextSecondary,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val breakStyle = MaterialTheme.typography.bodySmall.doto()
                    Text(
                        text = "${weekEpisodes ?: 0} Episodes",
                        style = breakStyle,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(text = "·", style = breakStyle, color = MsColors.TextSecondary)
                    Text(
                        text = "${weekMovies ?: 0} Movies",
                        style = breakStyle,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(text = "·", style = breakStyle, color = MsColors.TextSecondary)
                    Text(
                        text = "${finished ?: 0} finished",
                        style = breakStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Last 7 days as tiny bars (moon's 2026-11-11): the same
                // chart as the stats screen, in one cheap row — 7 flat
                // boxes and no animation, so the home screen stays light.
                // No track behind the bars (moon's 2026-11-17): the faint
                // full-height track read as a low-color box behind each
                // bar. A day with no watching shows nothing; a day with
                // any watching gets at least a 7% strip so it stays
                // visible next to the tallest day.
                if (chart.any { it.second > 0f }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        val max = (chart.maxOfOrNull { it.second } ?: 0f).coerceAtLeast(0.001f)
                        chart.forEach { (_, hours) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (hours > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight((hours / max).coerceIn(0.07f, 1f))
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(MsColors.Accent.copy(alpha = 0.7f)),
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "Today ${formatStatHours(todayMs ?: 0L)}",
                    style = MaterialTheme.typography.labelSmall.doto(),
                    color = MsColors.TextSecondary.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private data class StatsSummaryData(
    val weekHoursMs: Long,
    val weekEpisodes: Int,
    val weekMovies: Int,
    val finished: Int,
    val streak: Int,
    val todayMs: Long,
    val prevHoursMs: Long,
    val chartBars: List<Pair<String, Float>>,
)

/** "18h 24m" for the stats card. */
private fun formatStatHours(ms: Long): String {
    val totalMin = (ms / 60_000L).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val pb = bytes / 1_125_899_906_842_624.0
    if (pb >= 1) return String.format(Locale.US, "%.1f PB", pb)
    val tb = bytes / 1_099_511_627_776.0
    if (tb >= 1) return String.format(Locale.US, "%.1f TB", tb)
    val gb = bytes / 1_073_741_824.0
    if (gb >= 1) return String.format(Locale.US, "%.1f GB", gb)
    val mb = bytes / 1_048_576.0
    if (mb >= 1) return String.format(Locale.US, "%.0f MB", mb)
    val kb = bytes / 1024.0
    return String.format(Locale.US, "%.0f KB", kb)
}

private fun formatUptime(secs: Int): String {
    val h = secs / 3600
    val m = (secs % 3600) / 60
    val s = secs % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun needsNotifPermission(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED

/**
 * Recently Added row: horizontal poster strip, always visible (like NoxMedia).
 */
@Composable
private fun RecentlyAddedRow(
    onOpenLibrary: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(HomeRowsCache.recent) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val db = com.moon.moonstream.index.db.MsDatabase.get(context)
            val recent = db.mediaDao().listVisible().take(10)
            withContext(Dispatchers.Main) { items = recent; HomeRowsCache.recent = recent }
        }
    }
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Recently Added",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = Doto),
                color = MsColors.TextPrimary,
            )
            Text(
                "view all →",
                style = MaterialTheme.typography.bodyMedium,
                color = MsColors.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenLibrary)
                    .padding(8.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .elasticRow()
                .horizontalScroll(rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items.forEach { m ->
                Column(modifier = Modifier.width(150.dp).pressScale()) {
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .height(225.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MsColors.SurfaceAlt)
                            .clickable(onClick = { onOpenDetail(m.id) }),
                    ) {
                        if (!m.posterUrl.isNullOrBlank()) {
                            coil.compose.AsyncImage(
                                model = com.moon.moonstream.util.PosterStyle.displayUrl(
                                    m.posterUrl, m.imdbId,
                                    com.moon.moonstream.index.scan.ScanPrefs.getPosterStyle(context),
                                    com.moon.moonstream.index.scan.ScanPrefs.getPosterTemplate(context),
                                ),
                                contentDescription = m.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    m.title.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineLarge.copy(fontFamily = Doto),
                                    color = MsColors.TextSecondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        m.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${m.year ?: ""} · ${formatBytes(m.totalSize)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.Accent.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Continue Watching row: horizontal poster strip with a progress line and an
 * SxxExx chip on the poster, under Recently Added (moon's request 2026-11-04).
 *
 * Fixed 2026-11-05 — see docs/FIXES-2026-11-05.md:
 * - LIVE data: collected from Room as a Flow. The old version reloaded only on
 *   the *Activity's* ON_RESUME, which never fires here (screens are swapped
 *   inside one Activity) — the strip could stay stale or empty after watching.
 * - One poster per SHOW, not per file (E01 + E02 no longer both appear).
 * - Poster/title come from a JOIN, so a re-index can't leave a blank tile.
 * - SxxExx moved onto the poster (top-left chip), as designed.
 * - Progress line always has a visible track, even before duration is known.
 */
/**
 * One Continue Watching poster: tap opens Detail; a short long-press
 * (~500ms, moon's 2026-12-16) opens a context menu — Remove from
 * Continue Watching, or Mark as watched. The old 2s hold-to-mark
 * directly is gone: holding no longer changes anything by itself.
 */
@Composable
private fun ContinueWatchingPoster(
    w: ContinueWatchingItem,
    onOpenDetail: (Long) -> Unit,
    onMarkWatched: (ContinueWatchingItem) -> Unit,
    onRemove: (ContinueWatchingItem) -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.width(150.dp).pressScale()) {
        Box(
            modifier = Modifier
                .width(150.dp)
                .height(225.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MsColors.SurfaceAlt)
                .pointerInput(w.streamFileId) {
                    detectTapGestures(
                        onTap = { onOpenDetail(w.mediaId) },
                        onLongPress = { menuOpen = true },
                    )
                },
        ) {
            if (!w.posterUrl.isNullOrBlank()) {
                coil.compose.AsyncImage(
                    model = com.moon.moonstream.util.PosterStyle.displayUrl(
                        w.posterUrl, w.imdbId,
                        com.moon.moonstream.index.scan.ScanPrefs.getPosterStyle(context),
                        com.moon.moonstream.index.scan.ScanPrefs.getPosterTemplate(context),
                    ),
                    contentDescription = w.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        w.title.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = Doto),
                        color = MsColors.TextSecondary,
                    )
                }
            }
            // Continue Watching poster (moon 2026-12-18, style C):
            // bottom gradient, episode/Resume, time left + percent,
            // white progress bar.
            val progress = if (w.durationMs > 0L) {
                (w.positionMs.toFloat() / w.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
            ) {
                Text(
                    w.episodeLabel?.takeIf { it.isNotBlank() } ?: "Resume",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
                val leftMs = (w.durationMs - w.positionMs).coerceAtLeast(0L)
                val leftMin = (leftMs / 60000L).toInt()
                Text(
                    when {
                        w.durationMs <= 0L -> ""
                        leftMin >= 60 -> "${leftMin / 60}h ${leftMin % 60}m left · ${(progress * 100).toInt()}%"
                        else -> "$leftMin min left · ${(progress * 100).toInt()}%"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                )
                Spacer(Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.3f)),
                ) {
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White),
                        )
                    }
                }
            }
        }
        if (menuOpen) {
            IosActionSheet(
                onDismiss = { menuOpen = false },
                title = w.title,
                buttons = listOf(
                    IosSheetButton(
                        label = "Mark as watched",
                        onClick = {
                            menuOpen = false
                            onMarkWatched(w)
                        },
                    ),
                    IosSheetButton(
                        label = "Remove from Continue Watching",
                        isDestructive = true,
                        onClick = {
                            menuOpen = false
                            onRemove(w)
                        },
                    ),
                ),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            w.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MsColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(
                w.year?.toString(),
                w.type?.replaceFirstChar { it.uppercase() },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MsColors.Accent.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ContinueWatchingRow(
    onOpenDetail: (Long) -> Unit,
) {
    val context = LocalContext.current
    val db = remember(context) { com.moon.moonstream.index.db.MsDatabase.get(context) }
    val scope = rememberCoroutineScope()
    val rows by remember(db) {
        db.watchProgressDao().observeContinueWatching()
    }.collectAsState(initial = HomeRowsCache.continueWatching)

    LaunchedEffect(rows) { if (rows.isNotEmpty()) HomeRowsCache.continueWatching = rows }
    // Started (>10s) and not finished (<90%), newest file per show, 10 max.
    // Rows arrive playedAt DESC, so distinctBy keeps the most recent file.
    val items = remember(rows) {
        // DIAGNOSTIC (moon's 2026-11-05): row exists in DB but not showing
        com.moon.moonstream.util.AppLog.i("CW", "Flow returned ${rows.size} rows")
        rows.forEach {
            com.moon.moonstream.util.AppLog.i("CW", "Row: mediaId=${it.mediaId} pos=${it.positionMs} dur=${it.durationMs} title='${it.title}'")
        }
        val filtered = rows.filter {
            it.positionMs > 10_000L && (it.durationMs <= 0L || it.positionMs < it.durationMs * 0.9f)
        }.distinctBy { it.mediaId }.take(10)
        com.moon.moonstream.util.AppLog.i("CW", "After filter: ${filtered.size} items")
        filtered
    }
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(16.dp))
        Text(
            "Continue watching",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = Doto),
            color = MsColors.TextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .elasticRow()
                .horizontalScroll(rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items.forEach { w ->
                // Keyed so the hold state stays on the right poster
                // when an item leaves the row.
                key(w.streamFileId) {
                    ContinueWatchingPoster(
                        w = w,
                        onOpenDetail = onOpenDetail,
                        onMarkWatched = { item ->
                            scope.launch(Dispatchers.IO) {
                                val now = System.currentTimeMillis()
                                try {
                                    // Same end state as the player at >=90%:
                                    // resume cleared (leaves Continue
                                    // Watching), finish stamped (stats see
                                    // it), playedAt bumped so it lands in
                                    // the current stats range.
                                    db.watchProgressDao().updatePosition(
                                        item.streamFileId, 0L, item.durationMs, now,
                                    )
                                    db.watchProgressDao().markFinished(item.streamFileId, now)
                                    withContext(Dispatchers.Main) {
                                        MsToast.show("Marked as watched")
                                    }
                                } catch (e: Exception) {
                                    com.moon.moonstream.util.AppLog.e(
                                        "CW", "markWatched FAILED: ${e.message}",
                                    )
                                }
                            }
                        },
                        onRemove = { item ->
                            scope.launch(Dispatchers.IO) {
                                try {
                                    // Remove only: resume cleared so it
                                    // leaves the row, but NOT marked
                                    // finished and playedAt untouched —
                                    // stats and ordering do not change.
                                    db.watchProgressDao().clearResume(
                                        item.streamFileId, item.durationMs,
                                    )
                                    withContext(Dispatchers.Main) {
                                        MsToast.show("Removed from Continue Watching")
                                    }
                                } catch (e: Exception) {
                                    com.moon.moonstream.util.AppLog.e(
                                        "CW", "remove FAILED: ${e.message}",
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}


/**
 * Watchlist strip under Continue Watching (moon's 2026-12-16).
 * Tap opens Detail; short long-press opens the same style menu:
 * Mark as watched / Remove from Watchlist. Hidden when empty.
 * Adding titles happens from Detail (button placement under
 * discussion with moon — not built yet).
 */
@Composable
private fun WatchlistRow(onOpenDetail: (Long) -> Unit) {
    val context = LocalContext.current
    val db = remember(context) { com.moon.moonstream.index.db.MsDatabase.get(context) }
    val scope = rememberCoroutineScope()
    val items by remember(db) {
        db.watchlistDao().observeWatchlist()
    }.collectAsState(initial = HomeRowsCache.watchlist)
    LaunchedEffect(items) { if (items.isNotEmpty()) HomeRowsCache.watchlist = items }
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(16.dp))
        Text(
            "Watchlist",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = Doto),
            color = MsColors.TextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .elasticRow()
                .horizontalScroll(rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items.forEach { w ->
                key(w.mediaId) {
                    WatchlistPoster(
                        w = w,
                        onOpenDetail = onOpenDetail,
                        onRemove = { item ->
                            scope.launch(Dispatchers.IO) {
                                try {
                                    db.watchlistDao().remove(item.mediaId)
                                    withContext(Dispatchers.Main) {
                                        MsToast.show("Removed from Watchlist")
                                    }
                                } catch (e: Exception) {
                                    com.moon.moonstream.util.AppLog.e(
                                        "WL", "remove FAILED: ${e.message}",
                                    )
                                }
                            }
                        },
                        onMarkWatched = { item ->
                            scope.launch(Dispatchers.IO) {
                                try {
                                    val now = System.currentTimeMillis()
                                    // Whole-entry mark (same as Detail
                                    // dropdown): every file finished,
                                    // resume cleared, stats see the
                                    // finishes via finishedAt.
                                    val files = db.streamDao().listByMedia(item.mediaId)
                                    val existing = db.watchProgressDao()
                                        .getAll()
                                        .filter { it.mediaId == item.mediaId }
                                        .associateBy { it.streamFileId }
                                    files.forEach { f ->
                                        val row = existing[f.id]
                                        if (row != null) {
                                            db.watchProgressDao().updatePosition(
                                                f.id, 0L, row.durationMs, now,
                                            )
                                            db.watchProgressDao().markFinished(f.id, now)
                                        } else {
                                            db.watchProgressDao().upsert(
                                                com.moon.moonstream.index.db.WatchProgressEntity(
                                                    mediaId = item.mediaId,
                                                    streamFileId = f.id,
                                                    title = item.title,
                                                    episodeLabel = if (
                                                        f.season != null && f.episode != null
                                                    ) {
                                                        "S${f.season} E${f.episode}"
                                                    } else null,
                                                    posterUrl = item.posterUrl,
                                                    playedAt = now,
                                                    positionMs = 0L,
                                                    durationMs = 0L,
                                                    finishedAt = now,
                                                ),
                                            )
                                        }
                                    }
                                    db.watchlistDao().remove(item.mediaId)
                                    withContext(Dispatchers.Main) {
                                        MsToast.show("Marked as watched")
                                    }
                                } catch (e: Exception) {
                                    com.moon.moonstream.util.AppLog.e(
                                        "WL", "markWatched FAILED: ${e.message}",
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchlistPoster(
    w: WatchlistItem,
    onOpenDetail: (Long) -> Unit,
    onRemove: (WatchlistItem) -> Unit,
    onMarkWatched: (WatchlistItem) -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.width(150.dp).pressScale()) {
        Box(
            modifier = Modifier
                .width(150.dp)
                .height(225.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MsColors.SurfaceAlt)
                .pointerInput(w.mediaId) {
                    detectTapGestures(
                        onTap = { onOpenDetail(w.mediaId) },
                        onLongPress = { menuOpen = true },
                    )
                },
        ) {
            if (!w.posterUrl.isNullOrBlank()) {
                coil.compose.AsyncImage(
                    model = com.moon.moonstream.util.PosterStyle.displayUrl(
                        w.posterUrl, w.imdbId,
                        com.moon.moonstream.index.scan.ScanPrefs.getPosterStyle(context),
                        com.moon.moonstream.index.scan.ScanPrefs.getPosterTemplate(context),
                    ),
                    contentDescription = w.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        w.title.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = Doto),
                        color = MsColors.TextSecondary,
                    )
                }
            }
        }
        if (menuOpen) {
            IosActionSheet(
                onDismiss = { menuOpen = false },
                title = w.title,
                buttons = listOf(
                    IosSheetButton(
                        label = "Mark as watched",
                        onClick = {
                            menuOpen = false
                            onMarkWatched(w)
                        },
                    ),
                    IosSheetButton(
                        label = "Remove from Watchlist",
                        isDestructive = true,
                        onClick = {
                            menuOpen = false
                            onRemove(w)
                        },
                    ),
                ),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            w.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MsColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(
                w.year?.toString(),
                w.type?.replaceFirstChar { it.uppercase() },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MsColors.Accent.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


// Home scroll survives Detail round-trip (moon 2026-12-18):
// rememberSaveable reset because the screen is recreated by
// hand-rolled navigation, so keep the state in a holder.
private object HomeScrollState {
    val state = androidx.compose.foundation.ScrollState(0)
    var saved = 0
}


// Home rows cached in memory (moon 2026-12-19): rows loading
// one by one changed page height, clamped scroll to top and
// flashed Watchlist first. Cached rows show instantly.
private object HomeRowsCache {
    var recent: List<com.moon.moonstream.index.db.MediaItemEntity> = emptyList()
    var continueWatching: List<com.moon.moonstream.index.db.ContinueWatchingItem> = emptyList()
    var watchlist: List<com.moon.moonstream.index.db.WatchlistItem> = emptyList()
}
