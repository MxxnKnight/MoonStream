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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------
// Splash looks — ROUND 2 (moon's 2026-11-29 verdict: "none of your
// animations look good in front of the current one"). Round 1 was too
// flat next to it, so round 2 reworks all five with the same craft the
// current one has — layered depth, slow drift, a real outro — and adds
// Aurora, a new contender in the current splash's own ambient family.
// Current is untouched, still the control to beat. Each preview loops
// its ~2.4s cycle; the phone shows it once for ~2s, then goes Home.
// Webmock only — nothing goes into the app until he picks.
// ---------------------------------------------------------------------------

/** Which splash design to draw. */
enum class SplashLook(val id: String, val label: String, val blurb: String) {
    MOON_PHASES(
        "phases",
        "Phases",
        "A crescent fills into a full moon over a twinkling starfield — the moon rises and glows as the app connects.",
    ),
    POSTER_WALL(
        "posters",
        "Posters",
        "Your library posters drift past like a filmstrip behind the logo — slow scroll, heavy vignette. Stand-in photos here.",
    ),
    SIGNAL_RINGS(
        "signal",
        "Signal",
        "A radar sweep circles the logo while rings ripple out — the signal finding its way home.",
    ),
    TITLE_CARD(
        "title",
        "Title",
        "Black bars slide in over a drifting nebula, the title letters fade up one by one, then the bars slide away.",
    ),
    MINIMAL(
        "minimal",
        "Minimal",
        "The logo blooms in with a soft glow, a hairline progress line with a travelling light. Nothing else.",
    ),
    AURORA(
        "aurora",
        "Aurora",
        "Northern lights in Moon Blue and violet flowing behind the logo — the current splash's ambient idea, but alive.",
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

/** One twinkling star: position as fractions, size in dp, twinkle phase. */
private data class Star(val x: Float, val y: Float, val size: Float, val phase: Float)

/** A fixed starfield (same stars every loop) with a slow twinkle. */
@Composable
private fun Starfield(p: Float, count: Int = 42, seed: Int = 7, modifier: Modifier = Modifier) {
    val stars = remember(seed) {
        val rnd = Random(seed)
        List(count) {
            Star(
                rnd.nextFloat(),
                rnd.nextFloat(),
                0.8f + rnd.nextFloat() * 1.8f,
                rnd.nextFloat() * 2 * PI.toFloat(),
            )
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        for (s in stars) {
            val tw = 0.25f + 0.75f * (0.5f + 0.5f * sin(p * 4 * PI.toFloat() + s.phase))
            drawCircle(
                Color.White.copy(alpha = tw * 0.9f),
                radius = s.size.dp.toPx(),
                center = Offset(s.x * size.width, s.y * size.height),
            )
        }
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
            SplashLook.AURORA -> AuroraSplash(p)
            SplashLook.CURRENT -> CurrentSplash(p)
        }
    }
}

/**
 * 1 — the moon, done properly: a shaded sphere over a twinkling
 * starfield, rising as it fills from crescent to full.
 */
@Composable
private fun MoonPhasesSplash(p: Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Starfield(p, seed = 7)
        // Halo behind the moon, breathing gently.
        val density = LocalDensity.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = 0.12f + 0.04f * sin(p * 2 * PI.toFloat())),
                        1.0f to Color.Transparent,
                        radius = with(density) { 340.dp.toPx() },
                    ),
                ),
        )
        // The moon rises over the first half of the loop.
        val rise = (1f - ramp(p, 0f, 0.5f)) * 36f
        Column(
            modifier = Modifier.offset(y = rise.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(modifier = Modifier.size(200.dp)) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                // Lit face: a shaded sphere, not a flat disc.
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFFF6FAFF),
                        0.7f to Color(0xFFC9D6EA),
                        1.0f to Color(0xFF93A5C2),
                        center = c + Offset(-r * 0.3f, -r * 0.3f),
                        radius = r * 1.4f,
                    ),
                    radius = r,
                    center = c,
                )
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

/**
 * 2 — the library as a filmstrip: posters drift past behind the logo
 * under a heavy vignette, instead of a static grid.
 */
@Composable
private fun PosterWallSplash(p: Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Scrolling strip (duplicated, so the wrap is seamless: one
        // poster step per loop) clipped to the frame.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .offset(x = (-p * 152).dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                repeat(2) {
                    for (res in wallPosters) {
                        Image(
                            painter = painterResource(res),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(140.dp)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
        // Vignette: dark top and bottom, clearer in the middle.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.82f),
                        0.30f to Color.Black.copy(alpha = 0.25f),
                        0.70f to Color.Black.copy(alpha = 0.25f),
                        1.0f to Color.Black.copy(alpha = 0.82f),
                    ),
                ),
        )
        // Soft glow behind the logo so it lifts off the strip.
        val density = LocalDensity.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = 0.14f),
                        1.0f to Color.Transparent,
                        radius = with(density) { 300.dp.toPx() },
                    ),
                ),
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

/**
 * 3 — a radar sweep circles the logo while rings ripple out: the
 * signal finding its way home.
 */
@Composable
private fun SignalRingsSplash(p: Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = 0.10f),
                        1.0f to Color.Transparent,
                        radius = with(density) { 300.dp.toPx() },
                    ),
                ),
        )
        // Sweep + rings, drawn on one canvas behind the logo.
        Canvas(modifier = Modifier.size(320.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            // Two expanding rings.
            repeat(2) { i ->
                val rp = (p + i * 0.5f) % 1f
                drawCircle(
                    color = MsColors.Accent.copy(alpha = (1f - rp) * 0.5f),
                    radius = (40 + rp * 130).dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
            // Rotating sweep: a bright head with a fading trail.
            val sweepR = 120.dp.toPx()
            val sweepSize = Size(sweepR * 2f, sweepR * 2f)
            val sweepTopLeft = Offset(c.x - sweepR, c.y - sweepR)
            val headAngle = p * 360f - 90f
            drawArc(
                color = MsColors.Accent.copy(alpha = 0.18f),
                startAngle = headAngle - 70f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = sweepTopLeft,
                size = sweepSize,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawArc(
                color = MsColors.Accent.copy(alpha = 0.55f),
                startAngle = headAngle,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = sweepTopLeft,
                size = sweepSize,
                style = Stroke(width = 2.dp.toPx()),
            )
            // Pulsing core under the logo.
            val corePulse = 1f + 0.15f * sin(p * 2 * PI.toFloat())
            drawCircle(
                MsColors.Accent.copy(alpha = 0.20f),
                radius = 14.dp.toPx() * corePulse,
                center = c,
            )
            drawCircle(MsColors.Accent, radius = 5.dp.toPx(), center = c)
        }
        BrandColumn(
            modifier = Modifier.scale(1f + 0.02f * sin(p * 2 * PI.toFloat())),
        )
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            BottomStatus()
        }
    }
}

/**
 * 4 — black bars slide in over a drifting nebula, and the title
 * letters fade up one by one, then the bars slide away.
 */
@Composable
private fun TitleCardSplash(p: Float) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        Starfield(p, count = 36, seed = 21)
        // Two nebula clouds drifting against each other.
        val driftX = sin(p * 2 * PI.toFloat()) * 30f
        val driftY = cos(p * 2 * PI.toFloat()) * 18f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = driftX.dp, y = driftY.dp)
                .background(
                    Brush.radialGradient(
                        0.0f to Color(0xFF3B82F6).copy(alpha = 0.16f),
                        1.0f to Color.Transparent,
                        center = with(density) {
                            Offset(maxWidth.toPx() * 0.30f, maxHeight.toPx() * 0.25f)
                        },
                        radius = with(density) { maxWidth.toPx() * 0.85f },
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = (-driftX).dp, y = (-driftY).dp)
                .background(
                    Brush.radialGradient(
                        0.0f to Color(0xFF8B5CF6).copy(alpha = 0.14f),
                        1.0f to Color.Transparent,
                        center = with(density) {
                            Offset(maxWidth.toPx() * 0.72f, maxHeight.toPx() * 0.70f)
                        },
                        radius = with(density) { maxWidth.toPx() * 0.85f },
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
        // The title, one letter at a time, fading up out of the dark.
        val titleOut = 1f - ramp(p, 0.85f, 1f)
        Row(
            modifier = Modifier.alpha(titleOut),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            "MoonStream".forEachIndexed { i, letter ->
                val a = ramp(p, 0.15f + i * 0.02f, 0.30f + i * 0.02f)
                Text(
                    letter.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .alpha(a)
                        .offset(y = ((1f - a) * 14).dp),
                )
            }
        }
    }
}

/**
 * 5 — premium minimal: the logo blooms in with a soft glow, and the
 * hairline progress line carries a travelling light.
 */
@Composable
private fun MinimalSplash(p: Float) {
    // Whole thing fades in fast, holds, then dissolves at the end.
    val contentAlpha = ramp(p, 0f, 0.12f) * (1f - ramp(p, 0.92f, 1f))
    val logoScale = 0.92f + 0.08f * ramp(p, 0f, 0.3f)
    val logoAlpha = ramp(p, 0f, 0.2f)
    val wordAlpha = ramp(p, 0.25f, 0.45f)
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(contentAlpha),
        contentAlignment = Alignment.Center,
    ) {
        // Glow blooms mid-loop, then settles.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to MsColors.GlowLight.copy(alpha = 0.05f + 0.10f * sin(p * PI.toFloat())),
                        1.0f to Color.Transparent,
                        radius = with(density) { 300.dp.toPx() },
                    ),
                ),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(Res.drawable.logo_moon_blue),
                contentDescription = "MoonStream",
                modifier = Modifier
                    .size(168.dp)
                    .scale(logoScale)
                    .alpha(logoAlpha),
            )
            Spacer(Modifier.height(24.dp))
            Text(
                "MoonStream",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.alpha(wordAlpha),
            )
            Spacer(Modifier.height(28.dp))
            // Hairline line with a travelling light at its head.
            Box(modifier = Modifier.width(180.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Color.White.copy(alpha = 0.12f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(p)
                        .height(2.dp)
                        .background(MsColors.Accent),
                )
                Box(
                    modifier = Modifier.offset(x = (p * 180f - 7f).dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MsColors.Accent.copy(alpha = 0.25f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MsColors.Accent),
                    )
                }
            }
        }
    }
}

/**
 * 6 — NEW: northern lights in Moon Blue and violet, flowing behind
 * the logo. The current splash's ambient idea, but alive.
 */
@Composable
private fun AuroraSplash(p: Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val glowR = with(density) { 260.dp.toPx() }
        // Three light masses drifting against each other, heavily
        // blurred so they read as sky, not shapes.
        Box(
            modifier = Modifier
                .size(480.dp)
                .align(Alignment.TopStart)
                .offset(
                    x = (sin(p * 2 * PI.toFloat()) * 50).dp,
                    y = (cos(p * 2 * PI.toFloat()) * 30).dp,
                )
                .blur(70.dp)
                .background(
                    Brush.radialGradient(
                        0.0f to Color(0xFF3B82F6).copy(alpha = 0.38f),
                        1.0f to Color.Transparent,
                        radius = glowR,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .size(480.dp)
                .align(Alignment.BottomEnd)
                .offset(
                    x = (cos(p * 2 * PI.toFloat()) * 50).dp,
                    y = (sin(p * 2 * PI.toFloat()) * 30).dp,
                )
                .blur(70.dp)
                .background(
                    Brush.radialGradient(
                        0.0f to Color(0xFF8B5CF6).copy(alpha = 0.34f),
                        1.0f to Color.Transparent,
                        radius = glowR,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .size(420.dp)
                .align(Alignment.Center)
                .offset(x = (sin(p * PI.toFloat()) * 30).dp)
                .scale(1f + 0.08f * sin(p * PI.toFloat()))
                .blur(70.dp)
                .background(
                    Brush.radialGradient(
                        0.0f to Color(0xFF22D3EE).copy(alpha = 0.26f),
                        1.0f to Color.Transparent,
                        radius = glowR,
                    ),
                ),
        )
        BrandColumn()
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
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

/**
 * 7 — the splash as it is today, ported from the app's SplashScreen.kt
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
