package com.moon.webmock.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moon.webmock.generated.resources.Res
import com.moon.webmock.generated.resources.logo_moon_blue
import com.moon.webmock.generated.resources.poster_wall_1
import com.moon.webmock.generated.resources.poster_wall_2
import com.moon.webmock.generated.resources.poster_wall_3
import com.moon.webmock.generated.resources.poster_wall_4
import com.moon.webmock.generated.resources.poster_wall_5
import com.moon.webmock.generated.resources.poster_wall_6
import com.moon.webmock.generated.resources.poster_wall_7
import com.moon.webmock.generated.resources.poster_wall_8
import com.moon.webmock.theme.MsColors
import org.jetbrains.compose.resources.painterResource
import kotlin.math.PI
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Splash looks (moon's 2026-11-29): six full splash DESIGNS to pick from,
// each running on a ~2.4s loop so he can watch it replay — the phone
// shows the splash once for ~2s, then goes Home. Webmock only — nothing
// goes into the app until he picks.
// - Phases: a crescent fills into a full moon as the app connects; the
//   moon itself is the loader, no spinner.
// - Posters: the library as a blurred poster wall behind the logo. The
//   photos here are stand-ins (picsum seeds) — the real one uses his
//   library posters.
// - Signal: blue rings ripple out from the logo like a broadcast signal.
// - Title: black bars slide in, the logo fades up like a film title,
//   then the bars slide away.
// - Minimal: just the logo, bigger, with a hairline progress line.
// - Current: the splash he has today, exactly as it is — a control, so
//   the new ones can be judged against it. Correction to the pitch:
//   the current splash already follows the accent, so under Moon Blue
//   its glows are blue, not gold (the "gold" in the code comments is
//   stale from the original NoxMedia design). There is no gold to swap.
// ---------------------------------------------------------------------------

/** Which splash design to draw. */
enum class SplashLook(val id: String, val label: String, val blurb: String) {
    MOON_PHASES(
        "phases",
        "Phases",
        "A crescent fills into a full moon as the app connects — the moon itself is the loader.",
    ),
    POSTER_WALL(
        "posters",
        "Posters",
        "Your library posters as a blurred wall behind the logo. Stand-in photos here — the real one uses your library.",
    ),
    SIGNAL_RINGS(
        "signal",
        "Signal",
        "Blue rings ripple out from the logo like a broadcast signal while it connects.",
    ),
    TITLE_CARD(
        "title",
        "Title",
        "Black bars slide in, the logo fades up like a film title, then the bars slide away.",
    ),
    MINIMAL(
        "minimal",
        "Minimal",
        "Just the logo, bigger, with a hairline progress line. Nothing else.",
    ),
    /** The splash as it is today — the baseline for comparison. */
    CURRENT(
        "current",
        "Current",
        "The splash you have today, exactly as it is — blue glows under Moon Blue, sonar loader.",
    ),
}

object SplashLooks {
    val current = SplashLook.CURRENT
    val all = SplashLook.entries
}

/** 0 -> 1 across p in [from, to], clamped. */
private fun ramp(p: Float, from: Float, to: Float): Float =
    ((p - from) / (to - from)).coerceIn(0f, 1f)

/** The real splash's logo + wordmark, as the phone shows them. */
@Composable
private fun BrandColumn(logoSize: Int = 132, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(Res.drawable.logo_moon_blue),
            contentDescription = "MoonStream",
            modifier = Modifier.size(logoSize.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "MoonStream",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

/** The real splash's status line. */
@Composable
private fun ConnectingLabel() {
    Text(
        "CONNECTING TO TELEGRAM",
        color = MsColors.TextSecondary,
        fontSize = 10.sp,
        letterSpacing = 2.5.sp,
        fontWeight = FontWeight.Normal,
    )
}

/** Bottom block: status label, 54dp above the bottom edge, like the phone. */
@Composable
private fun BottomStatus(content: @Composable () -> Unit = { ConnectingLabel() }) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
        Spacer(Modifier.height(54.dp))
    }
}

/**
 * Host: one 2.4s loop drives every variant, so each preview replays by
 * itself. The phone shows it once for ~2s, then goes Home.
 */
@Composable
fun SplashScreen(look: SplashLook) {
    val infinite = rememberInfiniteTransition(label = "splash-cycle")
    val p by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "p",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        when (look) {
            SplashLook.MOON_PHASES -> MoonPhasesSplash(p)
            SplashLook.POSTER_WALL -> PosterWallSplash(p)
            SplashLook.SIGNAL_RINGS -> SignalRingsSplash(p)
            SplashLook.TITLE_CARD -> TitleCardSplash(p)
            SplashLook.MINIMAL -> MinimalSplash(p)
            SplashLook.CURRENT -> CurrentSplash(p)
        }
    }
}

/** 1 — a crescent fills into a full moon; the moon IS the loader. */
@Composable
private fun MoonPhasesSplash(p: Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Soft blue glow behind the moon, gently pulsing.
        val density = LocalDensity.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = 0.10f + 0.04f * sin(p * 2 * PI.toFloat())),
                        1.0f to Color.Transparent,
                        radius = with(density) { 320.dp.toPx() },
                    ),
                ),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(modifier = Modifier.size(180.dp)) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                // Lit face.
                drawCircle(Color(0xFFE9F1FF), radius = r, center = c)
                // The shadow sliding across: p=0 covers the moon (new
                // moon), p=1 is clear of it (full moon).
                drawCircle(Color.Black, radius = r, center = c + Offset(p * 2f * r, 0f))
                // The dark side, faintly visible throughout, plus a
                // thin outline so the disc reads even at new moon.
                drawCircle(Color.White.copy(alpha = 0.06f), radius = r, center = c)
                drawCircle(
                    Color.White.copy(alpha = 0.25f),
                    radius = r,
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "MoonStream",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            BottomStatus()
        }
    }
}

/** Stand-in posters for the wall (the real one uses the library). */
private val wallPosters = listOf(
    Res.drawable.poster_wall_1,
    Res.drawable.poster_wall_2,
    Res.drawable.poster_wall_3,
    Res.drawable.poster_wall_4,
    Res.drawable.poster_wall_5,
    Res.drawable.poster_wall_6,
    Res.drawable.poster_wall_7,
    Res.drawable.poster_wall_8,
)

/** 2 — the library as a blurred poster wall behind the logo. */
@Composable
private fun PosterWallSplash(p: Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Mosaic, scaled past the edges so no gaps show, then blurred.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(1.15f)
                .blur(28.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                repeat(5) { row ->
                    Row(modifier = Modifier.weight(1f)) {
                        repeat(4) { col ->
                            Image(
                                painter = painterResource(wallPosters[(row * 2 + col) % wallPosters.size]),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
        // Dark overlay so the logo stays readable over the wall.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f)),
        )
        BrandColumn()
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Thin progress line under the logo.
                Box(
                    modifier = Modifier
                        .width(200.dp)
                        .height(2.dp)
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(p)
                            .background(MsColors.Accent),
                    )
                }
                Spacer(Modifier.height(14.dp))
                BottomStatus()
            }
        }
    }
}

/** 3 — blue rings ripple out from the logo like a broadcast signal. */
@Composable
private fun SignalRingsSplash(p: Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = 0.12f),
                        1.0f to Color.Transparent,
                        radius = with(density) { 300.dp.toPx() },
                    ),
                ),
        )
        // Three rings, staggered, expanding out from the logo.
        repeat(3) { i ->
            val rp = (p + i / 3f) % 1f
            Box(
                Modifier
                    .size((60 + rp * 300).dp)
                    .alpha((1f - rp) * 0.55f)
                    .border(
                        1.5.dp,
                        MsColors.Accent.copy(alpha = 0.35f + 0.45f * (1f - rp)),
                        CircleShape,
                    ),
            )
        }
        BrandColumn(
            modifier = Modifier.scale(1f + 0.02f * sin(p * 2 * PI.toFloat())),
        )
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            BottomStatus()
        }
    }
}

/** 4 — black bars slide in, the logo fades up like a film title. */
@Composable
private fun TitleCardSplash(p: Float) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        // Dim field, so the black bars read against it.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = 0.10f),
                        1.0f to Color.Transparent,
                        radius = with(density) { maxWidth.toPx() * 0.9f },
                    ),
                ),
        )
        // Bars: in over the first 15%, out over the last 18%.
        val barFrac = ramp(p, 0f, 0.15f) * (1f - ramp(p, 0.82f, 1f))
        val barH = maxHeight * 0.12f * barFrac
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(barH)
                .background(Color.Black),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(barH)
                .background(Color.Black),
        )
        // Title fades up between the bars, then out with them.
        val titleAlpha = ramp(p, 0.12f, 0.30f) * (1f - ramp(p, 0.85f, 1f))
        BrandColumn(modifier = Modifier.alpha(titleAlpha))
    }
}

/** 5 — just the logo, bigger, with a hairline progress line. */
@Composable
private fun MinimalSplash(p: Float) {
    // Whole thing fades in fast, holds, then dissolves at the end.
    val contentAlpha = ramp(p, 0f, 0.12f) * (1f - ramp(p, 0.92f, 1f))
    val contentScale = 0.94f + 0.06f * ramp(p, 0f, 0.25f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .alpha(contentAlpha)
            .scale(contentScale),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Image(
            painter = painterResource(Res.drawable.logo_moon_blue),
            contentDescription = "MoonStream",
            modifier = Modifier.size(168.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            "MoonStream",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Spacer(Modifier.height(28.dp))
        // Hairline progress line.
        Box(
            modifier = Modifier
                .width(180.dp)
                .height(2.dp)
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(p)
                    .background(MsColors.Accent),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * 6 — the splash as it is today, ported from the app's SplashScreen.kt
 * (two drifting glows, sheen sweep, breathing logo, sonar loader,
 * zoom-and-fade outro), driven by the loop progress instead of its own
 * timers. The glows read MsColors, so they are blue under Moon Blue.
 */
@Composable
private fun CurrentSplash(p: Float) {
    // Entrance + outro, as on the phone (500ms in, 420ms out of 2s).
    val entranceAlpha = ramp(p, 0f, 0.25f)
    val entranceScale = 0.86f + 0.14f * ramp(p, 0f, 0.28f)
    val outroAlpha = 1f - ramp(p, 0.85f, 1f)
    val outroScale = 1f + 0.08f * ramp(p, 0.85f, 1f)
    val breathe = 1f + 0.03f * sin(p * PI.toFloat())
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .alpha(entranceAlpha * outroAlpha)
            .scale(entranceScale * outroScale),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        // Two glows cross-fade out of phase — the light seems to drift.
        val phase = p * 2 * PI.toFloat()
        val glowA = 0.05f + 0.05f * (0.5f + 0.5f * sin(phase))
        val glowB = 0.05f + 0.05f * (0.5f + 0.5f * sin(phase + PI.toFloat()))
        val glowCenterA = with(density) {
            Offset(maxWidth.toPx() * 0.72f, maxHeight.toPx() * 0.30f)
        }
        val glowCenterB = with(density) {
            Offset(maxWidth.toPx() * 0.28f, maxHeight.toPx() * 0.62f)
        }
        val glowRadius = with(density) { maxWidth.toPx() * 0.95f }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = glowA),
                        0.6f to MsColors.GlowDeep.copy(alpha = glowA * 0.5f),
                        1.0f to Color.Transparent,
                        center = glowCenterA,
                        radius = glowRadius,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = glowB),
                        0.6f to MsColors.GlowDeep.copy(alpha = glowB * 0.5f),
                        1.0f to Color.Transparent,
                        center = glowCenterB,
                        radius = glowRadius,
                    ),
                ),
        )
        // Diagonal sheen sweep.
        val sheenStart = with(density) { Offset(maxWidth.toPx(), 0f) }
        val sheenEnd = with(density) { Offset(0f, maxHeight.toPx()) }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        (p - 0.12f).coerceIn(0f, 1f) to Color.Transparent,
                        p.coerceIn(0.001f, 0.999f) to MsColors.GlowLight.copy(alpha = 0.07f),
                        (p + 0.12f).coerceIn(0f, 1f) to Color.Transparent,
                        start = sheenStart,
                        end = sheenEnd,
                    ),
                ),
        )
        // Breathing logo + wordmark.
        BrandColumn(modifier = Modifier.scale(breathe))
        // Bottom: sonar loader + status.
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    repeat(2) { i ->
                        val rp = (p * 2f + i * 0.5f) % 1f
                        Box(
                            Modifier
                                .size((28 + rp * 44).dp)
                                .alpha((1f - rp) * 0.55f)
                                .border(
                                    1.5.dp,
                                    MsColors.GlowLight.copy(alpha = 0.35f + 0.45f * (1f - rp)),
                                    CircleShape,
                                ),
                        )
                    }
                    val coreScale = 1f + 0.18f * sin(p * 4 * PI.toFloat())
                    Box(
                        Modifier
                            .size(10.dp)
                            .scale(coreScale)
                            .clip(CircleShape)
                            .background(MsColors.GlowLight),
                    )
                }
                Spacer(Modifier.height(14.dp))
                BottomStatus()
            }
        }
    }
}
