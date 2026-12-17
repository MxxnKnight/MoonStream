package com.moon.moonstream.ui.screens

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import coil.compose.AsyncImage
import com.moon.moonstream.cache.StorageJanitor
import com.moon.moonstream.cache.TdStreamCache
import com.moon.moonstream.server.ServedFiles
import com.moon.moonstream.index.db.MsDatabase
import com.moon.moonstream.index.db.StreamFileEntity
import com.moon.moonstream.backend.BackendProvider
import com.moon.moonstream.ui.components.BareIconButton
import com.moon.moonstream.ui.components.IosSpinner
import com.moon.moonstream.ui.components.LimePillButton
import com.moon.moonstream.ui.components.MsOutlinePill
import com.moon.moonstream.ui.components.MsSlider
import com.moon.moonstream.ui.components.MsToast
import com.moon.moonstream.ui.components.SubtitleFolderBrowser
import com.moon.moonstream.ui.components.SubtitleBrowserEntry
import com.moon.moonstream.ui.components.SubtitleBrowserRoot
import com.moon.moonstream.ui.components.SubtitleZipPicker
import com.moon.moonstream.ui.components.ZipSubtitleEntry
import com.moon.moonstream.ui.player.LocalSubUri
import com.moon.moonstream.ui.player.MsDataSourceFactory
import com.moon.moonstream.ui.player.PlayerUrls
import com.moon.moonstream.ui.player.SubDelayPrefs
import com.moon.moonstream.ui.player.SubtitleCues
import com.moon.moonstream.ui.player.TrackLangPrefs
import com.moon.moonstream.ui.player.VideoTrimmer
import com.moon.moonstream.ui.player.TdDataSource
import com.moon.moonstream.ui.player.TdStreamUri
import com.moon.moonstream.ui.player.TdSubUri
import com.moon.moonstream.ui.state.LanguagePrefs
import com.moon.moonstream.R
import com.moon.moonstream.ui.theme.AnekMalayalam
import com.moon.moonstream.ui.theme.BalooChettan
import com.moon.moonstream.ui.theme.NotoSerif
import com.moon.moonstream.ui.theme.NunitoSans
import com.moon.moonstream.ui.theme.Gayathri
import com.moon.moonstream.ui.theme.Inter
import com.moon.moonstream.ui.theme.Manjari
import com.moon.moonstream.ui.theme.PtSans
import com.moon.moonstream.ui.theme.Ubuntu
import com.moon.moonstream.ui.theme.NotoSansMalayalam
import com.moon.moonstream.ui.theme.RobotoCondensed
import com.moon.moonstream.ui.theme.Roboto
import com.moon.moonstream.ui.theme.MsColors
import com.moon.moonstream.index.StremioIds
import com.moon.moonstream.index.match.MetadataMatcher
import com.moon.moonstream.index.parse.normalizeTitle
import com.moon.moonstream.index.parse.SplitFiles
import com.moon.moonstream.index.scan.ScanPrefs
import com.moon.moonstream.util.AnimeSkip
import com.moon.moonstream.util.AppLog
import com.moon.moonstream.util.AniSkip
import com.moon.moonstream.util.IntroDb
import com.moon.moonstream.util.SkipDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Max gap between the first two taps of a tap-seek (moon's 2026-11-16:
 * the stock ~300ms window was too tight for relaxed double-taps). */
private const val DOUBLE_TAP_WINDOW_MS = 650L
/** Max gap between extra taps while continuous tap-seeking stays active. */
private const val CONTINUOUS_TAP_WINDOW_MS = 800L

/** Which bottom sheet is open in the player. */
private enum class PlayerSheet { SUBS, AUDIO, PLAYLIST, EPISODES, SUBLINES, FILTERS }

private val VIDEO_FILTER_NAMES = listOf(
    "None", "Natural", "Vivid", "Cinematic", "Anime", "Clean",
)

/**
 * Lightweight post-processing presets (moon's 2026-12-11): Media3 GPU
 * effects after hardware decoding, no libmpv and no software decoding.
 * Strength scales every adjustment, so 0% is effectively None.
 */
@OptIn(UnstableApi::class)
private fun videoFilterEffects(preset: Int, strengthPercent: Int): List<Effect> {
    val s = strengthPercent.coerceIn(0, 100) / 100f
    if (preset == 0 || s <= 0f) return emptyList()
    val values = when (preset) {
        1 -> listOf(0.16f, 0.18f, 0.01f, 1.01f, 1.00f, 1.01f)
        2 -> listOf(0.32f, 0.65f, 0.03f, 1.04f, 1.00f, 1.06f)
        3 -> listOf(0.38f, -0.28f, -0.03f, 1.10f, 1.00f, 0.88f)
        4 -> listOf(0.30f, 0.80f, 0.05f, 1.02f, 1.00f, 1.08f)
        else -> listOf(0.12f, 0.25f, 0.08f, 0.98f, 1.00f, 1.04f)
    }
    return listOf(
        Contrast(values[0] * s),
        HslAdjustment.Builder()
            // Media3 HSL adjustments use -100..100, not -1..1. The
            // original 0.65 saturation value was therefore almost no
            // change at all on device.
            .adjustSaturation(values[1] * 100f * s)
            .adjustLightness(values[2] * 100f * s)
            .build(),
        RgbAdjustment.Builder()
            .setRedScale(1f + (values[3] - 1f) * s)
            .setGreenScale(1f + (values[4] - 1f) * s)
            .setBlueScale(1f + (values[5] - 1f) * s)
            .build(),
    )
}

/** One selectable track row. */
private data class TrackOpt(val group: TrackGroup, val index: Int, val label: String)

/** One skippable segment (intro, ending/outro, recap, preview) — the single
 * Skip button shows the label of whichever segment the playhead is inside. */
private data class SkipSegment(val startMs: Long, val endMs: Long, val label: String)

/** Seekbar marker color for a skip segment (2026-11-14 redesign): intro
 * amber, ending/outro violet, recap light blue, preview light green. */
private fun skipSegmentColor(label: String): Color = when {
    label.contains("Intro") -> Color(0xFFFFAA33)
    label.contains("Ending") || label.contains("Outro") -> Color(0xFFB388FF)
    label.contains("Recap") -> Color(0xFF4FC3F7)
    else -> Color(0xFF81C784)
}

/** Brightness/volume gesture HUD state. */
private sealed class GestureHud(val fraction: Float) {
    class Brightness(f: Float) : GestureHud(f)
    class Volume(f: Float) : GestureHud(f)
}

/** One episode = all its stream files (moon's playlist model 2026-11-02). */
private data class EpisodeGroup(
    val season: Int?,
    val episode: Int?,
    val files: List<StreamFileEntity>,
) {
    fun label(): String =
        if (season != null && episode != null) {
            val first = files.firstOrNull()
            val end = first?.episodeEnd
            "S$season E$episode" + (if (end != null && end != episode) "-$end" else "")
        } else {
            files.firstOrNull()?.fileName?.substringBeforeLast('.')?.take(40) ?: "Streams"
        }
}

/**
 * In-app video player (Phase 6).
 * moon's rules: landscape + true fullscreen, no PiP ever.
 * Streams from MoonStream's localhost HTTP server via plain MediaItem.fromUri().
 */
/**
 * Audio renderers for the in-app player.
 *
 * moon's phone has no hardware decoder for Dolby/DTS, so ExoPlayer's
 * MediaCodec path dies with DECODER_INIT_FAILED on EAC3 files. The bundled
 * tiny FFmpeg (docs/FFMPEG.md) decodes exactly eac3, ac3, dca and truehd;
 * nothing else was compiled into it, so every other codec (AAC, Opus, MP3…)
 * keeps using the hardware path and its battery saving.
 *
 * PREFER is safe because FfmpegAudioRenderer only claims a format when the
 * .so really has that decoder — for AAC it declines and MediaCodec wins.
 * If the .so is missing we fall back to hardware-only instead of crashing.
 */
@OptIn(UnstableApi::class)
private fun buildRenderersFactory(context: android.content.Context): DefaultRenderersFactory {
    val ffmpegAvailable = try {
        FfmpegLibrary.isAvailable()
    } catch (t: Throwable) {
        AppLog.w("PLAYER", "FFmpeg extension failed to load: ${t.message}")
        false
    }
    if (ffmpegAvailable) {
        AppLog.i(
            "PLAYER",
            "FFmpeg audio decoders ready (${FfmpegLibrary.getVersion()}) — " +
                "eac3/ac3/dca/truehd in software",
        )
    } else {
        // Diagnostic: why did FFmpeg fail to load? (moon's bug 2026-11-04)
        try {
            System.loadLibrary("ffmpegJNI")
            AppLog.w("PLAYER", "FFmpeg .so loads manually but FfmpegLibrary.isAvailable() is false — version check failed")
        } catch (e: UnsatisfiedLinkError) {
            AppLog.e("PLAYER", "FFmpeg .so load failed: ${e.message}")
        } catch (e: Exception) {
            AppLog.e("PLAYER", "FFmpeg load error: ${e.message}")
        }
        AppLog.w("PLAYER", "FFmpeg extension not available — hardware decoders only")
    }
    return DefaultRenderersFactory(context)
        .setExtensionRendererMode(
            if (ffmpegAvailable) DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            else DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF,
        )
        // Low-end pass (moon's 2026-11-09): cheap Android boxes and old phones
        // often advertise a decoder that then fails on the first frame. With
        // fallback on, Media3 quietly moves to the next decoder for that
        // track instead of showing a playback error.
        .setEnableDecoderFallback(true)
}

/**
 * App-lifetime scope for player-close cleanup (moon's 2026-11-20):
 * the close deletes used to launch in the screen's
 * rememberCoroutineScope, which dies with the screen — the network
 * deletes were cancelled before they finished, so watched files were
 * never deleted. This scope outlives the player, so the position save,
 * the Telegram deletes, the chunk sweep and the janitor run all
 * complete. Only the two onDispose launches use it; everything during
 * playback still uses the screen scope and dies with the screen.
 */
private val playerCloseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    videoUri: Uri,
    title: String,
    mediaTitle: String = title,
    mediaId: Long = 0L,
    streamFileId: Long = 0L,
    onClose: () -> Unit,
    onSwitchPlayer: (
        videoUrl: String, title: String, mediaTitle: String,
        mediaId: Long, streamFileId: Long,
    ) -> Unit = { _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val db = remember { MsDatabase.get(context) }
    val ioScope = rememberCoroutineScope()

    // System back gesture/button closes the player (moon's bug 2026-11-04:
    // only the in-player back button worked).
    BackHandler(onBack = onClose)

    // Track if we're switching episodes (not closing) to avoid portrait flicker.
    var isSwitching by remember { mutableStateOf(false) }

    // Scrub preview (moon's 2026-11-07): while the finger drags the
    // seekbar, this holds the exact target time. The player seeks only
    // once, when the finger lifts — live-seeking on every move
    // re-buffered the stream each time, so the player could only land
    // on a few coarse points and precise seeking was impossible.
    var scrubMs by remember { mutableStateOf<Long?>(null) }

    fun hideSystemBars() {
        val window = activity?.window ?: return
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.hide(WindowInsetsCompat.Type.systemBars())
        insets.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    // moon's rule: video plays in landscape + true fullscreen (like video players).
    // Orientation: landscape while playing. Keyed on streamFileId so it
    // re-applies when switching episodes (moon's bug 2026-11-02: Next
    // episode opened in portrait). On dispose, restore portrait ONLY if not
    // switching episodes (moon's bug 2026-11-04: Next caused portrait).
    // Orientation: landscape while playing. Keyed on streamFileId so it
    // re-applies when switching episodes (moon's bug 2026-11-02: Next
    // episode opened in portrait). On dispose, restore portrait ONLY if not
    // switching episodes — otherwise the old player's dispose fires after the
    // new player's landscape, leaving it stuck in portrait (moon's bug 2026-11-04).
    DisposableEffect(streamFileId) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        // Keep the screen on while the player is open (moon's 2026-11-21):
        // without this the system screen timeout dims the display and then
        // turns it off mid-movie — the "brightness lowers by itself" and
        // the "screen turns off, have to unlock again" were the same bug.
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insets = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        hideSystemBars()
        onDispose {
            if (!isSwitching) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insets?.show(WindowInsetsCompat.Type.systemBars())
            // Restore system brightness when leaving the player (gestures
            // override it while playing). Skipped on an episode switch:
            // the new episode re-enters this effect immediately, and the
            // brightness the user set should carry over, not jump back
            // to system brightness every episode (moon's 2026-11-21).
            if (!isSwitching) {
                try {
                    activity?.window?.attributes?.let { lp ->
                        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        activity?.window?.attributes = lp
                    }
                } catch (e: Exception) { /* never break close */ }
            }
        }
    }

    // Build the ExoPlayer instance (media item is set by the load effect below,
    // so subtitle changes / delay can rebuild it while preserving position).
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    // Video surface (moon's 2026-11-15): the surface must NOT be created
    // while the window is still portrait — a surface born in portrait
    // keeps its portrait size through the rotation and shows the video
    // as a narrow center strip until playback starts. Wait for landscape
    // (or 1.5s, in case the rotation never lands) before creating it.
    val configuration = LocalConfiguration.current
    var surfaceReady by remember { mutableStateOf(false) }
    LaunchedEffect(configuration.orientation) {
        if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            surfaceReady = true
        }
    }
    LaunchedEffect(Unit) {
        delay(1500)
        surfaceReady = true
    }
    // tdfile:// streams come straight from Telegram through our own
    // DataSource (no addon server needed); http/file URIs still work through
    // Media3's defaults. See ui/player/TdDataSource.kt.
    //
    // Player buffer (Settings → "Player buffer (seconds)", 2026-11-09).
    // Media3's defaults when nothing is configured: 50 s kept ahead, 2.5 s
    // needed to start, 5 s needed to resume after a stall, 64 MB allocator.
    // This setting moves the 50 s figure only — the start/resume thresholds
    // stay small so the first frame still appears quickly. Read once here:
    // each AppScreen.Player builds a fresh player, so a change applies to
    // the next video opened.
    val playerBufferS = remember {
        com.moon.moonstream.ui.state.AppUiState.playerBufferS.coerceIn(10, 300)
    }
    val player = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                playerBufferS * 1000,
                playerBufferS * 1000,
                1_500,
                3_000,
            )
            // Back buffer (moon's 2026-11-16: a -10s rewind buffered ~3s).
            // ExoPlayer otherwise keeps nothing it already played, so every
            // rewind re-reads — and the disk window behind the playhead
            // (10 MB) often doesn't reach the keyframe before the target,
            // forcing a re-download. 15 s kept in RAM + back to the
            // keyframe before it, so -10s taps replay instantly without
            // touching disk or network. ~15-30 MB RAM at typical bitrates.
            .setBackBuffer(15_000, true)
            .build()
        ExoPlayer.Builder(context, buildRenderersFactory(context))
            .setMediaSourceFactory(DefaultMediaSourceFactory(MsDataSourceFactory(context)))
            .setLoadControl(loadControl)
            .build().apply {
                // Never autoplay before the load effect below decides (resume check).
                playWhenReady = false
            }
    }

    // Subtitle delay (moon's pick 2026-11-02): per-entry ms, server shifts
    // SRT/VTT cue timestamps via ?delayMs=.
    var delayMs by remember { mutableLongStateOf(SubDelayPrefs.get(context, mediaId)) }

    // Subtitle appearance (moon's pick 2026-11-02): all in the player.
    var subTextSize by remember {
        mutableFloatStateOf(SubDelayPrefs.getTextSize(context, mediaId))
    }
    var subStrokeOn by remember {
        mutableStateOf(SubDelayPrefs.getStrokeOn(context, mediaId))
    }
    var subTextColor by remember {
        mutableIntStateOf(SubDelayPrefs.getTextColor(context, mediaId))
    }
    var subStrokeColor by remember {
        mutableIntStateOf(SubDelayPrefs.getStrokeColor(context, mediaId))
    }
    var subPosition by remember {
        mutableFloatStateOf(SubDelayPrefs.getPosition(context, mediaId))
    }
    // Subtitle typeface (moon's 2026-11-18): GLOBAL, not per-title.
    var subFont by remember { mutableStateOf(SubDelayPrefs.getFont(context)) }
    var subFontBold by remember {
        mutableStateOf(SubDelayPrefs.getFontBold(context))
    }
    var subLetterSpacing by remember {
        mutableFloatStateOf(SubDelayPrefs.getLetterSpacing(context))
    }
    var subLineSpacing by remember {
        mutableFloatStateOf(SubDelayPrefs.getLineSpacing(context))
    }
    var subStrokeWidth by remember {
        mutableFloatStateOf(SubDelayPrefs.getStrokeWidth(context))
    }
    val subSpacingActive = kotlin.math.abs(subLetterSpacing) > 0.001f ||
        kotlin.math.abs(subLineSpacing - 1f) > 0.001f ||
        (subStrokeOn && kotlin.math.abs(subStrokeWidth - 0.14f) > 0.001f)
    var currentCueText by remember { mutableStateOf("") }
    var hasBitmapCue by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        fun updateCues(group: CueGroup) {
            hasBitmapCue = group.cues.any { it.bitmap != null }
            currentCueText = group.cues.mapNotNull { it.text?.toString() }
                .filter { it.isNotBlank() }
                .joinToString("\n")
        }
        updateCues(player.currentCues)
        val listener = object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) = updateCues(cueGroup)
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    // Loaded once per font/weight pick — getFont reads the file each call.
    val subTypeface = remember(subFont, subFontBold) {
        val loaded = subtitleTypefaceRes(subFont, subFontBold)?.let { res ->
            try {
                ResourcesCompat.getFont(context, res)
            } catch (e: Exception) {
                null
            }
        }
        loaded ?: if (subFontBold) {
            android.graphics.Typeface.DEFAULT_BOLD
        } else {
            android.graphics.Typeface.DEFAULT
        }
    }

    /** Push the appearance prefs into the player's SubtitleView. */
    fun applySubtitleStyle() {
        val sv: SubtitleView = try {
            playerViewRef?.subtitleView ?: return
        } catch (e: Exception) {
            return
        }
        val edge = if (subStrokeOn) CaptionStyleCompat.EDGE_TYPE_OUTLINE
        else CaptionStyleCompat.EDGE_TYPE_NONE
        sv.setStyle(
            CaptionStyleCompat(
                subTextColor, android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT, edge, subStrokeColor, subTypeface,
            )
        )
        sv.setFractionalTextSize(subTextSize)
        // Vertical position: bottom-padding fraction (moon's pick 2026-11-02 —
        // keeps subtitles visible when the video is zoomed).
        sv.setBottomPaddingFraction(subPosition)
        // Media3 CaptionStyleCompat has no letter/line spacing. When
        // either spacing is non-default, the Compose overlay below
        // renders text cues with real spacing and the built-in view
        // hides. Bitmap cues (PGS) always stay on the built-in view.
        sv.visibility = if (subSpacingActive && !hasBitmapCue) {
            android.view.View.INVISIBLE
        } else {
            android.view.View.VISIBLE
        }
    }

    // Re-apply when the view arrives or any appearance pref changes.
    LaunchedEffect(
        playerViewRef, subTextSize, subStrokeOn, subTextColor, subStrokeColor,
        subPosition, subFont, subFontBold, subLetterSpacing, subLineSpacing,
        subStrokeWidth,
        hasBitmapCue
    ) {
        applySubtitleStyle()
    }

    // Brightness/volume gestures (video-player style): left half = brightness,
    // right half = volume. A small HUD shows while adjusting.
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }
    // Float accumulator for smooth volume gestures (see fix below).
    var volumeFloat by remember {
        mutableStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) /
                maxVolume.coerceAtLeast(1).toFloat()
        )
    }
    var brightness by remember {
        val saved = LanguagePrefs.playerBrightness(context)
        val cur = try {
            activity?.window?.attributes?.screenBrightness ?: -1f
        } catch (e: Exception) {
            -1f
        }
        mutableFloatStateOf(saved ?: if (cur >= 0f) cur else 0.5f)
    }
    var gestureHud by remember { mutableStateOf<GestureHud?>(null) }

    fun setBrightness(v: Float) {
        // Floor is 0 (moon's fix 2026-11-12): the old 0.05 floor stopped
        // the swipe at 5%. 0 is the dimmest the hardware goes — the
        // screen stays on, just very dark, and a swipe up brings it back.
        brightness = v.coerceIn(0f, 1f)
        LanguagePrefs.setPlayerBrightness(context, brightness)
        try {
            activity?.window?.attributes?.let { lp ->
                lp.screenBrightness = brightness
                activity?.window?.attributes = lp
            }
        } catch (e: Exception) { /* never break playback */ }
    }

    // Restore the last gesture brightness for this and later videos.
    // Volume needs no app storage: the gesture changes Android's music
    // stream volume, which the system itself remembers.
    LaunchedEffect(Unit) {
        LanguagePrefs.playerBrightness(context)?.let { setBrightness(it) }
    }

    // Hide the gesture HUD shortly after the last adjustment.
    LaunchedEffect(gestureHud) {
        if (gestureHud != null) {
            delay(1200)
            gestureHud = null
        }
    }

    // Playlist data for series (episodes sheet + next-up card).
    // moon's model 2026-11-02: Episodes = episode list; Playlist = all streams
    // of the current episode (series) or all streams of the entry (movie).
    val files by db.streamDao().observeByMedia(mediaId).collectAsState(initial = emptyList())
    val allSubs by db.subtitleDao().observeByMedia(mediaId).collectAsState(initial = emptyList())
    val orderedFiles = remember(files) {
        files.sortedWith(
            compareBy({ it.season ?: 0 }, { it.episode ?: Int.MAX_VALUE }, { it.id })
        )
    }

    // In-app playback goes straight to Telegram (low-storage byte window)
    // when we know the file's size; otherwise fall back to the addon server
    // URL exactly as before.
    val filesLoaded = files.isNotEmpty()
    // The file actually playing (for the trimmer + skip fetch).
    val currentFile = remember(orderedFiles, streamFileId) {
        orderedFiles.firstOrNull { it.id == streamFileId }
    }
    val playUri = remember(orderedFiles, streamFileId, videoUri) {
        val f = orderedFiles.firstOrNull { it.id == streamFileId }
        if (f != null && f.fileSize > 0L) {
            // Split file (.001, .002, … — moon's 2026-11-15): one tdfile://
            // URI carries every part, and the DataSource joins them into
            // a single stream. A part with an unknown size breaks the
            // byte map, so an incomplete sequence falls back to the
            // single file it always played.
            val seq = SplitFiles.sequenceFor(orderedFiles, f)
            if (seq.size > 1 && seq.all { it.fileSize > 0L }) {
                TdStreamUri.buildParts(
                    seq.map { TdStreamUri.Part(it.channelId, it.messageId, it.fileSize) },
                    SplitFiles.baseName(f.fileName),
                )
            } else {
                TdStreamUri.build(f.channelId, f.messageId, f.fileSize, f.fileName)
            }
        } else {
            videoUri
        }
    }
    // Files whose bytes get deleted on close (moon's rule: both caches
    // cleared on every player close). Held in rememberUpdatedState
    // because the onDispose below captures the first composition's values
    // and files load async (currentFile starts null) — this always reads
    // the CURRENT files at dispose time. A split file contributes every
    // part (the chunk dirs and Telegram copies are per part). Unmatched
    // files (no library row) fall back to the tdfile:// URI's single file.
    val closeFiles by rememberUpdatedState(
        currentFile?.let { SplitFiles.sequenceFor(orderedFiles, it) } ?: emptyList(),
    )
    val closeTargets by rememberUpdatedState(
        closeFiles.map { it.channelId to it.messageId }
            .ifEmpty {
                TdStreamUri.parse(videoUri)?.let { listOf(it.channelId to it.messageId) }
                    ?: emptyList()
            },
    )
    val groups = remember(orderedFiles) {
        orderedFiles.groupBy { Pair(it.season, it.episode) }
            .map { (key, fs) -> EpisodeGroup(key.first, key.second, fs) }
    }
    val currentGroupIdx = groups.indexOfFirst { g -> g.files.any { it.id == streamFileId } }
    val currentGroup = groups.getOrNull(currentGroupIdx)
    val nextGroup = groups.getOrNull(currentGroupIdx + 1)
    val showEpisodesBtn = groups.size > 1
    /** Playlist sheet content: this episode's streams (series) or all streams (movie). */
    val playlistFiles: List<StreamFileEntity> = when {
        currentGroup != null && showEpisodesBtn -> currentGroup.files
        else -> orderedFiles
    }
    val showPlaylistBtn = playlistFiles.size > 1

    // Language preference (Settings → Languages). First choice wins; the
    // second is used only when the first isn't on this title at all.
    val subFirst = remember { LanguagePrefs.subtitleFirst(context) }
    val subSecond = remember { LanguagePrefs.subtitleSecond(context) }
    val audioFirst = remember { LanguagePrefs.audioFirst(context) }
    val audioSecond = remember { LanguagePrefs.audioSecond(context) }
    // Double-tap center = pause/play (moon's 2026-11-18): optional toggle in
    // Settings → In-app player. Off by default; read once when the player opens.
    val dtCenterPause = remember { LanguagePrefs.doubleTapCenterPause(context) }
    // Hold to speed up (moon's pick 2026-12-09): optional, off by default;
    // speed is 2x/3x/4x/5x from Settings → In-app player.
    val holdToSpeed = remember { LanguagePrefs.holdToSpeed(context) }
    val holdSpeed = remember { LanguagePrefs.holdSpeed(context) }
    val seekbarStyle = remember { LanguagePrefs.seekbarStyle(context) }
    // Per-entry remembered language (moon's pick 2026-11-10): the track
    // language picked once for this entry wins over the global Settings
    // choice on every later episode.
    val entrySubIso = remember(mediaId) { TrackLangPrefs.getSubLang(context, mediaId) }
    val entryAudioIso = remember(mediaId) { TrackLangPrefs.getAudioLang(context, mediaId) }
    val chosenSubLang = remember(allSubs, subFirst, subSecond) {
        LanguagePrefs.chooseSubtitle(allSubs.map { it.language }, subFirst, subSecond)
    }

    // Subtitle tracks — mime type comes from the real file name, language from
    // the indexer. Straight from Telegram when we know the size (so subtitles
    // work with the addon server off, delay applied on-device); the server
    // route stays as a fallback for odd rows. Preferred language sorts first,
    // which is what Media3 picks.
    val subPairs = remember(allSubs, delayMs, chosenSubLang, entrySubIso) {
        allSubs
            .sortedByDescending { sub ->
                // Remembered per-entry language sorts first; otherwise the
                // global Settings choice, as before.
                val subIso = LanguagePrefs.iso(sub.language)
                when {
                    entrySubIso != null && subIso != null && subIso == entrySubIso -> true
                    chosenSubLang?.let { LanguagePrefs.matches(sub.language, it) } ?: false -> true
                    else -> false
                }
            }
            .map { sub ->
                val uri = if (sub.fileSize in 1..TdSubUri.MAX_BYTES) {
                    TdSubUri.build(
                        sub.channelId, sub.messageId, sub.fileSize, sub.fileName, delayMs,
                    )
                } else {
                    Uri.parse(PlayerUrls.sub(sub.id, delayMs))
                }
                SubTrack(uri, sub.fileName, sub.language)
            }
    }

    // Subtitle file loaded from the phone (moon's pick 2026-11-10): a
    // .srt/.ass/.vtt picked with the system file picker. It is copied into
    // the app cache before joining the media item, so a bad provider URI
    // or unreadable file fails with a toast instead of taking the player
    // down during a media-item rebuild. Delay/sync shift SRT/VTT through
    // LocalSubUri below.
    var externalSub by remember { mutableStateOf<SubTrack?>(null) }
    val externalSubFileState = remember { mutableStateOf<java.io.File?>(null) }
    var zipPicker by remember { mutableStateOf<SubtitleZipState?>(null) }
    var zipExtractingPath by remember { mutableStateOf<String?>(null) }
    var subtitleBrowserOpen by remember { mutableStateOf(false) }
    var subtitleBrowserRoots by remember {
        mutableStateOf(loadSubtitleBrowserRoots(context))
    }
    var subtitleBrowserStack by remember {
        mutableStateOf<List<SubtitleBrowserRoot>>(emptyList())
    }
    var subtitleBrowserEntries by remember {
        mutableStateOf<List<SubtitleBrowserEntry>>(emptyList())
    }
    var subtitleBrowserLoading by remember { mutableStateOf(false) }

    fun loadSubtitleBrowserFolder(folder: SubtitleBrowserRoot) {
        subtitleBrowserLoading = true
        ioScope.launch(Dispatchers.IO) {
            val entries = try {
                listSubtitleBrowserEntries(context, folder.uri)
            } catch (e: Exception) {
                AppLog.w("PLAYER", "Subtitle browser folder failed: ${e.message}")
                emptyList()
            }
            withContext(Dispatchers.Main) {
                subtitleBrowserEntries = entries
                subtitleBrowserLoading = false
            }
        }
    }

    fun openSubtitleBrowserRoot(root: SubtitleBrowserRoot) {
        subtitleBrowserStack = listOf(root)
        subtitleBrowserEntries = emptyList()
        loadSubtitleBrowserFolder(root)
    }

    fun handlePickedSubtitleUri(uri: Uri, name: String) {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext != "zip" && ext !in setOf("srt", "ass", "ssa", "vtt", "sub")) {
            MsToast.show("Pick a subtitle file or ZIP")
            return
        }
        val lang = entrySubIso ?: chosenSubLang?.let { LanguagePrefs.iso(it) } ?: "und"
        ioScope.launch(Dispatchers.IO) {
            try {
                if (ext == "zip") {
                    val entries = readZipSubtitleEntries(context, uri)
                    withContext(Dispatchers.Main) {
                        if (entries.isEmpty()) {
                            MsToast.show("No subtitles inside that ZIP")
                        } else {
                            zipPicker = SubtitleZipState(uri, name, entries, lang)
                        }
                    }
                } else {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw java.io.IOException("Could not open subtitle file")
                    val bytes = input.use { readSubtitleBytesCapped(it) }
                    val file = writePhoneSubtitleCache(context, name, bytes)
                    withContext(Dispatchers.Main) {
                        externalSubFileState.value?.delete()
                        externalSubFileState.value = file
                        externalSub = SubTrack(Uri.fromFile(file), name, lang)
                        subtitleBrowserOpen = false
                        AppLog.i("PLAYER", "External subtitle loaded: $name ($lang)")
                        MsToast.show(name)
                    }
                }
            } catch (e: Exception) {
                AppLog.w("PLAYER", "External subtitle load failed: ${e.message}")
                withContext(Dispatchers.Main) {
                    MsToast.show("Couldn't load that subtitle file")
                }
            }
        }
    }

    val subtitleTreePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (e: Exception) {
            AppLog.w("PLAYER", "Subtitle storage persist failed: ${e.message}")
        }
        val root = subtitleBrowserRootFor(context, uri)
        subtitleBrowserRoots = saveSubtitleBrowserRoot(context, root)
        subtitleBrowserOpen = true
        openSubtitleBrowserRoot(root)
    }
    val subPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val name = contentResolverDisplayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/') ?: "subtitle.srt"
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext != "zip" && ext !in setOf("srt", "ass", "ssa", "vtt", "sub")) {
                MsToast.show("Pick a subtitle file or ZIP")
                return@rememberLauncherForActivityResult
            }
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (e: Exception) {
                AppLog.w("PLAYER", "External sub persist permission failed: ${e.message}")
            }
            handlePickedSubtitleUri(uri, name)
        } catch (e: Exception) {
            AppLog.w("PLAYER", "External subtitle picker failed: ${e.message}")
            MsToast.show("Couldn't load that subtitle file")
        }
    }

    // The media item's subtitle list: a phone-loaded file first (so
    // Media3 picks it when its language matches), then the channel subs.
    // The phone file is wrapped in localsub:// so Delay and sync can
    // shift its SRT/VTT cue times on-device.
    val mediaSubs = remember(subPairs, externalSub, delayMs) {
        val phoneSub = externalSub?.let { sub ->
            sub.copy(uri = LocalSubUri.build(sub.uri, sub.fileName, delayMs))
        }
        listOfNotNull(phoneSub) + subPairs
    }

    fun episodeLabel(f: StreamFileEntity): String =
        if (f.season != null && f.episode != null) {
            "S${f.season} E${f.episode}" +
                (if (f.episodeEnd != null) "-${f.episodeEnd}" else "")
        } else {
            com.moon.moonstream.index.parse.FilenameParser.cleanDisplayName(
                f.fileName.substringBeforeLast('.')
            ).take(40)
        }

    /** Switch playback to another file of the same entry. */
    fun switchEpisode(f: StreamFileEntity) {
        if (f.id == streamFileId) return
        val url = PlayerUrls.stream(mediaId, f.id)
        AppLog.i("PLAYER", "Switching to ${episodeLabel(f)}")
        isSwitching = true
        onSwitchPlayer(url, "$mediaTitle ${episodeLabel(f)}", mediaTitle, mediaId, f.id)
    }

    /** Set subtitle delay (±30s), saved per entry. */
    fun setDelay(newMs: Long) {
        val new = newMs.coerceIn(-30_000L, 30_000L)
        if (new == delayMs) return
        delayMs = new
        SubDelayPrefs.set(context, mediaId, new)
        AppLog.i("PLAYER", "Subtitle delay ${if (new >= 0) "+" else ""}${new}ms")
        // subPairs recomputes from delayMs; the load effect below rebuilds.
    }

    /** Adjust subtitle delay in 250ms steps. */
    fun adjustDelay(delta: Long) = setDelay(delayMs + delta)

    // Aspect-ratio cycle (moon's pick 2026-11-02): each tap → next mode.
    // Essential three only: Fit (letterbox), Fill/Stretch (fill, may distort),
    // Zoom (crop to fill, no distortion).
    val resizeModes = remember {
        // Triple(resizeMode, fixedAspectRatio or 0f for video's natural, label)
        listOf(
            Triple(AspectRatioFrameLayout.RESIZE_MODE_FIT, 0f, "Fit"),
            Triple(AspectRatioFrameLayout.RESIZE_MODE_FILL, 0f, "Stretch"),
            Triple(AspectRatioFrameLayout.RESIZE_MODE_ZOOM, 0f, "Zoom"),
        )
    }
    var resizeIndex by remember { mutableIntStateOf(0) }
    fun findAspectFrame(): AspectRatioFrameLayout? {
        val pv = playerViewRef ?: return null
        for (i in 0 until pv.childCount) {
            val child = pv.getChildAt(i)
            if (child is AspectRatioFrameLayout) return child
        }
        return null
    }
    fun currentVideoAspectRatio(): Float {
        val size = player.videoSize
        if (size.width <= 0 || size.height <= 0) return 16f / 9f
        val rotated = size.unappliedRotationDegrees == 90 ||
            size.unappliedRotationDegrees == 270
        val width = if (rotated) size.height else size.width
        val height = if (rotated) size.width else size.height
        return (width * size.pixelWidthHeightRatio / height).coerceIn(0.25f, 4f)
    }
    fun applyResizeMode() {
        val (mode, ratio, _) = resizeModes[resizeIndex]
        playerViewRef?.let { pv ->
            pv.resizeMode = mode
            // Media3 video effects do not reliably report video size to
            // PlayerView, so its AspectRatioFrameLayout can stay at full
            // size and ignore Fit/Stretch/Zoom. Set the natural ratio
            // ourselves every time.
            findAspectFrame()?.setAspectRatio(
                if (ratio != 0f) ratio else currentVideoAspectRatio(),
            )
            pv.requestLayout()
        }
    }
    fun cycleResize() {
        resizeIndex = (resizeIndex + 1) % resizeModes.size
        val label = resizeModes[resizeIndex].third
        applyResizeMode()
        MsToast.show(label)
        AppLog.i("PLAYER", "Resize mode: $label")
    }

    /**
     * Force the video surface to match the PlayerView's current (landscape)
     * size (moon's 2026-11-15): a surface born in portrait can keep its
     * portrait size through the rotation and show the video as a narrow
     * center strip. Cheap and idempotent — a no-op when already correct.
     */
    fun resyncVideoSurface() {
        playerViewRef?.let { pv ->
            pv.post {
                try {
                    (pv.videoSurfaceView as? SurfaceView)?.holder?.setSizeFromLayout()
                } catch (e: Exception) { /* never break playback */ }
                pv.requestLayout()
            }
        }
    }

    // A-B loop (moon's mpvRx pick 2026-12-09): collapsed button expands
    // to A / clear / B. Setting both points repeats that range.
    var abExpanded by remember { mutableStateOf(false) }
    var abStartMs by remember { mutableStateOf<Long?>(null) }
    var abEndMs by remember { mutableStateOf<Long?>(null) }

    fun setAbStart() {
        val pos = player.currentPosition.coerceAtLeast(0L)
        val end = abEndMs
        if (end != null && pos >= end) {
            MsToast.show("A must be before B")
            return
        }
        abStartMs = pos
        if (end != null) {
            player.seekTo(pos)
            player.play()
            MsToast.show("A-B loop on")
        } else {
            MsToast.show("A set")
        }
    }

    fun setAbEnd() {
        val pos = player.currentPosition.coerceAtLeast(0L)
        val start = abStartMs
        if (start != null && pos <= start) {
            MsToast.show("B must be after A")
            return
        }
        abEndMs = pos
        if (start != null) {
            player.seekTo(start)
            player.play()
            MsToast.show("A-B loop on")
        } else {
            MsToast.show("B set")
        }
    }

    fun clearAbLoop() {
        abStartMs = null
        abEndMs = null
        abExpanded = false
    }

    // Screenshot frame stepping (moon's mpvRx pick 2026-12-09): expanded
    // camera pill has previous-frame / capture / next-frame controls.
    var screenshotExpanded by remember { mutableStateOf(false) }
    var frameStepTargetMs by remember { mutableStateOf<Long?>(null) }

    fun stepFrame(direction: Int) {
        player.pause()
        val fps = player.videoFormat?.frameRate ?: 0f
        val stepMs = if (fps > 0f) {
            (1000f / fps).roundToLong().coerceAtLeast(1L)
        } else {
            42L
        }
        val current = player.currentPosition.coerceAtLeast(0L)
        val base = frameStepTargetMs
            ?.takeIf { kotlin.math.abs(it - current) < 1000L }
            ?: current
        val dur = player.duration.coerceAtLeast(0L)
        val target = (base + stepMs * direction).coerceIn(0L, dur)
        frameStepTargetMs = target
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo(target)
    }

    fun toggleScreenshotExpanded() {
        screenshotExpanded = !screenshotExpanded
        if (screenshotExpanded) {
            player.pause()
            frameStepTargetMs = player.currentPosition.coerceAtLeast(0L)
        } else {
            frameStepTargetMs = null
            player.setSeekParameters(SeekParameters.DEFAULT)
        }
    }

    /** Capture the current video frame into Pictures/MoonStream. */
    fun takeScreenshot() {
        val sv = playerViewRef?.videoSurfaceView as? SurfaceView
        if (sv == null || sv.width <= 0 || sv.height <= 0) {
            MsToast.show("Screenshot not ready yet")
            return
        }
        val bmp = Bitmap.createBitmap(sv.width, sv.height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(
            sv, bmp,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    try {
                        val values = ContentValues().apply {
                            put(
                                MediaStore.Images.Media.DISPLAY_NAME,
                                "MoonStream_${System.currentTimeMillis()}.jpg",
                            )
                            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MoonStream")
                        }
                        val uri = context.contentResolver.insert(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
                        )
                        if (uri != null) {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
                            }
                            MsToast.show("Screenshot saved")
                            AppLog.i("PLAYER", "Screenshot saved")
                        } else {
                            MsToast.show("Screenshot failed")
                        }
                    } catch (e: Exception) {
                        MsToast.show("Screenshot failed")
                    }
                } else {
                    MsToast.show("Screenshot failed")
                }
            },
            Handler(Looper.getMainLooper()),
        )
    }

    // Sheet + track state.
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var videoFilter by remember {
        mutableStateOf(LanguagePrefs.videoFilter(context))
    }
    var videoFilterStrength by remember {
        mutableStateOf(LanguagePrefs.videoFilterStrength(context))
    }
    // Only configure Media3's GL effects pipeline when a preset is
    // actually selected (moon's 2026-12-11 long-loading report). Calling
    // setVideoEffects(emptyList()) for None still made every video use
    // the slower effects path. If a preset is first selected during
    // playback, reload the current item once so the pipeline is
    // configured before prepare, which Media3 requires for effects to
    // become visible.
    var filterPipelineReady by remember {
        mutableStateOf(videoFilter != 0 && videoFilterStrength > 0)
    }
    var firstFilterApply by remember { mutableStateOf(true) }
    LaunchedEffect(player, videoFilter, videoFilterStrength) {
        try {
            if (firstFilterApply) {
                firstFilterApply = false
            } else {
                // Strength slider: wait until dragging settles instead
                // of rebuilding GPU effects on every tick.
                delay(250)
            }
            val effects = videoFilterEffects(videoFilter, videoFilterStrength)
            if (effects.isEmpty() && !filterPipelineReady) {
                applyResizeMode()
                return@LaunchedEffect
            }
            val needsReload = effects.isNotEmpty() && !filterPipelineReady &&
                player.playbackState != Player.STATE_IDLE
            val item = player.currentMediaItem
            val pos = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.isPlaying
            if (needsReload && item != null) {
                // Force a fresh renderer/sink configuration. Re-setting
                // the same media item without stopping can keep the old
                // direct-to-surface path and silently ignore effects.
                player.stop()
                player.clearMediaItems()
            }
            player.setVideoEffects(effects)
            filterPipelineReady = true
            if (needsReload && item != null) {
                player.setMediaItem(item, pos)
                player.prepare()
                if (wasPlaying) player.play()
            }
            applyResizeMode()
            AppLog.i(
                "PLAYER",
                "Video filter: ${VIDEO_FILTER_NAMES.getOrElse(videoFilter) { "None" }} " +
                    "$videoFilterStrength%",
            )
        } catch (e: Exception) {
            AppLog.w("PLAYER", "Video filter failed: ${e.message}")
        }
    }
    // Split layout (moon's picks 2026-12-07 + 2026-12-11): opening
    // Subtitles, Audio or Filters shrinks the player to the left while
    // the panel takes the right side.
    // One progress value drives the player size, panel slide and control
    // fades together, and the panel stays mounted while closing so neither
    // direction jumps.
    val subsPanelWidth = 360.dp
    var subsPanelMounted by remember { mutableStateOf(false) }
    var splitSheet by remember { mutableStateOf(PlayerSheet.SUBS) }
    val subsPanelProgress = remember { Animatable(0f) }
    val splitSheetOpen = sheet != null
    LaunchedEffect(splitSheetOpen, sheet) {
        if (splitSheetOpen) {
            splitSheet = sheet ?: PlayerSheet.SUBS
            subsPanelMounted = true
            subsPanelProgress.animateTo(
                1f,
                tween(durationMillis = 340, easing = FastOutSlowInEasing),
            )
            resyncVideoSurface()
        } else if (subsPanelMounted) {
            subsPanelProgress.animateTo(
                0f,
                tween(durationMillis = 300, easing = FastOutSlowInEasing),
            )
            subsPanelMounted = false
            resyncVideoSurface()
        }
    }
    var trackOptions by remember { mutableStateOf(listOf<TrackOpt>()) }
    var selectedOpt by remember { mutableStateOf<TrackOpt?>(null) }
    var subsOff by remember { mutableStateOf(false) }
    var nextUpDismissed by remember { mutableStateOf(false) }

    /** A raw track label is "clean" if it doesn't look like uploader junk. */
    fun isCleanLabel(label: String): Boolean {
        val lower = label.lowercase()
        return !lower.contains("@") && !lower.contains("~") &&
            !lower.contains("[") && !lower.contains("http") &&
            !lower.contains("www.") && label.length < 40
    }

    /** Human language name from an ISO-639 code ("tam" → "Tamil"). */
    fun langName(code: String?): String {
        return when (code?.lowercase()?.take(3)) {
            "tam" -> "Tamil"
            "tel" -> "Telugu"
            "hin" -> "Hindi"
            "mal" -> "Malayalam"
            "kan" -> "Kannada"
            "eng" -> "English"
            "jpn", "jap" -> "Japanese"
            "kor" -> "Korean"
            "spa" -> "Spanish"
            "fre", "fra" -> "French"
            "ger", "deu" -> "German"
            "ita" -> "Italian"
            "por" -> "Portuguese"
            "rus" -> "Russian"
            "ara" -> "Arabic"
            "und" -> "Unknown"
            else -> code?.uppercase()?.take(3) ?: "Unknown"
        }
    }

    /** Short codec name from a MIME type ("audio/eac3" → "EAC3"). */
    fun codecName(mime: String?): String {
        return when {
            mime == null -> ""
            mime.contains("eac3") -> "EAC3"
            mime.contains("ac3") -> "AC3"
            mime.contains("aac") -> "AAC"
            mime.contains("mpeg") || mime.contains("mp3") -> "MP3"
            mime.contains("opus") -> "Opus"
            mime.contains("vorbis") -> "Vorbis"
            mime.contains("flac") -> "FLAC"
            mime.contains("dts") -> "DTS"
            mime.contains("truehd") -> "TrueHD"
            mime.contains("srt") || mime.contains("subrip") -> "SRT"
            mime.contains("vtt") || mime.contains("webvtt") -> "VTT"
            mime.contains("ass") -> "ASS"
            mime.contains("ssa") -> "SSA"
            mime.contains("pgs") -> "PGS"
            else -> mime.substringAfter("/").uppercase().take(8)
        }
    }

    /** "Tamil • EAC3 • 5.1" from a track Format. */
    fun buildTrackLabel(f: androidx.media3.common.Format, type: Int): String {
        val parts = mutableListOf<String>()
        val lang = langName(f.language)
        if (lang != "Unknown") parts.add(lang)
        val codec = codecName(f.sampleMimeType)
        if (codec.isNotEmpty()) parts.add(codec)
        if (type == C.TRACK_TYPE_AUDIO) {
            val ch = when (f.channelCount) {
                1 -> "Mono"
                2 -> "Stereo"
                6 -> "5.1"
                8 -> "7.1"
                else -> if (f.channelCount > 0) "${f.channelCount}ch" else ""
            }
            if (ch.isNotEmpty()) parts.add(ch)
        }
        return if (parts.isEmpty()) "Track" else parts.joinToString(" • ")
    }

    /** Snapshot the player's tracks and open the subs/audio sheet. */
    fun openTrackSheet(mode: PlayerSheet) {
        val type = if (mode == PlayerSheet.SUBS) C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
        val snap = player.currentTracks
        val opts = mutableListOf<TrackOpt>()
        for (g in snap.groups) {
            if (g.type != type) continue
            for (i in 0 until g.length) {
                val f = g.getTrackFormat(i)
                // Clean label (moon's request 2026-11-02): the raw MKV track
                // title is usually uploader junk ("@MoviezTamizha ~ [DDP5.1]"),
                // so build "Language • Codec • Channels" from the format
                // fields instead. Only use the raw label if it looks clean
                // (no @, ~, [, or http).
                val rawLabel = f.label?.takeIf { it.isNotBlank() }
                val label = if (rawLabel != null && isCleanLabel(rawLabel)) {
                    rawLabel
                } else {
                    buildTrackLabel(f, type)
                }
                opts.add(TrackOpt(g.mediaTrackGroup, i, label))
            }
        }
        val off = mode == PlayerSheet.SUBS &&
            player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        subsOff = off
        // Selected option from the same snapshot (identity-safe).
        val selGroup = snap.groups.find { it.type == type && it.isSelected }
        selectedOpt = if (selGroup == null || off) {
            null
        } else {
            val override = player.trackSelectionParameters.overrides[selGroup.mediaTrackGroup]
            val idx = try {
                override?.trackIndices?.firstOrNull() ?: 0
            } catch (e: Exception) {
                0
            }
            opts.find { it.group === selGroup.mediaTrackGroup && it.index == idx }
        }
        trackOptions = opts
        sheet = mode
    }

    /** Apply a track pick (null = subtitles Off). */
    fun selectTrack(opt: TrackOpt?, forSubs: Boolean) {
        val type = if (forSubs) C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
        val b = player.trackSelectionParameters.buildUpon()
        if (opt == null) {
            b.setTrackTypeDisabled(type, true)
        } else {
            b.setTrackTypeDisabled(type, false)
            b.setOverrideForType(TrackSelectionOverride(opt.group, opt.index))
        }
        player.trackSelectionParameters = b.build()
        if (forSubs) {
            subsOff = (opt == null)
            selectedOpt = opt
        }
        // Remember the picked language for this entry (moon's pick
        // 2026-11-10): the next episode opens with the same language.
        // "Off" clears the remembered subtitle language.
        val pickedLang = opt?.let {
            try { it.group.getFormat(it.index).language } catch (e: Exception) { null }
        }
        if (forSubs) TrackLangPrefs.setSubLang(context, mediaId, pickedLang)
        else TrackLangPrefs.setAudioLang(context, mediaId, pickedLang)
        val name = opt?.label ?: "Off"
        AppLog.i("PLAYER", "Track picked (${if (forSubs) "subs" else "audio"}): $name")
        MsToast.show(name)
        sheet = null
    }

    // Subtitle list (moon's pick 2026-11-10): all lines of the subtitle
    // that's playing, tap one to jump there. Null = not loaded yet.
    var subCues by remember { mutableStateOf<List<com.moon.moonstream.ui.player.SubCue>?>(null) }
    var subCuesLoading by remember { mutableStateOf(false) }

    /** The separate subtitle file Media3 selected, if any. Media3 does
     * not reliably preserve the subtitle configuration id in the track
     * Format, so fall back to matching the selected track label against
     * the separate subtitle file names. With [strictSelected], an
     * embedded subtitle track returns null instead of falling back to a
     * separate file that is not the one playing. */
    fun activeSubtitleTrack(strictSelected: Boolean = false): SubTrack? {
        val snap = player.currentTracks
        val selGroup = snap.groups.find { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
        val format = selGroup?.let { g ->
            val override = player.trackSelectionParameters.overrides[g.mediaTrackGroup]
            val idx = try { override?.trackIndices?.firstOrNull() ?: 0 } catch (e: Exception) { 0 }
            try { g.getTrackFormat(idx) } catch (e: Exception) { null }
        }
        val subIdx = format?.id?.removePrefix("sub_")?.toIntOrNull()
        if (subIdx != null && subIdx in mediaSubs.indices) return mediaSubs[subIdx]
        val selectedLabel = format?.label?.takeIf { it.isNotBlank() }
        if (selectedLabel != null) {
            mediaSubs.firstOrNull { it.fileName == selectedLabel }?.let { return it }
        }
        if (strictSelected && selGroup != null) return null
        return mediaSubs.firstOrNull()
    }

    // Subtitle sync (moon's pick 2026-12-09): tap when a line starts for
    // nearest-cue sync, or pick the exact line heard from the ten lines
    // around that moment. The anchor is captured at the tap, so loading
    // the cue list or choosing from it does not move the sync point.
    var syncAnchorMs by remember { mutableStateOf<Long?>(null) }
    var syncAnchorDelayMs by remember { mutableLongStateOf(0L) }
    var syncCues by remember { mutableStateOf<List<com.moon.moonstream.ui.player.SubCue>?>(null) }
    var syncLoading by remember { mutableStateOf(false) }
    var syncPickMode by remember { mutableStateOf(false) }
    var syncWasPlaying by remember { mutableStateOf(false) }

    fun clearSubtitleSync(resume: Boolean) {
        val shouldResume = resume && syncPickMode && syncWasPlaying
        syncAnchorMs = null
        syncCues = null
        syncLoading = false
        syncPickMode = false
        syncWasPlaying = false
        if (shouldResume) player.play()
    }

    fun applySubtitleSync(cue: com.moon.moonstream.ui.player.SubCue) {
        val anchor = syncAnchorMs ?: return
        // Cue times already include the delay that was active at the tap.
        val desiredDelay = syncAnchorDelayMs + (anchor - cue.startMs)
        if (desiredDelay !in -30_000L..30_000L) {
            MsToast.show("Sync is beyond the ±30s delay range")
            clearSubtitleSync(resume = true)
            return
        }
        setDelay(desiredDelay)
        clearSubtitleSync(resume = true)
        MsToast.show("Subtitles synced (${formatDelay(desiredDelay)})")
    }

    fun startSubtitleSync(pickLine: Boolean) {
        if (syncLoading) return
        val active = activeSubtitleTrack(strictSelected = true)
        if (active == null) {
            MsToast.show("Sync needs a separate subtitle file")
            return
        }
        val ext = active.fileName.substringAfterLast('.', "").lowercase()
        val scheme = active.uri.scheme?.lowercase()
        if (ext !in setOf("srt", "vtt") ||
            scheme !in setOf("tdsub", "localsub", "http", "https")
        ) {
            MsToast.show("Sync works with SRT/VTT subtitles")
            return
        }
        val anchor = player.currentPosition.coerceAtLeast(0L)
        syncAnchorMs = anchor
        syncAnchorDelayMs = delayMs
        syncCues = null
        syncLoading = true
        syncPickMode = pickLine
        syncWasPlaying = player.isPlaying
        if (pickLine) player.pause()
        ioScope.launch(Dispatchers.IO) {
            val bytes = readSubtitleBytes(context, active.uri)
            val cues = bytes?.let { SubtitleCues.parse(it, active.fileName) } ?: emptyList()
            withContext(Dispatchers.Main) {
                if (syncAnchorMs != anchor) return@withContext
                syncLoading = false
                if (cues.isEmpty()) {
                    MsToast.show("Couldn't read these subtitles")
                    clearSubtitleSync(resume = true)
                    return@withContext
                }
                if (pickLine) {
                    val nearestIdx = cues.indices.minByOrNull {
                        kotlin.math.abs(cues[it].startMs - anchor)
                    } ?: 0
                    val startIdx = (nearestIdx - 5)
                        .coerceIn(0, (cues.size - 10).coerceAtLeast(0))
                    syncCues = cues.subList(
                        startIdx,
                        minOf(cues.size, startIdx + 10),
                    )
                } else {
                    val nearest = cues.minByOrNull {
                        kotlin.math.abs(it.startMs - anchor)
                    }
                    if (nearest == null) clearSubtitleSync(resume = true)
                    else applySubtitleSync(nearest)
                }
            }
        }
    }

    // Leaving the subtitle drawer cancels an unfinished line pick and
    // resumes playback if picking paused it.
    LaunchedEffect(sheet) {
        if (sheet != PlayerSheet.SUBS && syncPickMode && syncAnchorMs != null) {
            clearSubtitleSync(resume = true)
        }
    }

    fun openSubLines() {
        if (subCuesLoading) return
        val active = activeSubtitleTrack()
        if (active == null) {
            MsToast.show("No subtitles on this video")
            return
        }
        subCues = null
        subCuesLoading = true
        sheet = PlayerSheet.SUBLINES
        ioScope.launch(Dispatchers.IO) {
            val bytes = readSubtitleBytes(context, active.uri)
            val cues = bytes?.let { SubtitleCues.parse(it, active.fileName) } ?: emptyList()
            withContext(Dispatchers.Main) {
                subCues = cues
                subCuesLoading = false
                if (cues.isEmpty()) MsToast.show("Couldn't read these subtitles")
            }
        }
    }

    var mediaReady by remember { mutableStateOf(false) }

    // Load / rebuild the media item. First run: resume check (prompt, or
    // straight to the saved spot for the header Play button). Later runs
    // (subs arrived, delay changed): rebuild keeping position + play state.
    LaunchedEffect(playUri, mediaSubs, filesLoaded, chosenSubLang) {
        // The Room row can land a frame after the screen opens. Wait for it,
        // otherwise playback would start on the HTTP fallback and swap
        // sources (and lose the resume choice) mid-load.
        if (streamFileId != 0L && !filesLoaded) return@LaunchedEffect
        val isFirst = !mediaReady
        // Resume fix (moon's bug 2026-11-09): load the saved spot BEFORE
        // preparing and pass it as the media item's start position.
        // ExoPlayer then seeks to it natively once the timeline is ready.
        // The old separate seekTo() after prepare() fired while the source
        // was still loading (slow first chunk, cue reads) and got lost, so
        // playback started at 0. A start position can't get lost that way.
        val saved = if (isFirst && streamFileId != 0L) {
            withContext(Dispatchers.IO) {
                try {
                    db.watchProgressDao().get(mediaId, streamFileId)?.positionMs ?: 0L
                } catch (e: Exception) { 0L }
            }
        } else 0L
        // Auto-resume (moon's pick 2026-11-06): any saved spot over 10s
        // jumps straight to it on open — no prompt box. To start over,
        // drag the seekbar back to the beginning.
        val pos = if (isFirst) {
            if (saved > 10_000L) saved else 0L
        } else {
            player.currentPosition.coerceAtLeast(0L)
        }
        val keepPlaying = if (isFirst) false else player.isPlaying
        player.setMediaItem(buildMediaItem(playUri, mediaSubs), pos)
        // Language picks are applied per media item (a new item resets tracks).
        // Audio keeps a real first/second order; text uses the language we
        // found on this title, so "Mal, else Eng" doesn't need two passes.
        // A language remembered for this entry (moon's pick 2026-11-10)
        // leads the list, ahead of the global Settings choice.
        val audioLangs = listOfNotNull(
            entryAudioIso,
            LanguagePrefs.iso(audioFirst),
            LanguagePrefs.iso(audioSecond),
        ).distinct()
        val textLang = entrySubIso ?: chosenSubLang?.let { LanguagePrefs.iso(it) }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .apply {
                if (audioLangs.isNotEmpty()) setPreferredAudioLanguages(*audioLangs.toTypedArray())
                if (textLang != null) setPreferredTextLanguage(textLang)
                // No matching subtitle language → stay off instead of guessing.
                setSelectUndeterminedTextLanguage(false)
                if (subsOff) setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                // Prefer phone-decodable audio (AAC/MP3/Opus/Vorbis) over
                // EAC3/AC3/DTS, which the Helio G96 can't decode in hardware.
                // If the only track is EAC3, it still gets picked (better than
                // silence) and the error screen explains why it fails.
                setPreferredAudioMimeTypes(
                    "audio/aac", "audio/mpeg", "audio/opus", "audio/vorbis",
                    "audio/eac3", "audio/ac3",
                )
            }
            .build()
        player.prepare()
        if (isFirst) {
            mediaReady = true
            if (saved > 10_000L) {
                AppLog.i("PLAYER", "Resume: starting at ${saved / 1000}s (saved spot)")
            }
            player.play()
        } else if (keepPlaying) {
            player.play()
        }
    }

    // Auto-refresh metadata on play (moon's 2026-11-15): an entry that
    // is missing the fields the Stats screen needs (language, country,
    // genres) gets a silent background refresh when it is played — the
    // same matcher run as the Detail screen's Refresh button. Entries
    // that already have those fields, custom entries (user-authored
    // metadata) and unmatched-file plays (mediaId 0) are left alone.
    // Silent on purpose: no toast, no spinner — the stats just start
    // showing the data. A failed lookup retries on the next play.
    LaunchedEffect(mediaId) {
        if (mediaId == 0L) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val m = db.mediaDao().getById(mediaId) ?: return@withContext
                if (m.isCustom) return@withContext
                if (!m.genres.isNullOrBlank() && !m.originalLanguage.isNullOrBlank() &&
                    !m.country.isNullOrBlank() && m.isAdult != null
                ) return@withContext
                val key = ScanPrefs.getTmdbKey(context)
                val omdbKey = ScanPrefs.getOmdbKey(context)
                val full = MetadataMatcher.match(
                    m.title, m.year, m.type, m.type == "anime", key,
                    imdbId = m.imdbId, omdbKey = omdbKey,
                )?.let { MetadataMatcher.enrichFromCinemeta(it, m.type) }
                    ?: return@withContext
                val newGenres = full.genres?.takeIf { it.isNotEmpty() }?.joinToString(",") ?: m.genres
                val newLang = full.originalLanguage ?: m.originalLanguage
                val newCountry = full.country ?: m.country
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
                    genres = newGenres,
                    originalLanguage = newLang,
                    country = newCountry,
                    isAdult = full.isAdult ?: m.isAdult,
                    // Watching must not bump Recently added order.
                    now = m.updatedAt,
                )
                // Honest log (moon's 2026-11-18): the old line claimed
                // "filled" even when the lookup returned no stats fields.
                val filled = listOfNotNull(
                    "genres".takeIf { m.genres.isNullOrBlank() && !newGenres.isNullOrBlank() },
                    "language".takeIf { m.originalLanguage.isNullOrBlank() && !newLang.isNullOrBlank() },
                    "country".takeIf { m.country.isNullOrBlank() && !newCountry.isNullOrBlank() },
                    "18+".takeIf { m.isAdult == null && full.isAdult != null },
                )
                if (filled.isNotEmpty()) {
                    AppLog.i("PLAYER", "Auto-refresh filled ${filled.joinToString(", ")} for '${m.title}'")
                } else {
                    AppLog.i("PLAYER", "Auto-refresh found no new stats metadata for '${m.title}'")
                }
            } catch (e: Exception) {
                AppLog.i("PLAYER", "Auto-refresh skipped: ${e.message}")
            }
        }
    }

    // Create the watch-progress row on playback start (moon's bug 2026-11-04:
    // updatePosition is UPDATE-only, so without this the row never exists and
    // Continue Watching stays empty).
    LaunchedEffect(streamFileId) {
        if (streamFileId == 0L || mediaId == 0L) {
            com.moon.moonstream.util.AppLog.i("PLAYER", "ContinueWatching: SKIP upsert (mediaId=$mediaId, streamFileId=$streamFileId)")
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            try {
                val media = db.mediaDao().getById(mediaId)
                val file = orderedFiles.firstOrNull { it.id == streamFileId }
                val season = currentGroup?.season ?: file?.season
                val episode = currentGroup?.episode ?: file?.episode
                val epLabel = if (season != null && episode != null) {
                    "S%02dE%02d".format(season, episode)
                } else null
                // Only create if it doesn't exist yet (don't overwrite position).
                if (db.watchProgressDao().get(mediaId, streamFileId) == null) {
                    db.watchProgressDao().upsert(
                        com.moon.moonstream.index.db.WatchProgressEntity(
                            mediaId = mediaId,
                            streamFileId = streamFileId,
                            title = media?.title ?: mediaTitle,
                            episodeLabel = epLabel,
                            posterUrl = media?.posterUrl,
                            playedAt = System.currentTimeMillis(),
                            positionMs = 0L,
                            durationMs = 0L,
                        )
                    )
                    com.moon.moonstream.util.AppLog.i("PLAYER", "ContinueWatching: INSERTED row (mediaId=$mediaId, streamFileId=$streamFileId)")
                } else {
                    com.moon.moonstream.util.AppLog.i("PLAYER", "ContinueWatching: row already exists (mediaId=$mediaId, streamFileId=$streamFileId)")
                }
            } catch (e: Exception) {
                com.moon.moonstream.util.AppLog.e("PLAYER", "ContinueWatching: upsert FAILED: ${e.message}")
            }
        }
    }

    // Save position every 5s while playing (for Resume + "watched X ago").
    LaunchedEffect(streamFileId) {
        if (streamFileId == 0L) return@LaunchedEffect
        while (true) {
            delay(5000)
            val pos = player.currentPosition
            // FIX 2026-11-05: capture duration on main thread (ExoPlayer is main-thread only)
            val dur5 = player.duration.coerceAtLeast(0L)
            withContext(Dispatchers.IO) {
                try {
                    if (pos > 10_000L) {
                        db.watchProgressDao().updatePosition(
                            streamFileId, pos, dur5, System.currentTimeMillis(),
                        )
                    } else {
                        // Seeked back to the start: clear the old resume
                        // spot without making this latest-watched again.
                        db.watchProgressDao().clearResume(streamFileId, dur5)
                    }
                } catch (e: Exception) { /* never break playback */ }
            }
        }
    }

    // Remember whether the video was playing when the app went to the
    // background, so a MANUAL pause survives re-entry (moon's 2026-11-07:
    // ON_RESUME used to play() unconditionally, restarting a video the
    // user had paused on purpose). playWhenReady is the user's intent:
    // false when they paused, true when it was playing (even while
    // buffering).
    var wasPlayingBeforePause by remember { mutableStateOf(false) }

    // Release on lifecycle destroy / dispose.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    wasPlayingBeforePause = player.playWhenReady
                    player.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (wasPlayingBeforePause) player.play()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Final save: barely-started (<10s) or nearly finished (>=90%,
            // e.g. credits) clears the resume position — Kodi-style rules.
            val pos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.coerceAtLeast(0L)
            val finished = dur > 0 && pos >= dur * 9 / 10
            val finalPos = if (pos < 10_000L || finished) 0L else pos
            if (streamFileId != 0L) {
                val pct = if (dur > 0) (pos * 100 / dur).toInt() else 0
                playerCloseScope.launch(Dispatchers.IO) {
                    AppLog.i(
                        "PLAYER",
                        "closed at ${pos / 1000}s of ${dur / 1000}s ($pct%) — " +
                            if (finished) "watched to the end" else "resume position saved",
                    )
                    try {
                        // FIX 2026-11-05: use captured 'dur', NOT player.duration
                        // (ExoPlayer must be accessed on main thread only)
                        val rows = if (finalPos == 0L && !finished) {
                            db.watchProgressDao().clearResume(streamFileId, dur)
                        } else {
                            db.watchProgressDao().updatePosition(
                                streamFileId, finalPos, dur, System.currentTimeMillis(),
                            )
                        }
                        AppLog.i("PLAYER", "updatePosition: streamFileId=$streamFileId finalPos=$finalPos rowsAffected=$rows")
                    } catch (e: Exception) {
                        AppLog.e("PLAYER", "updatePosition FAILED: ${e.message}")
                    }
                    // Record the finish for stats: updatePosition clears the
                    // resume position to 0 on a finished watch, so without
                    // this the stats can never see it (moon's 2026-11-13).
                    if (finished) {
                        try {
                            db.watchProgressDao().markFinished(streamFileId, System.currentTimeMillis())
                        } catch (e: Exception) {
                            AppLog.e("PLAYER", "markFinished FAILED: ${e.message}")
                        }
                    }
                    // Auto-stop the download and delete the bytes on every
                    // close (moon's call 2026-11-02: no 90% rule — always
                    // clear). A split file stops every part's download.
                    // cancelDownload, not deleteCachedFile: delete alone
                    // never stopped the background download (TDLib source,
                    // 2026-11-25). NOT in TdByteWindow.release() — ExoPlayer
                    // closes/reopens the DataSource mid-playback and each
                    // reopen would kill the download (the 0.15.151 stall).
                    try {
                        closeFiles.forEach { f ->
                            val stopped = BackendProvider.backend
                                .cancelDownload(f.channelId, f.messageId)
                            AppLog.i(
                                "PLAYER",
                                "closed — TDLib download stopped for '${f.fileName}' " +
                                    if (stopped) "and copy dropped" else "NOT stopped (backend said no)",
                            )
                        }
                    } catch (e: Exception) { /* never break close */ }
                }
            }
            // Delete the player chunks on close (moon's rule: BOTH caches
            // cleared on every player close). Runs for EVERY file, including
            // unmatched ones (streamFileId 0) — closeTargets falls back to
            // the tdfile:// URI for those. A split file clears every part.
            // This used to happen in TdByteWindow.release(), but ExoPlayer
            // closes/reopens the DataSource during playback and each reopen
            // wiped the buffer (the 0.15.151 stall — moon's log showed the
            // 11 MB window deleted on every reopen). Now release() only
            // closes handles.
            val targets = closeTargets
            playerCloseScope.launch(Dispatchers.IO) {
                targets.forEach { (ch, msg) ->
                    try {
                        TdStreamCache.clearFile(context, ch, msg)
                    } catch (e: Exception) { /* never break close */ }
                }
                // Sweep instant-play leftovers: warmed chunks of titles
                // never played (see StreamWarmer). The played file's own
                // chunks are already gone above; this drops the rest so
                // warmed bytes never linger past the next playback.
                try {
                    TdStreamCache.clearWarmed(context)
                } catch (e: Exception) { /* never break close */ }
                // Storage janitor (moon's 2026-11-20): after every close,
                // drop an overgrown stream cache and sweep server-served
                // files gone idle.
                try {
                    StorageJanitor.maybeAutoClean(context)
                    // Clear everything this playback left on the phone
                    // (moon's ask 2026-11-20). The per-file deletes above
                    // only reach files the library maps to a message, so
                    // TDLib's own cache is trimmed as well — otherwise the
                    // folder kept growing past what any clear could reach.
                    StorageJanitor.clearPlaybackCache(context)
                    ServedFiles.maybeSweep()
                } catch (e: Exception) { /* never break close */ }
            }
            // Phone/ZIP subtitle cache copy dies with the player
            // (moon's ask 2026-12-14): extracted subtitles must not fill
            // phone storage after watching.
            val phoneSubDir = java.io.File(context.cacheDir, "phone-subtitles")
            playerCloseScope.launch(Dispatchers.IO) {
                try {
                    phoneSubDir.listFiles()?.forEach { it.delete() }
                    AppLog.i("PLAYER", "closed — phone subtitle cache cleared")
                } catch (e: Exception) { /* never break close */ }
            }
            player.release()
        }
    }

    // Continuous tap-seek feedback: two taps show 10, then each extra tap
    // adds 10 (20, 30...). Arrows, not +10s/-10s (moon's 2026-11-14).
    var seekFeedback by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var seekRippleKey by remember { mutableIntStateOf(0) }
    var lastSeekTapTime by remember { mutableStateOf(0L) }
    var seekTapCount by remember { mutableStateOf(0) }
    var holdSpeedActive by remember { mutableStateOf(false) }
    // Double-tap timing (moon's 2026-11-16): the stock 300ms window was
    // too tight for his relaxed double-taps, so they counted as two
    // single taps and woke the UI instead of seeking.
    // Horizontal swipe-to-seek (moon's pick 2026-11-10): drag across the
    // video to move, target time shown live, seek lands on release.
    // Pair = target position ms, delta ms from where the drag started.
    var swipeSeekPreview by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    // Video trimmer (moon's pick 2026-11-10): mark a start and an end
    // while watching, save just that range as a new clip. The cut runs
    // in the background (see VideoTrimmer) and lands in Downloads.
    var showTrimPanel by remember { mutableStateOf(false) }
    // Trim split layout (moon's pick 2026-12-07): same shrink animation
    // as Subtitles, with the trim panel beside the player instead of over
    // it. The panel stays mounted while closing so it slides out smoothly.
    val trimPanelWidth = 300.dp
    val trimPanelReserveWidth = 316.dp
    var trimPanelMounted by remember { mutableStateOf(false) }
    val trimPanelProgress = remember { Animatable(0f) }
    LaunchedEffect(showTrimPanel) {
        if (showTrimPanel) {
            trimPanelMounted = true
            trimPanelProgress.animateTo(
                1f,
                tween(durationMillis = 340, easing = FastOutSlowInEasing),
            )
            resyncVideoSurface()
        } else if (trimPanelMounted) {
            trimPanelProgress.animateTo(
                0f,
                tween(durationMillis = 300, easing = FastOutSlowInEasing),
            )
            trimPanelMounted = false
            resyncVideoSurface()
        }
    }
    var trimStartMs by remember { mutableStateOf<Long?>(null) }
    var trimEndMs by remember { mutableStateOf<Long?>(null) }
    var trimSaving by remember { mutableStateOf(false) }
    var trimProgress by remember { mutableFloatStateOf(0f) }
    // Loop preview (moon's pick 2026-11-10): while on, the marked range
    // plays on repeat so the cut can be checked before saving.
    var trimLoop by remember { mutableStateOf(false) }
    // Nudge step (moon's pick 2026-11-11): false = 1 second per tap,
    // true = 1 frame (~33ms) per tap. Toggled from the panel header.
    var trimStepFrame by remember { mutableStateOf(false) }
    // Live trim preview seeking: dragging a trim handle or the seekbar
    // moves the video frame with the finger, throttled so a network
    // stream is not flooded with seek requests.
    var trimRangeDragging by remember { mutableStateOf(false) }
    var trimPreviewTargetMs by remember { mutableStateOf<Long?>(null) }
    var lastTrimPreviewSeekAt by remember { mutableLongStateOf(0L) }

    fun previewTrimSeek(targetMs: Long, force: Boolean = false) {
        val target = targetMs.coerceIn(0L, player.duration.coerceAtLeast(0L))
        trimPreviewTargetMs = target
        val now = System.currentTimeMillis()
        // Do not flood a network stream with overlapping preview seeks:
        // while one seek is buffering, remember the latest target and
        // land on it when the drag finishes.
        if (!force && player.playbackState == Player.STATE_BUFFERING) return
        if (force || now - lastTrimPreviewSeekAt >= 250L) {
            lastTrimPreviewSeekAt = now
            player.seekTo(target)
        }
    }

    /** Preview play/pause: first tap starts the loop from the trim start,
     * pause keeps the loop armed, resume continues inside the range. */
    fun toggleTrimPreview() {
        val start = trimStartMs
        val end = trimEndMs
        if (start == null || end == null || end <= start) {
            MsToast.show("Set a start and an end first")
            return
        }
        if (trimLoop && player.isPlaying) {
            player.pause()
            return
        }
        if (trimLoop) {
            if (player.currentPosition !in start until end) {
                player.seekTo(start)
            }
            player.play()
            return
        }
        trimLoop = true
        player.seekTo(start)
        player.play()
    }

    /** Nudge one trim mark by the current step (moon's pick 2026-11-11).
     * Clamped so start stays before end and both stay inside the video.
     * Seeks the playhead to the new mark so the frame is visible right away.
     * Declared AFTER the trim state above — a local fun can only see
     * state declared before it in this scope. */
    fun nudgeTrimMark(isStart: Boolean, dir: Int) {
        val stepMs = if (trimStepFrame) 33L else 1000L
        val delta = stepMs * dir
        // player.duration (not the `duration` state — that is declared
        // later in this scope, so it is not visible here).
        val dur = player.duration.coerceAtLeast(0L)
        if (isStart) {
            val cur = trimStartMs ?: return
            val end = trimEndMs ?: dur
            val newStart = (cur + delta).coerceIn(0L, (end - 1L).coerceAtLeast(0L))
            trimStartMs = newStart
            player.seekTo(newStart)
        } else {
            val cur = trimEndMs ?: return
            val start = trimStartMs ?: 0L
            val newEnd = (cur + delta).coerceIn(start + 1L, dur)
            trimEndMs = newEnd
            player.seekTo(newEnd)
        }
    }

    /** Apply a dragged range from the trim drawer slider (moon's pick
     * 2026-11-11 — side drawer). Dragging a handle sets that mark (even
     * when it was unset). Keeps at least 1ms between the marks and both
     * inside the video; ignores a change that would break that at an edge.
     * Uses player.duration (the `duration` state is declared later). */
    fun applyTrimRange(range: ClosedFloatingPointRange<Float>) {
        val dur = player.duration.coerceAtLeast(0L)
        if (dur <= 0L) return
        val oldS = trimStartMs ?: 0L
        val oldE = trimEndMs ?: dur
        var s = range.start.roundToLong().coerceIn(0L, dur)
        var e = range.endInclusive.roundToLong().coerceIn(0L, dur)
        if (e <= s) {
            if (s != oldS) e = (s + 1L).coerceAtMost(dur)
            else s = (e - 1L).coerceAtLeast(0L)
            if (e <= s) return
        }
        trimStartMs = s
        trimEndMs = e
        trimRangeDragging = true
        // Live preview: follow whichever handle is being dragged.
        val previewTarget = when {
            s != oldS -> s
            e != oldE -> e
            else -> trimPreviewTargetMs ?: s
        }
        previewTrimSeek(previewTarget)
    }

    /** After a slider drag ends, land exactly on the dragged handle. */
    fun finishTrimRange() {
        trimRangeDragging = false
        val target = trimPreviewTargetMs ?: trimStartMs ?: return
        previewTrimSeek(target, force = true)
    }

    /** Save the marked trim range as a clip in Downloads (moon's pick 2026-11-10).
     * Declared AFTER the trim state above — a local fun can only see
     * state declared before it in this scope. */
    fun saveTrimClip() {
        val start = trimStartMs
        val end = trimEndMs
        val file = currentFile
        if (trimSaving) return
        if (start == null || end == null) {
            MsToast.show("Set a start and an end first")
            return
        }
        if (end <= start) {
            MsToast.show("Set an end after the start")
            return
        }
        if (file == null || file.fileSize <= 0L) {
            MsToast.show("Can't trim this stream")
            return
        }
        // Split files can't be trimmed yet: the trimmer reads byte ranges
        // from one Telegram file, but the joined stream spans several
        // parts (moon's 2026-11-15).
        if (SplitFiles.sequenceFor(orderedFiles, file).size > 1) {
            MsToast.show("Can't trim split files yet")
            return
        }
        trimSaving = true
        trimProgress = 0f
        MsToast.show("Saving clip…")
        ioScope.launch(Dispatchers.IO) {
            val uri = VideoTrimmer.trimToDownloads(
                context = context,
                backend = BackendProvider.backend,
                channelId = file.channelId,
                messageId = file.messageId,
                fileSize = file.fileSize,
                fileName = file.fileName,
                startMs = start,
                endMs = end,
                onProgress = { p -> trimProgress = p },
            )
            withContext(Dispatchers.Main) {
                trimSaving = false
                trimProgress = 0f
                if (uri != null) {
                    MsToast.show("Clip saved to Downloads")
                    AppLog.i("PLAYER", "Trim saved: $uri")
                    showTrimPanel = false
                    trimLoop = false
                    trimStartMs = null
                    trimEndMs = null
                } else {
                    MsToast.show("Couldn't save the clip")
                }
            }
        }
    }
    // Auto-hide the feedback after 1s.
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(1000)
            seekFeedback = null
            seekTapCount = 0
        }
    }
    // Controls visibility state.
    var controlsVisible by remember { mutableStateOf(true) }
    // Lock state (mpvex-style, moon's pick 2026-11-02): when locked, all
    // controls hide and only the slide-to-unlock pill appears on tap.
    var controlsLocked by remember { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    // Display aspect of the current video. The subtitle split layout uses
    // it to shrink the player stage to the frame shape, keeping captions
    // on the picture instead of in the black area below it.
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    // Set when playback reaches the end (auto-play next reads this).
    var isEnded by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var bufferFrac by remember { mutableFloatStateOf(0f) }
    // Playback state UI (moon's bug 2026-11-02: black screen, no feedback).
    var isBuffering by remember { mutableStateOf(true) }
    var playerError by remember { mutableStateOf<String?>(null) }
    // Buffering loader: delay 800ms so quick seeks do not flicker it.
    // Rendered inside the player stage below, so in subtitle/trim split
    // layouts it centres on the shrunk player instead of the full screen.
    var showBufferLoader by remember { mutableStateOf(false) }
    LaunchedEffect(isBuffering) {
        if (isBuffering) {
            delay(800)
            if (isBuffering) showBufferLoader = true
        } else {
            showBufferLoader = false
        }
    }

    // Log what we're about to play (source + path, no query).
    LaunchedEffect(playUri) {
        val portPart = if (playUri.port != -1) ":${playUri.port}" else ""
        val where = if (playUri.scheme == TdStreamUri.SCHEME) {
            "Telegram (direct, low-storage window)"
        } else {
            "${playUri.host}$portPart${playUri.path}"
        }
        AppLog.i("PLAYER", "Opening \"$title\" — $where")
    }

    // Poll position/duration.
    LaunchedEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) resyncVideoSurface()
            }
            // Video size (moon's 2026-11-15): log every size the player
            // reports, so the next device test shows whether the narrow
            // strip was a wrong size or a stale surface — and re-sync the
            // surface on each report so a late size still lands promptly.
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val rotated = videoSize.unappliedRotationDegrees == 90 ||
                        videoSize.unappliedRotationDegrees == 270
                    val displayWidth = if (rotated) videoSize.height else videoSize.width
                    val displayHeight = if (rotated) videoSize.width else videoSize.height
                    videoAspectRatio = (
                        displayWidth * videoSize.pixelWidthHeightRatio / displayHeight
                        ).coerceIn(0.25f, 4f)
                }
                AppLog.i(
                    "PLAYER",
                    "Video size: ${videoSize.width}x${videoSize.height} " +
                        "(rot ${videoSize.unappliedRotationDegrees}, " +
                        "px ${videoSize.pixelWidthHeightRatio})",
                )
                applyResizeMode()
                resyncVideoSurface()
            }
            override fun onRenderedFirstFrame() {
                AppLog.i("PLAYER", "First frame rendered")
                resyncVideoSurface()
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    duration = player.duration.coerceAtLeast(0L)
                    isBuffering = false
                    playerError = null
                } else if (state == Player.STATE_BUFFERING) {
                    isBuffering = true
                }
                // Auto-play next (moon's 2026-11-07): track ENDED so the
                // auto-play effect below can start the next episode.
                isEnded = (state == Player.STATE_ENDED)
            }
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                // Save the spot the moment the user seeks (moon's
                // 2026-11-07: the 5s loop alone could lose the spot if
                // the player closed right after a seek). Covers every
                // seek path at once — seekbar, ±10s buttons, double-tap.
                // Only real seeks, and only past 10s (same rule as the
                // 5s loop); the close handler still does the final save.
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    if (streamFileId != 0L && pos > 10_000L) {
                        ioScope.launch(Dispatchers.IO) {
                            try {
                                db.watchProgressDao().updatePosition(
                                    streamFileId, pos, dur, System.currentTimeMillis(),
                                )
                            } catch (e: Exception) { /* never break playback */ }
                        }
                    }
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                val raw = "${error.errorCodeName}: ${error.message}"
                // Offline mid-playback (moon 2026-12-17): a network
                // timeout while internet is off is not a file error —
                // keep the buffering/no-internet screen and auto-retry
                // when connection returns, no error screen.
                if (!com.moon.moonstream.util.isOnline(context) &&
                    (raw.contains("NETWORK", ignoreCase = true) ||
                        raw.contains("IO_", ignoreCase = true))
                ) {
                    AppLog.w("PLAYER", "Network error while offline, waiting: $raw")
                    isBuffering = true
                    val pos = player.currentPosition
                    val handler = android.os.Handler(android.os.Looper.getMainLooper())
                    fun retryWhenOnline() {
                        if (com.moon.moonstream.util.isOnline(context)) {
                            player.seekTo(pos)
                            player.prepare()
                            player.playWhenReady = true
                        } else {
                            handler.postDelayed({ retryWhenOnline() }, 3000)
                        }
                    }
                    handler.postDelayed({ retryWhenOnline() }, 3000)
                    return
                }
                AppLog.e("PLAYER", "Playback failed — $raw")
                // Friendly message for unsupported audio codecs (EAC3/Dolby).
                // The phone can't decode these in hardware; suggest switching
                // audio tracks if the file has more than one.
                playerError = if (raw.contains("audio/eac3", ignoreCase = true) ||
                    raw.contains("audio/ac3", ignoreCase = true)) {
                    "This audio format (Dolby EAC3) isn't supported by your phone. " +
                    "Try a different audio track from the Audio button — look for AAC or MP3."
                } else if (raw.contains("compressed zip", ignoreCase = true)) {
                    "This file is packed in a compressed zip, so it can't stream. " +
                    "Extract the video out of the zip first to watch it."
                } else {
                    raw
                }
                isBuffering = false
            }
        }
        player.addListener(listener)
        try {
            var lastDiskCheckMs = 0L
            var lastWinFrac: Float? = null
            while (true) {
                // Optimization 1 (2026-12-16): only write state when it
                // actually changes, and poll slower while controls are
                // hidden. Trim keeps 100ms; visible controls keep 500ms;
                // hidden controls use 1s (Skip/NextUp still update in time).
                val polledPosition = player.currentPosition.coerceAtLeast(0L)
                if (polledPosition != currentPosition) currentPosition = polledPosition
                val bufferedPosition = player.bufferedPosition.coerceAtLeast(0L)
                // Buffer band (moon's 2026-11-06): prefer the bytes actually
                // downloaded ahead (mpv-style) over ExoPlayer's ~50s sliver;
                // fall back to ExoPlayer for http/server streams.
                val td = TdDataSource.current
                // Disk check off the main thread (moon's 2026-11-16 freeze
                // after a backward seek): downloadedAheadFraction stats
                // chunk files, and after a backward seek it scans over
                // hundreds of evicted chunks — disk I/O in a 500ms loop
                // on the UI thread. The values are captured first so the
                // IO switch only carries plain numbers.
                val posNow = currentPosition
                val durNow = duration
                // Disk check cadence: 500ms while controls/trim are
                // visible, 2s while controls are hidden (the buffer band
                // is not on screen then).
                val controlsOnScreen = controlsVisible || sheet != null || showTrimPanel
                val nowMs = System.currentTimeMillis()
                val diskIntervalMs = if (controlsOnScreen) 500L else 2_000L
                if (td == null) {
                    lastWinFrac = null
                } else if (nowMs - lastDiskCheckMs >= diskIntervalMs) {
                    lastDiskCheckMs = nowMs
                    lastWinFrac = withContext(Dispatchers.IO) {
                        td.downloadedAheadFraction(posNow, durNow)
                    }
                }
                val winFrac = lastWinFrac
                val exoFrac = if (duration > 0L) {
                    (bufferedPosition.toFloat() / duration).coerceIn(0f, 1f)
                } else 0f
                val posFrac = if (duration > 0L) {
                    (currentPosition.toFloat() / duration).coerceIn(0f, 1f)
                } else 0f
                val newBufferFrac = (winFrac ?: exoFrac).coerceAtLeast(posFrac).coerceIn(0f, 1f)
                if (kotlin.math.abs(newBufferFrac - bufferFrac) > 0.0005f) {
                    bufferFrac = newBufferFrac
                }
                if (duration <= 0L) {
                    val polledDuration = player.duration.coerceAtLeast(0L)
                    if (polledDuration != duration) duration = polledDuration
                }
                delay(
                    when {
                        showTrimPanel -> 100L
                        controlsOnScreen -> 500L
                        else -> 1_000L
                    },
                )
            }
        } finally {
            player.removeListener(listener)
        }
    }

    // Auto-hide controls after 3s. Skipped while the trim panel is open
    // (moon's bug 2026-11-10: the trimmer vanished after a few seconds
    // like the normal UI — while trimming, the panel must stay put).
    LaunchedEffect(
        controlsVisible, isPlaying, showTrimPanel, sheet,
        abExpanded, screenshotExpanded,
    ) {
        if (controlsVisible && isPlaying && !controlsLocked && !showTrimPanel &&
            !subsPanelMounted && !abExpanded && !screenshotExpanded
        ) {
            delay(3000)
            controlsVisible = false
        }
    }

    // Keep notification/navigation bars hidden while video is playing.
    // Re-apply when playback starts and when controls auto-hide, in case
    // rotation or a transient swipe left the shade/bars showing.
    LaunchedEffect(isPlaying, controlsVisible) {
        if (isPlaying) hideSystemBars()
    }

    // A-B loop: once both points are set, jump back to A at B.
    LaunchedEffect(abStartMs, abEndMs) {
        val start = abStartMs ?: return@LaunchedEffect
        val end = abEndMs ?: return@LaunchedEffect
        if (end <= start) return@LaunchedEffect
        while (true) {
            delay(100)
            if (player.isPlaying && player.currentPosition >= end) {
                player.seekTo(start)
            }
        }
    }

    // Trim loop preview (moon's pick 2026-11-10): while armed, the marked
    // range plays on repeat. Starting, pausing and resuming are handled by
    // toggleTrimPreview; this loop only jumps back to the start when a
    // playing preview reaches the end. It reads the latest marks each
    // tick, so moving a mark does not restart or force-play the preview,
    // and it stays out of the way while a handle is being dragged.
    LaunchedEffect(trimLoop) {
        if (!trimLoop) return@LaunchedEffect
        while (true) {
            delay(100)
            val start = trimStartMs
            val end = trimEndMs
            if (start == null || end == null || end <= start) {
                trimLoop = false
                break
            }
            if (!trimRangeDragging && player.isPlaying &&
                player.currentPosition >= end
            ) {
                player.seekTo(start)
            }
        }
    }

    // Unlock pill auto-hides after 2s (mpvex-style).
    LaunchedEffect(showUnlockPill) {
        if (showUnlockPill) {
            delay(2000)
            showUnlockPill = false
        }
    }

    // Tap the right timer to toggle total ↔ remaining (mpvex pattern).
    var showRemaining by remember { mutableStateOf(false) }

    // Saved resume position for the Resume button (moon's pick 2026-11-02).
    var savedResumePos by remember { mutableStateOf(0L) }
    LaunchedEffect(mediaId, streamFileId) {
        savedResumePos = withContext(Dispatchers.IO) {
            try {
                if (streamFileId != 0L) {
                    db.watchProgressDao().get(mediaId, streamFileId)?.positionMs ?: 0L
                } else 0L
            } catch (e: Exception) { 0L }
        }
    }

    // Next-up card: last 30s, only when a next episode exists.
    val nextUpFile = nextGroup?.files?.firstOrNull()
    val showNextUp = nextUpFile != null && !nextUpDismissed &&
        duration > 60_000L && duration - currentPosition in 1..30_000L
    val nextUpSecs = ((duration - currentPosition) / 1000).toInt().coerceAtLeast(0)

    // Auto-play next episode (moon's 2026-11-07): when the video ends,
    // start the next episode by itself — unless the user hid the NextUp
    // card. The card already counts down ("Starting in Xs"); reaching 0
    // is the video ending, so this fires right then. Movies and last
    // episodes have no next file, so nothing happens for them.
    LaunchedEffect(isEnded) {
        if (!isEnded) return@LaunchedEffect
        val next = nextUpFile
        if (next != null && !nextUpDismissed) {
            AppLog.i("PLAYER", "Auto-playing next episode: ${next.fileName}")
            switchEpisode(next)
        }
    }

    // Show poster for the NextUp card (2026-11-14 redesign): the next
    // episode is the same show, so the show poster is the right thumb.
    var posterUrl by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(mediaId) {
        if (mediaId == 0L) return@LaunchedEffect
        posterUrl = try {
            withContext(Dispatchers.IO) { db.mediaDao().getById(mediaId)?.posterUrl }
        } catch (e: Exception) { null }
    }

    // Skip-segment data (moon's request 2026-11-02): fetched once per
    // episode — Anime -> AniSkip, then Anime Skip (both need the
    // AniList id; Anime Skip also needs its client id in Settings ->
    // Metadata). Series/movies -> IntroDB, then SkipDB (both need the
    // IMDb id; SkipDB needs no key). No manual fallback — no API data
    // = no button. Lives up here (not next to the Skip button) so the
    // seekbar can draw the segment markers too (2026-11-14 redesign).
    var skipTimes by remember { mutableStateOf<AniSkip.SkipTimes?>(null) }
    var introSegs by remember { mutableStateOf<IntroDb.Segments?>(null) }
    var skipSource by remember { mutableStateOf<String?>(null) }
    var skipFetched by remember { mutableStateOf(false) }

    // Fetch skip data once per episode.
    // Race fix (moon's bug 2026-11-09, Alice in Borderland S1E1): the file
    // list loads from the DB a moment AFTER the player opens (it starts
    // empty), so the first run saw season/episode null and skipped the
    // fetch — and skipFetched then blocked the retry once the list
    // arrived. So wait for the list: return WITHOUT marking fetched, and
    // the effect re-runs when filesLoaded flips true.
    LaunchedEffect(mediaId, currentGroup?.episode, filesLoaded) {
        if (skipFetched) return@LaunchedEffect
        if (!filesLoaded) return@LaunchedEffect
        skipFetched = true
        // Season/episode fallback chain (moon's fix 2026-11-04): currentGroup
        // can be null (e.g. movies have no season/episode), so fall back to
        // the stream file's own values from the DB.
        val season = currentGroup?.season ?: currentFile?.season
        val ep = currentGroup?.episode ?: currentFile?.episode
        val media = try {
            withContext(Dispatchers.IO) { db.mediaDao().getById(mediaId) }
        } catch (e: Exception) { null }
        val isAnime = media?.type == "anime"
        val isMovie = media?.type == "movie"
        // Anime → AniSkip via AniList ID (mapped from Kitsu at index),
        // then Anime Skip when AniSkip has no opening. A provider wins
        // when it has ANY skippable segment (intro, ending, recap,
        // preview) — not just an intro (moon's 2026-11-10: an episode
        // with only an ending must not be discarded).
        if (isAnime && ep != null && !media?.anilistId.isNullOrBlank()) {
            val durSecs = duration.coerceAtLeast(1L) / 1000
            val aniskip = AniSkip.getSkipTimes(media!!.anilistId!!, ep, durSecs)
            if (aniskip != null && (aniskip.opEnd != null || aniskip.edEnd != null || aniskip.recapEnd != null)) {
                skipTimes = aniskip
                skipSource = "AniSkip"
            } else {
                val clientId = ScanPrefs.getAnimeSkipClientId(context)
                val animeskip = AnimeSkip.getSkipTimes(media.anilistId!!, season, ep, clientId)
                if (animeskip != null && (animeskip.opEnd != null || animeskip.edEnd != null || animeskip.recapEnd != null || animeskip.previewEnd != null)) {
                    skipTimes = AniSkip.SkipTimes(animeskip.opStart, animeskip.opEnd, animeskip.edStart, animeskip.edEnd, animeskip.recapStart, animeskip.recapEnd, animeskip.previewStart, animeskip.previewEnd)
                    skipSource = "AnimeSkip"
                }
            }
            return@LaunchedEffect
        }
        // Series/movies → IntroDB via IMDb ID, then SkipDB when IntroDB
        // has no segment at all. Same "any segment wins" rule: an
        // IntroDB answer with only an outro must not fall through and
        // lose it.
        val imdb = media?.imdbId
        if (!imdb.isNullOrBlank()) {
            if (!isMovie && (season == null || ep == null)) {
                // Can't query IntroDB for TV without season+episode —
                // it would 400. Log why instead of a silent failure.
                AppLog.i("PLAYER", "Skip: no season/episode for series, IntroDB skipped (S=$season E=$ep)")
            } else {
                val introdb = IntroDb.getSegments(
                    imdbId = imdb,
                    season = if (isMovie) null else season,
                    episode = if (isMovie) null else ep,
                    isMovie = isMovie,
                )
                if (introdb != null && (introdb.introEndSec != null || introdb.outroEndSec != null)) {
                    introSegs = introdb
                    skipSource = "IntroDB"
                } else {
                    val skipdb = SkipDb.getSegments(
                        imdbId = imdb,
                        season = if (isMovie) null else season,
                        episode = if (isMovie) null else ep,
                        isMovie = isMovie,
                    )
                    if (skipdb != null && (skipdb.introEndSec != null || skipdb.outroEndSec != null || skipdb.recapEndSec != null || skipdb.previewEndSec != null)) {
                        introSegs = IntroDb.Segments(skipdb.introStartSec, skipdb.introEndSec, skipdb.outroStartSec, skipdb.outroEndSec, skipdb.recapStartSec, skipdb.recapEndSec, skipdb.previewStartSec, skipdb.previewEndSec)
                        skipSource = "SkipDB"
                    }
                }
            }
        } else {
            AppLog.i("PLAYER", "Skip: no anilistId/imdbId, no button")
        }
    }

    // One Skip button for EVERY skippable segment (moon's 2026-11-10):
    // intro, ending/outro, recap, preview — the label follows whichever
    // segment the playhead is inside. The data already came from the
    // APIs above; this just turns it into one list in play order.
    // A segment is kept only when it has a real end after its start.
    val skipSegments = remember(skipTimes, introSegs) {
        fun seg(startSec: Double?, endSec: Double?, label: String): SkipSegment? {
            val s = startSec?.let { (it * 1000).toLong() } ?: return null
            val e = endSec?.let { (it * 1000).toLong() } ?: return null
            if (e <= s) return null
            return SkipSegment(s, e, label)
        }
        buildList {
            skipTimes?.let { t ->
                seg(t.opStart, t.opEnd, "Skip Intro")?.let { add(it) }
                seg(t.edStart, t.edEnd, "Skip Ending")?.let { add(it) }
                seg(t.recapStart, t.recapEnd, "Skip Recap")?.let { add(it) }
                seg(t.previewStart, t.previewEnd, "Skip Preview")?.let { add(it) }
            }
            introSegs?.let { g ->
                seg(g.introStartSec, g.introEndSec, "Skip Intro")?.let { add(it) }
                seg(g.outroStartSec, g.outroEndSec, "Skip Outro")?.let { add(it) }
                seg(g.recapStartSec, g.recapEndSec, "Skip Recap")?.let { add(it) }
                seg(g.previewStartSec, g.previewEndSec, "Skip Preview")?.let { add(it) }
            }
        }.sortedBy { it.startMs }
    }
    // Show ONLY while the playhead is inside a segment. No data = no button.
    val currentSegment = skipSegments.firstOrNull { currentPosition in it.startMs until it.endMs }
    val showSkip = currentSegment != null && !controlsLocked

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(
                sheet, controlsLocked, showTrimPanel, subsPanelMounted,
                splitSheet, trimPanelMounted, holdToSpeed, holdSpeed,
            ) {
                // Custom tap detection (moon's 2026-11-16): the stock
                // detectTapGestures only counts two taps as a double-tap
                // within ~300ms — moon's relaxed double-taps are slower
                // than that, so they counted as two single taps: the UI
                // woke up and no seek happened. This waits up to 650ms
                // for the second tap instead. Tradeoff: a lone single tap
                // toggles the controls after that wait instead of at once.
                // Once seeking starts, extra taps on the same side keep
                // adding 10s without needing new tap pairs, so a slower
                // extra tap cannot fall through as a UI-toggle single tap.
                awaitEachGesture {
                    val firstDown = awaitFirstDown()
                    // Subtitle split keeps pause/double-tap seek on the
                    // shrunk player (moon's 2026-12-12 ask). Other split
                    // layouts and taps over the panel do nothing here.
                    val subtitleSplit = subsPanelMounted &&
                        splitSheet == PlayerSheet.SUBS
                    val stageWidthPx = size.width - 360.dp.toPx()
                    if (subsPanelMounted && firstDown.position.x < stageWidthPx) {
                        val targetHeight = if (subtitleSplit) {
                            stageWidthPx * size.height / size.width
                        } else {
                            stageWidthPx / videoAspectRatio
                        }.coerceAtMost(size.height.toFloat())
                        val stageTop = (size.height - targetHeight) / 2f
                        val stageBottom = stageTop + targetHeight
                        if (firstDown.position.y < stageTop ||
                            firstDown.position.y > stageBottom
                        ) {
                            waitForUpOrCancellation() ?: return@awaitEachGesture
                            sheet = null
                            controlsVisible = true
                            return@awaitEachGesture
                        }
                    }
                    if (trimPanelMounted ||
                        (subsPanelMounted && !subtitleSplit) ||
                        (subtitleSplit && firstDown.position.x >= stageWidthPx)
                    ) return@awaitEachGesture
                    if (controlsLocked) {
                        waitForUpOrCancellation() ?: return@awaitEachGesture
                        // Locked: tap reveals the slide-to-unlock pill at
                        // once — no double-tap to wait for while locked.
                        showUnlockPill = true
                        return@awaitEachGesture
                    }
                    // While trimming, a tap must not hide the panel
                    // (moon's bug 2026-11-10) — taps do nothing at all.
                    if (showTrimPanel) {
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    if (holdToSpeed && sheet == null) {
                        var holdStarted = false
                        var moved = false
                        var firstUpSeen = false
                        val deadline = firstDown.uptimeMillis + 450L
                        while (!firstUpSeen && !moved && !holdStarted) {
                            val remaining =
                                deadline - android.os.SystemClock.uptimeMillis()
                            if (remaining <= 0L) {
                                holdStarted = true
                                break
                            }
                            val event = withTimeoutOrNull(remaining) {
                                awaitPointerEvent()
                            }
                            if (event == null) {
                                holdStarted = true
                                break
                            }
                            val change = event.changes.firstOrNull {
                                it.id == firstDown.id
                            } ?: continue
                            if (!change.pressed) {
                                firstUpSeen = true
                            } else if (
                                (change.position - firstDown.position)
                                    .getDistance() > viewConfiguration.touchSlop
                            ) {
                                moved = true
                            }
                        }
                        if (holdStarted) {
                            val previousSpeed = player.playbackParameters.speed
                            player.setPlaybackSpeed(holdSpeed.toFloat())
                            holdSpeedActive = true
                            try {
                                waitForUpOrCancellation()
                            } finally {
                                player.setPlaybackSpeed(previousSpeed)
                                holdSpeedActive = false
                            }
                            return@awaitEachGesture
                        }
                        if (moved) {
                            waitForUpOrCancellation()
                            return@awaitEachGesture
                        }
                    } else {
                        waitForUpOrCancellation() ?: return@awaitEachGesture
                    }
                    val secondDown = withTimeoutOrNull(DOUBLE_TAP_WINDOW_MS) {
                        awaitFirstDown()
                    }
                    if (secondDown == null) {
                        if (abExpanded || screenshotExpanded) {
                            abExpanded = false
                            if (screenshotExpanded) toggleScreenshotExpanded()
                        } else if (!subtitleSplit) {
                            // Lone tap: toggle the controls. In subtitle
                            // split, keep pause visible.
                            controlsVisible = !controlsVisible
                        }
                        return@awaitEachGesture
                    }
                    val secondUp = waitForUpOrCancellation()
                        ?: return@awaitEachGesture
                    // Double-tap center = pause/play (moon's 2026-11-18,
                    // optional toggle in Settings → In-app player). Middle
                    // third pauses the moment the second tap lands; the
                    // outer thirds still seek. Off = the old halves,
                    // unchanged.
                    val tapX = secondUp.position.x
                    val tapWidth = if (subtitleSplit) stageWidthPx
                        else size.width.toFloat()
                    if (dtCenterPause && tapX >= tapWidth / 3 &&
                        tapX < tapWidth * 2 / 3
                    ) {
                        val wasPlaying = player.isPlaying
                        if (wasPlaying) player.pause() else player.play()
                        return@awaitEachGesture
                    }
                    // Continuous tap-seek: the first two taps seek 10s,
                    // then every extra tap within the window adds another
                    // 10s — 3 taps = 20s, 4 taps = 30s, and so on.
                    val forward = if (dtCenterPause) tapX >= tapWidth * 2 / 3
                        else tapX > tapWidth / 2
                    var totalSecs = 10
                    var targetPos = (player.currentPosition +
                        if (forward) totalSecs * 1000L else -totalSecs * 1000L)
                        .coerceIn(0L, player.duration.coerceAtLeast(0L))
                    player.seekTo(targetPos)
                    seekTapCount = 1
                    lastSeekTapTime = System.currentTimeMillis()
                    seekFeedback = forward to totalSecs
                    seekRippleKey++

                    while (true) {
                        withTimeoutOrNull(CONTINUOUS_TAP_WINDOW_MS) {
                            awaitFirstDown()
                        } ?: break
                        val extraUp = waitForUpOrCancellation() ?: break
                        val extraX = extraUp.position.x
                        val extraForward = when {
                            dtCenterPause && extraX < tapWidth / 3 -> false
                            dtCenterPause && extraX >= tapWidth * 2 / 3 -> true
                            dtCenterPause -> null
                            else -> extraX > tapWidth / 2
                        }
                        // A centre tap ends the seek chain without
                        // toggling the controls or pausing by accident.
                        if (extraForward == null) break
                        if (extraForward == forward) {
                            totalSecs += 10
                            targetPos = (targetPos +
                                if (forward) 10_000L else -10_000L)
                                .coerceIn(0L, player.duration.coerceAtLeast(0L))
                        } else {
                            // Opposite-side tap steps the accumulated
                            // seek back by 10s instead of waking the UI.
                            totalSecs -= 10
                            targetPos = (targetPos +
                                if (forward) -10_000L else 10_000L)
                                .coerceIn(0L, player.duration.coerceAtLeast(0L))
                        }
                        player.seekTo(targetPos)
                        seekTapCount = totalSecs / 10
                        lastSeekTapTime = System.currentTimeMillis()
                        seekFeedback = if (totalSecs > 0) forward to totalSecs else null
                        seekRippleKey++
                        if (totalSecs <= 0) break
                    }
                }
            }
            .pointerInput(sheet, controlsLocked, showTrimPanel, subsPanelMounted, trimPanelMounted) {
                // Vertical swipes: left half = brightness, right half = volume
                // (video-player style). Skipped while a sheet is open, locked,
                // or trimming (moon's bug 2026-11-10).
                detectVerticalDragGestures(
                    onDragEnd = { /* HUD hides on its own timer */ },
                    onDragCancel = { },
                ) { change, dragAmount ->
                    if (sheet == null && !subsPanelMounted && !trimPanelMounted &&
                        !controlsLocked && !showTrimPanel
                    ) {
                        change.consume()
                        // Up = increase; a full-height swipe ≈ the full range.
                        val delta = -dragAmount / 800f
                        if (change.position.x < size.width / 2f) {
                            setBrightness(brightness + delta)
                            gestureHud = GestureHud.Brightness(brightness)
                        } else {
                            // Volume fix (moon's report 2026-11-02): the old
                            // code did (delta * maxVolume).toInt(), so small
                            // swipes truncated to 0 and did nothing. Use a
                            // float accumulator for smooth steps.
                            volumeFloat = (volumeFloat + delta).coerceIn(0f, 1f)
                            val newVol = (volumeFloat * maxVolume).roundToInt()
                                .coerceIn(0, maxVolume)
                            val cur =
                                audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            if (newVol != cur) {
                                audioManager.setStreamVolume(
                                    AudioManager.STREAM_MUSIC, newVol, 0
                                )
                            }
                            gestureHud = GestureHud.Volume(volumeFloat)
                        }
                    }
                }
            }
            .pointerInput(
                sheet, controlsLocked, showTrimPanel, subsPanelMounted,
                splitSheet, trimPanelMounted,
            ) {
                // Horizontal swipes: seek (moon's pick 2026-11-10). A full
                // screen-width swipe moves 90s — small drags nudge a few
                // seconds, big drags jump. The target time shows live in
                // the centre HUD; the seek itself lands once, on release,
                // so a network stream isn't re-buffered mid-drag.
                // Skipped while a sheet is open, locked, or trimming
                // (moon's bug 2026-11-10).
                var accPx = 0f
                var startMs = 0L
                var dragAllowed = false
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val subtitleSplit = subsPanelMounted &&
                            splitSheet == PlayerSheet.SUBS
                        dragAllowed = !controlsLocked && !showTrimPanel &&
                            !trimPanelMounted &&
                            (!subsPanelMounted ||
                                (subtitleSplit &&
                                    offset.x < size.width - 360.dp.toPx()))
                        accPx = 0f
                        startMs = player.currentPosition
                        swipeSeekPreview =
                            if (dragAllowed) startMs to 0L else null
                    },
                    onDragEnd = {
                        val target = swipeSeekPreview?.first
                        swipeSeekPreview = null
                        if (target != null && dragAllowed) {
                            player.seekTo(target)
                        }
                        dragAllowed = false
                    },
                    onDragCancel = {
                        swipeSeekPreview = null
                        dragAllowed = false
                    },
                ) { change, dragAmount ->
                    if (dragAllowed) {
                        change.consume()
                        accPx += dragAmount
                        val widthPx = (
                            if (subsPanelMounted &&
                                splitSheet == PlayerSheet.SUBS
                            ) size.width - 360.dp.toPx()
                            else size.width.toFloat()
                            ).coerceAtLeast(1f)
                        val target = (startMs + (accPx / widthPx * 90_000f).toLong())
                            .coerceIn(0L, player.duration.coerceAtLeast(0L))
                        swipeSeekPreview = target to (target - startMs)
                    }
                }
            }
    ) {
        // Player stage: video + controls. For the subtitle and trim split
        // layouts it smoothly shrinks to the left and to the video frame
        // height while the panel takes the right side. Progress is read in
        // the layout phase, so the animation does not recompose the player.
        Box(
            modifier = Modifier.layout { measurable, constraints ->
                val subsProgress = subsPanelProgress.value.coerceIn(0f, 1f)
                val trimProgressValue = trimPanelProgress.value.coerceIn(0f, 1f)
                val progress = maxOf(subsProgress, trimProgressValue)
                val subsPanelPx = subsPanelWidth.toPx().roundToInt()
                val trimPanelPx = trimPanelReserveWidth.toPx().roundToInt()
                val reservedPx = (
                    subsPanelPx * subsProgress + trimPanelPx * trimProgressValue
                    ).roundToInt().coerceIn(0, constraints.maxWidth)
                val stageWidth = (constraints.maxWidth - reservedPx).coerceAtLeast(0)
                val finalReservedPx =
                    (if (subsPanelMounted) subsPanelPx else 0) +
                        (if (trimPanelMounted) trimPanelPx else 0)
                val finalStageWidth =
                    (constraints.maxWidth - finalReservedPx).coerceAtLeast(0)
                // Subtitle preview must be a scaled copy of fullscreen,
                // including Fit/Stretch/Zoom geometry. Using the video
                // aspect here made every preview look like Fit, so the
                // subtitle position changed after closing in Zoom/Stretch.
                // Other split panels keep the larger video-shaped stage.
                val subtitleSplit = subsPanelMounted &&
                    splitSheet == PlayerSheet.SUBS
                val targetHeight = minOf(
                    constraints.maxHeight,
                    if (subtitleSplit && constraints.maxWidth > 0) {
                        (
                            finalStageWidth.toFloat() *
                                constraints.maxHeight /
                                constraints.maxWidth
                            ).roundToInt()
                    } else {
                        (finalStageWidth / videoAspectRatio).roundToInt()
                    },
                )
                val stageHeight = (
                    constraints.maxHeight +
                        (targetHeight - constraints.maxHeight) * progress
                    ).roundToInt().coerceIn(0, constraints.maxHeight)
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        maxWidth = stageWidth,
                        minHeight = 0,
                        maxHeight = stageHeight,
                    )
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.placeRelative(
                        0,
                        (constraints.maxHeight - stageHeight) / 2,
                    )
                }
            }.fillMaxSize()
        ) {
        // Video surface — only once the window is landscape (see
        // surfaceReady above); a surface born in portrait shows the
        // video as a narrow center strip until playback starts.
        if (surfaceReady) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false // We draw our own Compose controls.
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        playerViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (subSpacingActive && !hasBitmapCue && currentCueText.isNotBlank()) {
            SubtitleSpacingOverlay(
                text = currentCueText,
                textSize = subTextSize,
                lineSpacing = subLineSpacing,
                letterSpacing = subLetterSpacing,
                typeface = subTypeface,
                bold = subFontBold,
                textColor = subTextColor,
                strokeOn = subStrokeOn,
                strokeColor = subStrokeColor,
                strokeWidth = subStrokeWidth,
                position = subPosition,
            )
        }

        if (controlsVisible && !controlsLocked) {
            PlayerTopBar(
                title = title,
                alpha = 1f - maxOf(
                    subsPanelProgress.value,
                    trimPanelProgress.value,
                ).coerceIn(0f, 1f),
                enabled = !showTrimPanel && !subsPanelMounted,
                showEpisodesBtn = showEpisodesBtn,
                showPlaylistBtn = showPlaylistBtn,
                trimActive = showTrimPanel,
                onClose = onClose,
                onTitle = {
                    if (showEpisodesBtn) sheet = PlayerSheet.EPISODES
                    else if (showPlaylistBtn) sheet = PlayerSheet.PLAYLIST
                },
                onEpisodes = { sheet = PlayerSheet.EPISODES },
                onPlaylist = { sheet = PlayerSheet.PLAYLIST },
                onTrim = {
                    showTrimPanel = !showTrimPanel
                    controlsVisible = true
                },
                onLock = {
                    controlsLocked = true
                    controlsVisible = false
                    showUnlockPill = true
                },
            )
        }

        if (controlsVisible && !controlsLocked && !isBuffering) {
            PlayerCenterTransport(
                isPlaying = isPlaying,
                enabled = !showTrimPanel &&
                    (!subsPanelMounted || splitSheet == PlayerSheet.SUBS),
                showSeekButtons = !subsPanelMounted,
                subsAlpha = if (
                    subsPanelMounted && splitSheet == PlayerSheet.SUBS
                ) 1f else 1f - subsPanelProgress.value.coerceIn(0f, 1f),
                trimAlpha = 1f - trimPanelProgress.value.coerceIn(0f, 1f),
                onBack10 = {
                    player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0L))
                },
                onPlayPause = { if (isPlaying) player.pause() else player.play() },
                onForward10 = {
                    player.seekTo(
                        (player.currentPosition + 10_000)
                            .coerceAtMost(duration.coerceAtLeast(0L)),
                    )
                },
            )
        }

        // Bottom cluster (mpvex-style): corner button clusters above the
        // seekbar, seekbar pinned to the bottom edge with monospace timers.
        if (controlsVisible && !controlsLocked &&
            !(subsPanelMounted && splitSheet == PlayerSheet.SUBS)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                        )
                    )
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 12.dp),
            ) {
                // Button row: left cluster (Subs, Audio) / right cluster
                // (Aspect). It fades out in the subtitle and trim split
                // layouts, while the seekbar below stays live.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = 1f - maxOf(
                                subsPanelProgress.value,
                                trimPanelProgress.value,
                            ).coerceIn(0f, 1f)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerIconButton(
                            icon = Icons.Filled.ClosedCaption,
                            subtitleIcon = true,
                            contentDescription = "Subtitles",
                            onClick = { openTrackSheet(PlayerSheet.SUBS) },
                            enabled = !showTrimPanel && !trimPanelMounted && !subsPanelMounted,
                        )
                        PlayerIconButton(
                            icon = Icons.Filled.Audiotrack,
                            contentDescription = "Audio",
                            onClick = { openTrackSheet(PlayerSheet.AUDIO) },
                            enabled = !showTrimPanel && !trimPanelMounted && !subsPanelMounted,
                        )
                        PlayerIconButton(
                            icon = Icons.Filled.Tune,
                            contentDescription = "Filters",
                            onClick = { sheet = PlayerSheet.FILTERS },
                            active = videoFilter != 0,
                            enabled = !showTrimPanel && !trimPanelMounted && !subsPanelMounted,
                        )
                        PlayerExpandablePill {
                            if (!abExpanded) {
                                PlayerPillSegment(
                                    abIcon = true,
                                    contentDescription = "A-B loop",
                                    active = abStartMs != null && abEndMs != null,
                                    enabled = !showTrimPanel && !trimPanelMounted && !subsPanelMounted,
                                    onClick = { abExpanded = true },
                                )
                            } else {
                                PlayerPillSegment(
                                    text = "A",
                                    contentDescription = "Set loop start",
                                    active = abStartMs != null,
                                    enabled = !showTrimPanel && !trimPanelMounted && !subsPanelMounted,
                                    onClick = { setAbStart() },
                                )
                                PlayerPillSegment(
                                    icon = Icons.Filled.Close,
                                    contentDescription = "Clear A-B loop",
                                    enabled = !showTrimPanel && !trimPanelMounted && !subsPanelMounted,
                                    onClick = { clearAbLoop() },
                                )
                                PlayerPillSegment(
                                    text = "B",
                                    contentDescription = "Set loop end",
                                    active = abEndMs != null,
                                    enabled = !showTrimPanel && !trimPanelMounted && !subsPanelMounted,
                                    onClick = { setAbEnd() },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Next episode (moon's pick 2026-11-02).
                        val nextFile = nextGroup?.files?.firstOrNull()
                        if (nextFile != null) {
                            PlayerIconButton(
                                icon = Icons.Filled.SkipNext,
                                contentDescription = "Next episode",
                                onClick = { switchEpisode(nextFile) },
                                enabled = !showTrimPanel && !subsPanelMounted,
                            )
                        }
                        PlayerExpandablePill {
                            if (!screenshotExpanded) {
                                PlayerPillSegment(
                                    icon = Icons.Filled.PhotoCamera,
                                    contentDescription = "Screenshot frame controls",
                                    enabled = !showTrimPanel && !subsPanelMounted,
                                    onClick = { toggleScreenshotExpanded() },
                                )
                            } else {
                                PlayerPillSegment(
                                    icon = Icons.Filled.SkipPrevious,
                                    contentDescription = "Previous frame",
                                    enabled = !showTrimPanel && !subsPanelMounted,
                                    onClick = { stepFrame(-1) },
                                )
                                PlayerPillSegment(
                                    icon = Icons.Filled.PhotoCamera,
                                    contentDescription = "Take screenshot",
                                    enabled = !showTrimPanel && !subsPanelMounted,
                                    onClick = { takeScreenshot() },
                                )
                                PlayerPillSegment(
                                    icon = Icons.Filled.SkipNext,
                                    contentDescription = "Next frame",
                                    enabled = !showTrimPanel && !subsPanelMounted,
                                    onClick = { stepFrame(1) },
                                )
                            }
                        }
                        // Aspect button shows the current mode as its label
                        // (mpvex-style stateful button).
                        Surface(
                            onClick = { cycleResize() },
                            enabled = !showTrimPanel && !subsPanelMounted,
                            shape = RoundedCornerShape(50),
                            color = MsColors.PlayerHudBg,
                            border = BorderStroke(1.dp, MsColors.PlayerHudBorder),
                            modifier = Modifier.height(42.dp).playerPressScale(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            ) {
                                Icon(
                                    Icons.Filled.AspectRatio,
                                    contentDescription = "Aspect ratio",
                                    tint = Color.White.copy(alpha = if (showTrimPanel) 0.35f else 1f),
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    resizeModes[resizeIndex].third,
                                    color = Color.White.copy(alpha = if (showTrimPanel) 0.35f else 1f),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                // Seekbar section: elapsed time — bar — total/remaining time,
                // all inside one long translucent pill matching the title and
                // player buttons (moon's pick 2026-12-07).
                // Always show the seekbar pill, even before duration is known.
                PlayerSeekbarPill(
                    currentPosition = currentPosition,
                    duration = duration,
                    bufferFrac = bufferFrac,
                    scrubMs = scrubMs,
                    showRemaining = showRemaining,
                    seekbarStyle = seekbarStyle,
                    trimStartMs = trimStartMs,
                    trimEndMs = trimEndMs,
                    skipSegments = skipSegments,
                    onSeek = { player.seekTo(it) },
                    onScrubChange = { target ->
                        scrubMs = target
                        // Live frame preview while trimming.
                        if (showTrimPanel) {
                            trimRangeDragging = target != null
                            if (target != null) previewTrimSeek(target)
                        }
                    },
                    onToggleRemaining = { showRemaining = !showRemaining },
                )
            }
        }

        PlayerFeedbackOverlays(
            gestureHud = gestureHud,
            controlsVisible = controlsVisible,
            controlsLocked = controlsLocked,
            showUnlockPill = showUnlockPill,
            onUnlock = {
                controlsLocked = false
                showUnlockPill = false
                controlsVisible = true
            },
            holdSpeedActive = holdSpeedActive,
            holdSpeed = holdSpeed,
            seekFeedback = seekFeedback,
            seekRippleKey = seekRippleKey,
            swipeSeekPreview = swipeSeekPreview,
        )

        // Next-up card (TMPlayer pattern): last 30s of an episode.
        // Hidden while controls are locked. Redesign (2026-11-14): poster
        // thumb + accent "Play now" pill, stacked above the Skip pill.
        if (showNextUp && nextUpFile != null && nextGroup != null &&
            !controlsLocked && !showTrimPanel && !subsPanelMounted
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .graphicsLayer {
                        alpha = 1f - maxOf(
                            subsPanelProgress.value,
                            trimPanelProgress.value,
                        ).coerceIn(0f, 1f)
                    }
                    .width(320.dp)
                    .padding(end = 16.dp, bottom = if (controlsVisible) 168.dp else 88.dp),
                shape = RoundedCornerShape(16.dp),
                color = MsColors.Surface,
                border = BorderStroke(1.dp, MsColors.CardBorder),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Local val: a delegated var can't be smart-cast.
                    val poster = posterUrl
                    if (poster != null) {
                        AsyncImage(
                            model = poster,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp, 72.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp, 72.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF1B2A4A), Color(0xFF05070D)),
                                    ),
                                    RoundedCornerShape(8.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                mediaTitle.firstOrNull()?.toString() ?: "?",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Up next",
                            style = MaterialTheme.typography.labelSmall,
                            color = MsColors.TextSecondary,
                        )
                        Text(
                            nextGroup.label(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MsColors.TextPrimary,
                            maxLines = 1,
                        )
                        Text(
                            "Starting in ${nextUpSecs}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MsColors.TextSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = { switchEpisode(nextUpFile) },
                                shape = RoundedCornerShape(50),
                                color = MsColors.Accent,
                                modifier = Modifier.playerPressScale(),
                            ) {
                                Text(
                                    "Play now",
                                    color = MsColors.OnAccent,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "Hide",
                                color = MsColors.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.clickable { nextUpDismissed = true },
                            )
                        }
                    }
                }
            }
        }

        // Skip pill (2026-11-14 redesign): soft translucent capsule.
        if (showSkip && !showTrimPanel && !subsPanelMounted) {
            // currentSegment is non-null here (showSkip requires it).
            val seg = currentSegment!!
            SkipPill(
                label = seg.label,
                icon = Icons.Filled.SkipNext,
                onClick = {
                    player.seekTo(seg.endMs)
                    AppLog.i("PLAYER", "Skip ${seg.label}: ${currentPosition/1000}s → ${seg.endMs/1000}s ($skipSource)")
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .graphicsLayer {
                        alpha = 1f - maxOf(
                            subsPanelProgress.value,
                            trimPanelProgress.value,
                        ).coerceIn(0f, 1f)
                    }
                    .padding(end = 16.dp, bottom = if (controlsVisible) 104.dp else 28.dp),
            )
        }

        // Resume pill (moon's request 2026-11-09): bottom-left, above the
        // seekbar, mirroring Skip on the right. Shows when there's a
        // saved spot and we're still near the start — so even if auto-resume
        // didn't jump, one tap takes him to where he left off. Hides once
        // he's at/past the spot (or taps it). Soft capsule since the
        // 2026-11-14 redesign.
        if (savedResumePos > 10_000L &&
            currentPosition < savedResumePos - 10_000L &&
            !controlsLocked && !showTrimPanel && !subsPanelMounted
        ) {
            SkipPill(
                label = "Resume ${formatTime(savedResumePos)}",
                icon = Icons.Filled.History,
                onClick = {
                    player.seekTo(savedResumePos)
                    AppLog.i("PLAYER", "Resume button: ${currentPosition / 1000}s → ${savedResumePos / 1000}s")
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .graphicsLayer {
                        alpha = 1f - maxOf(
                            subsPanelProgress.value,
                            trimPanelProgress.value,
                        ).coerceIn(0f, 1f)
                    }
                    .padding(start = 16.dp, bottom = if (controlsVisible) 104.dp else 28.dp),
            )
        }

        // Shrunk-player play/pause while the subtitle panel is open. The
        // seekbar stays live below it; expand-back lives in the subtitle
        // drawer header.
        if (subsPanelMounted) {
            Surface(
                onClick = { if (isPlaying) player.pause() else player.play() },
                shape = CircleShape,
                color = MsColors.PlayerHudBgStrong,
                border = BorderStroke(1.dp, MsColors.PlayerHudBorder),
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        alpha = subsPanelProgress.value.coerceIn(0f, 1f)
                    }
                    .size(64.dp)
                    .playerPressScale(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }

        // Buffering spinner inside the stage: full-screen normally, and
        // centred on the shrunk player in subtitle/trim split layouts.
        if (showBufferLoader && playerError == null) {
            // Offline while playing (moon 2026-12-17): say why it is
            // buffering instead of a bare spinner forever.
            var offlineNow by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                while (true) {
                    offlineNow = !com.moon.moonstream.util.isOnline(context)
                    delay(2000)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IosSpinner(
                        modifier = Modifier.size(48.dp),
                        color = Color.White,
                        size = 32.dp,
                    )
                    if (offlineNow) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "No internet connection",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Playback will resume when it returns",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        } // End player stage.

        // Trim panel beside the shrunk player (moon's pick 2026-12-07).
        // It stays mounted while closing so it slides out with the same
        // progress that expands the stage.
        if (trimPanelMounted) {
            TrimDrawer(
                startMs = trimStartMs,
                endMs = trimEndMs,
                currentMs = currentPosition,
                durationMs = duration,
                saving = trimSaving,
                progress = trimProgress,
                looping = trimLoop,
                previewPlaying = isPlaying,
                stepIsFrame = trimStepFrame,
                onToggleStep = { trimStepFrame = !trimStepFrame },
                onNudgeStart = { dir -> nudgeTrimMark(true, dir) },
                onNudgeEnd = { dir -> nudgeTrimMark(false, dir) },
                onSetStart = {
                    val end = trimEndMs ?: duration
                    trimStartMs = player.currentPosition
                        .coerceIn(0L, (end - 1L).coerceAtLeast(0L))
                },
                onSetEnd = {
                    val start = trimStartMs ?: 0L
                    trimEndMs = player.currentPosition
                        .coerceIn((start + 1L).coerceAtMost(duration), duration)
                },
                onJumpToStart = { trimStartMs?.let { player.seekTo(it) } },
                onJumpToEnd = { trimEndMs?.let { player.seekTo(it) } },
                onRangeChange = { range -> applyTrimRange(range) },
                onRangeChangeFinished = { finishTrimRange() },
                onClear = {
                    trimStartMs = null
                    trimEndMs = null
                    trimLoop = false
                    player.pause()
                },
                onClose = { showTrimPanel = false; trimLoop = false },
                onPreviewPlayPause = { toggleTrimPreview() },
                onStopPreview = {
                    trimLoop = false
                    player.pause()
                },
                onSave = { saveTrimClip() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            ((1f - trimPanelProgress.value.coerceIn(0f, 1f)) *
                                trimPanelReserveWidth.toPx()).roundToInt(),
                            0,
                        )
                    }
                    .padding(top = 8.dp, end = 8.dp, bottom = 8.dp)
                    .fillMaxHeight()
                    .width(trimPanelWidth),
            )
        }

        // Sheets: subs / audio / filters / playlist / episodes. Split
        // sheets stay mounted while the layout animates closed.
        if (sheet != null || subsPanelMounted) {
            val mode = sheet ?: splitSheet
            val isSplitSheet = true
            // Every sheet sits beside the shrunk player, including
            // Playlist (quality), Episodes/seasons and Subtitle lines.
            val isDrawer = true
            var sheetOffsetY by remember(mode) { mutableFloatStateOf(0f) }
            val sheetScroll = remember(mode) { androidx.compose.foundation.ScrollState(0) }
            // Season filter for the Episodes drawer.
            val drawerSeasons = remember(groups) {
                groups.mapNotNull { it.season }.distinct().sorted()
            }
            var drawerSeason by remember(mode, groups) {
                mutableStateOf(currentGroup?.season ?: drawerSeasons.firstOrNull())
            }
            val sheetScrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = if (isSplitSheet) {
                    // No scrim over the shrunk player: the subtitle panel
                    // owns only the right side, leaving play/pause and
                    // the seekbar tappable on the preview.
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(subsPanelWidth)
                } else {
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(
                            indication = null,
                            interactionSource = sheetScrimInteraction,
                        ) { sheet = null }
                },
                contentAlignment = if (isDrawer) Alignment.CenterEnd else Alignment.BottomCenter,
            ) {
                // Slide-in animation for drawers.
                val drawerSlide by animateFloatAsState(
                    targetValue = if (sheet != null) 1f else 0f,
                    animationSpec = tween(280),
                    label = "drawerSlide",
                )
                Column(
                    modifier = Modifier
                        .then(
                            if (isDrawer) {
                                Modifier
                                    .fillMaxHeight()
                                    .width(subsPanelWidth)
                                    .offset {
                                        val slide = if (isSplitSheet) {
                                            subsPanelProgress.value
                                        } else {
                                            drawerSlide
                                        }
                                        IntOffset(
                                            ((1f - slide) * subsPanelWidth.toPx())
                                                .roundToInt(),
                                            0,
                                        )
                                    }
                                    .background(
                                        Color(0xFF1C1C1E),
                                        RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                                    )
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 520.dp)
                                    .offset { IntOffset(0, sheetOffsetY.roundToInt()) }
                                    .background(
                                        Color(0xFF1C1C1E),
                                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                                    )
                            }
                        )
                        // NOTE: drag-to-close lives ONLY on the drag handle
                        // below (generous touch target). A sheet-wide drag
                        // detector was here before and fought the vertical
                        // scroll for the same gestures — scrolling felt stuck
                        // and the handle needed pixel-perfect touches.
                        .drawerEdgeSwipeClose(mode) {
                            sheet = null
                            controlsVisible = true
                        }
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                        ) { /* consume taps: don't dismiss */ }
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp),
                ) {
                    // Drag handle: only for bottom sheets (AUDIO). Drawers
                    // dismiss via the scrim tap.
                    if (!isDrawer) {
                    // Drag handle: full-width, 32dp-tall touch target with the
                    // visual bar centered — easy to grab, no precise aiming.
                    // The drag-to-close gesture lives here only.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        // Pulled far enough → close, else snap back.
                                        if (sheetOffsetY > 140) sheet = null
                                        else sheetOffsetY = 0f
                                    },
                                    onDragCancel = { sheetOffsetY = 0f },
                                ) { change, dragAmount ->
                                    sheetOffsetY =
                                        (sheetOffsetY + dragAmount).coerceAtLeast(0f)
                                    change.consume()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .background(
                                    Color.White.copy(alpha = 0.3f),
                                    RoundedCornerShape(2.dp),
                                ),
                        )
                    }
                    } // end if (!isDrawer) — drag handle only for bottom sheets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            when (mode) {
                                PlayerSheet.SUBS -> "Subtitles"
                                PlayerSheet.AUDIO -> "Audio"
                                PlayerSheet.PLAYLIST -> "Playlist"
                                PlayerSheet.EPISODES -> "Episodes"
                                PlayerSheet.SUBLINES -> "Subtitle lines"
                                PlayerSheet.FILTERS -> "Filters"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MsColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        PlayerIconButton(
                            icon = Icons.Filled.Close,
                            contentDescription = "Close drawer",
                            onClick = {
                                sheet = null
                                controlsVisible = true
                            },
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(sheetScroll)
                            .padding(bottom = 16.dp),
                    ) {
                    when (mode) {
                        PlayerSheet.FILTERS -> FiltersSheetContent(
                            preset = videoFilter,
                            strength = videoFilterStrength,
                            onPreset = { index ->
                                videoFilter = index
                                LanguagePrefs.setVideoFilter(context, index)
                            },
                            onStrength = { value ->
                                videoFilterStrength = value
                                LanguagePrefs.setVideoFilterStrength(context, value)
                            },
                        )
                        PlayerSheet.SUBS, PlayerSheet.AUDIO -> {
                            val forSubs = mode == PlayerSheet.SUBS
                            if (forSubs) {
                                TrackRow(
                                    label = "Off",
                                    selected = subsOff && selectedOpt == null,
                                    onClick = { selectTrack(null, true) },
                                )
                            }
                            if (trackOptions.isEmpty()) {
                                Text(
                                    "No tracks found",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MsColors.TextSecondary,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            }
                            trackOptions.forEach { opt ->
                                TrackRow(
                                    label = opt.label,
                                    selected = opt == selectedOpt,
                                    onClick = { selectTrack(opt, forSubs) },
                                )
                            }
                            // Load a subtitle file from the phone (moon's
                            // pick 2026-11-10). Subtitles only — the Audio
                            // sheet has no subtitle rows.
                            if (forSubs) {
                                TrackRow(
                                    label = if (externalSub != null)
                                        "Phone file: ${externalSub!!.fileName}"
                                    else "Browse subtitle files…",
                                    selected = false,
                                    onClick = {
                                        subtitleBrowserRoots =
                                            loadSubtitleBrowserRoots(context)
                                        subtitleBrowserOpen = true
                                    },
                                )
                                // All subtitle lines (moon's pick 2026-11-10):
                                // jump to a moment by its dialogue.
                                TrackRow(
                                    label = "All lines…",
                                    selected = false,
                                    onClick = { openSubLines() },
                                )
                            }
                            // Subtitle delay (moon's pick 2026-11-02): ±250ms steps.
                            if (forSubs) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Delay",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MsColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MsOutlinePill(
                                        text = "−250ms",
                                        onClick = { adjustDelay(-250) },
                                        fontSize = 13,
                                        // Compact padding: the default 14dp
                                        // vertical padding needs ~46dp, and
                                        // forcing height(36.dp) on it clipped
                                        // the text (moon's 2026-11-10).
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                    Text(
                                        formatDelay(delayMs),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MsColors.TextPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(80.dp),
                                    )
                                    MsOutlinePill(
                                        text = "+250ms",
                                        onClick = { adjustDelay(250) },
                                        fontSize = 13,
                                        // Compact padding, same as above.
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                                // Sync (moon's pick 2026-12-09): tap when
                                // a line starts, or pick the exact line
                                // heard from the ten lines around now.
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MsOutlinePill(
                                        text = "Tap to sync",
                                        onClick = { startSubtitleSync(pickLine = false) },
                                        enabled = !syncLoading,
                                        fontSize = 14,
                                        contentPadding = PaddingValues(
                                            horizontal = 12.dp,
                                            vertical = 10.dp,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                    MsOutlinePill(
                                        text = "Pick line",
                                        onClick = { startSubtitleSync(pickLine = true) },
                                        enabled = !syncLoading,
                                        fontSize = 14,
                                        contentPadding = PaddingValues(
                                            horizontal = 12.dp,
                                            vertical = 10.dp,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text(
                                    "Tap when a line starts, or pick the line you heard.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MsColors.TextSecondary,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                                if (syncLoading && syncPickMode) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        IosSpinner()
                                    }
                                }
                                val pickedCues = syncCues
                                val syncAnchor = syncAnchorMs
                                if (pickedCues != null && syncAnchor != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "Line heard at ${formatTime(syncAnchor)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MsColors.TextSecondary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        MsOutlinePill(
                                            text = "Cancel",
                                            onClick = { clearSubtitleSync(resume = true) },
                                            fontSize = 13,
                                            contentPadding = PaddingValues(
                                                horizontal = 12.dp,
                                                vertical = 8.dp,
                                            ),
                                        )
                                    }
                                    pickedCues.forEach { cue ->
                                        val isNearest = cue == pickedCues.minByOrNull {
                                            kotlin.math.abs(it.startMs - syncAnchor)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { applySubtitleSync(cue) }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                formatTime(cue.startMs),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                ),
                                                color = if (isNearest) MsColors.Accent
                                                else MsColors.TextSecondary,
                                                modifier = Modifier.width(64.dp),
                                            )
                                            Text(
                                                cue.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isNearest) MsColors.Accent
                                                else MsColors.TextPrimary,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                SubtitleAppearanceSection(
                                    subTextSize = subTextSize,
                                    subLetterSpacing = subLetterSpacing,
                                    subLineSpacing = subLineSpacing,
                                    subFont = subFont,
                                    subFontBold = subFontBold,
                                    subStrokeOn = subStrokeOn,
                                    subStrokeWidth = subStrokeWidth,
                                    subTextColor = subTextColor,
                                    subStrokeColor = subStrokeColor,
                                    subPosition = subPosition,
                                    onApplyMpvrx = {
                                        subFont = "condensed"; SubDelayPrefs.setFont(context, "condensed")
                                        subFontBold = false; SubDelayPrefs.setFontBold(context, false)
                                        subTextSize = 0.058f; SubDelayPrefs.setTextSize(context, mediaId, 0.058f)
                                        subLetterSpacing = 0f; SubDelayPrefs.setLetterSpacing(context, 0f)
                                        subLineSpacing = 1.12f; SubDelayPrefs.setLineSpacing(context, 1.12f)
                                        subStrokeOn = true; SubDelayPrefs.setStrokeOn(context, mediaId, true)
                                        subStrokeWidth = 0.10f; SubDelayPrefs.setStrokeWidth(context, 0.10f)
                                        subTextColor = Color.White.toArgb(); SubDelayPrefs.setTextColor(context, mediaId, subTextColor)
                                        subStrokeColor = Color.Black.toArgb(); SubDelayPrefs.setStrokeColor(context, mediaId, subStrokeColor)
                                        subPosition = 0.035f; SubDelayPrefs.setPosition(context, mediaId, 0.035f)
                                        applySubtitleStyle()
                                    },
                                    onTextSize = { subTextSize = it; SubDelayPrefs.setTextSize(context, mediaId, it); applySubtitleStyle() },
                                    onLetterSpacing = { subLetterSpacing = it; SubDelayPrefs.setLetterSpacing(context, it); applySubtitleStyle() },
                                    onLineSpacing = { subLineSpacing = it; SubDelayPrefs.setLineSpacing(context, it); applySubtitleStyle() },
                                    onFont = { subFont = it; SubDelayPrefs.setFont(context, it); applySubtitleStyle() },
                                    onBold = { subFontBold = it; SubDelayPrefs.setFontBold(context, it); applySubtitleStyle() },
                                    onStrokeOn = { subStrokeOn = it; SubDelayPrefs.setStrokeOn(context, mediaId, it); applySubtitleStyle() },
                                    onStrokeWidth = {
                                        subStrokeWidth = it; SubDelayPrefs.setStrokeWidth(context, it)
                                        if (!subStrokeOn) { subStrokeOn = true; SubDelayPrefs.setStrokeOn(context, mediaId, true) }
                                        applySubtitleStyle()
                                    },
                                    onTextColor = { subTextColor = it; SubDelayPrefs.setTextColor(context, mediaId, it); applySubtitleStyle() },
                                    onStrokeColor = { subStrokeColor = it; SubDelayPrefs.setStrokeColor(context, mediaId, it); applySubtitleStyle() },
                                    onPosition = { subPosition = it; SubDelayPrefs.setPosition(context, mediaId, it); applySubtitleStyle() },
                                )
                            }
                        }
                        PlayerSheet.PLAYLIST -> {
                            // All streams of this episode (series) / entry (movie).
                            playlistFiles.forEach { f ->
                                val isCurrent = f.id == streamFileId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            sheet = null
                                            switchEpisode(f)
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            f.quality.ifBlank {
                                                f.fileName.substringBeforeLast('.').take(40)
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isCurrent) MsColors.Accent
                                            else MsColors.TextPrimary,
                                        )
                                        if (f.fileSize > 0) {
                                            Text(
                                                formatSize(f.fileSize),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MsColors.TextSecondary,
                                            )
                                        }
                                    }
                                    if (isCurrent) {
                                        Text(
                                            "Playing",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MsColors.Accent,
                                        )
                                    }
                                }
                            }
                        }
                        PlayerSheet.EPISODES -> {
                            // Season pills (moon's pick 2026-11-02).
                            if (drawerSeasons.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    drawerSeasons.forEach { s ->
                                        val selected = s == drawerSeason
                                        Surface(
                                            onClick = { drawerSeason = s },
                                            shape = RoundedCornerShape(50),
                                            color = if (selected) MsColors.Accent
                                            else Color.White.copy(alpha = 0.12f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MsColors.Accent
                                                else Color.White.copy(alpha = 0.2f),
                                            ),
                                            modifier = Modifier.height(36.dp),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                            ) {
                                                Text(
                                                    "Season $s",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selected) Color.Black else Color.White,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            val visibleGroups = if (drawerSeason != null)
                                groups.filter { it.season == drawerSeason }
                            else groups
                            visibleGroups.forEach { g ->
                                val isCurrent = g.files.any { it.id == streamFileId }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            sheet = null
                                            switchEpisode(g.files.first())
                                        }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        g.label(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isCurrent) MsColors.Accent
                                        else MsColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isCurrent) {
                                        Text(
                                            "Playing",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MsColors.Accent,
                                        )
                                    }
                                }
                            }
                        }
                        PlayerSheet.SUBLINES -> {
                            // All subtitle lines (moon's pick 2026-11-10).
                            // Tap a line to jump to that moment; the line
                            // playing now is highlighted in Accent.
                            if (subCuesLoading) {
                                Box(
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    IosSpinner()
                                }
                            } else if (subCues.isNullOrEmpty()) {
                                Text(
                                    "No lines found in these subtitles",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MsColors.TextSecondary,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            } else {
                                val cues = subCues!!
                                cues.forEach { cue ->
                                    val isCurrent =
                                        currentPosition in cue.startMs until cue.endMs
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                sheet = null
                                                player.seekTo(cue.startMs)
                                            }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            formatTime(cue.startMs),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            color = if (isCurrent) MsColors.Accent
                                            else MsColors.TextSecondary,
                                            modifier = Modifier.width(64.dp),
                                        )
                                        Text(
                                            cue.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isCurrent) MsColors.Accent
                                            else MsColors.TextPrimary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        SubtitlePickerOverlays(
            browserOpen = subtitleBrowserOpen,
            roots = subtitleBrowserRoots,
            stack = subtitleBrowserStack,
            entries = subtitleBrowserEntries,
            loading = subtitleBrowserLoading,
            zipPicker = zipPicker,
            zipExtractingPath = zipExtractingPath,
            onAddStorage = { subtitleTreePicker.launch(null) },
            onOpenRoot = { openSubtitleBrowserRoot(it) },
            onRemoveRoot = { root ->
                subtitleBrowserRoots = removeSubtitleBrowserRoot(context, root)
            },
            onStackChange = { subtitleBrowserStack = it },
            onEntriesChange = { subtitleBrowserEntries = it },
            onLoadFolder = { loadSubtitleBrowserFolder(it) },
            onPickFile = { handlePickedSubtitleUri(it.uri, it.name) },
            onBrowserOpenChange = { subtitleBrowserOpen = it },
            onZipPickerChange = { zipPicker = it },
            onZipExtractingChange = { zipExtractingPath = it },
            onExternalSub = { track, file ->
                externalSubFileState.value?.delete()
                externalSubFileState.value = file
                externalSub = track
            },
            onZipLoaded = {
                sheet = null
                controlsVisible = true
            },
        )

        // Playback error: show what failed + retry (never a silent black).
        if (playerError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Couldn't play this file",
                        style = MaterialTheme.typography.titleMedium,
                        color = MsColors.TextPrimary,
                    )
                    Text(
                        playerError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MsColors.Bg,
                                contentColor = MsColors.TextPrimary,
                            ),
                        ) {
                            Text("Close")
                        }
                        Button(
                            onClick = {
                                playerError = null
                                isBuffering = true
                                player.prepare()
                                player.play()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MsColors.Accent,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
    }
}




/** Seekbar pill extracted from PlayerScreen (optimization 1, 2026-12-16):
 *  position polling now recomposes only this pill, not the wider player UI. */
@Composable
private fun PlayerSeekbarPill(
    currentPosition: Long,
    duration: Long,
    bufferFrac: Float,
    scrubMs: Long?,
    showRemaining: Boolean,
    seekbarStyle: Int,
    trimStartMs: Long?,
    trimEndMs: Long?,
    skipSegments: List<SkipSegment>,
    onSeek: (Long) -> Unit,
    onScrubChange: (Long?) -> Unit,
    onToggleRemaining: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MsColors.PlayerHudBg,
                RoundedCornerShape(50),
            )
            .border(1.dp, MsColors.PlayerHudBorder, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            // While scrubbing, show the exact target time
            // (not the current position) so the seek lands
            // precisely where the finger is pointing.
            formatTime(scrubMs ?: currentPosition),
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace
            ),
            modifier = Modifier.width(64.dp),
        )
        // Wide touch target: extra vertical padding around the slider.
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Mpv-style seekbar (moon's 2026-11-06): thin at rest,
            // thick while seeking; played / buffered / remaining
            // as three distinct shades. The buffer is its own
            // segment now — the old Slider's track is what kept
            // hiding it.
            MoonSeekBar(
                positionMs = currentPosition,
                durationMs = duration,
                bufferFrac = bufferFrac,
                onSeek = onSeek,
                onScrubChange = onScrubChange,
                modifier = Modifier.fillMaxWidth(),
                style = seekbarStyle,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                segments = skipSegments,
            )
        }
        Text(
            if (showRemaining) {
                "-${formatTime((duration - currentPosition).coerceAtLeast(0L))}"
            } else {
                formatTime(duration)
            },
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace
            ),
            modifier = Modifier
                .width(64.dp)
                .clickable { onToggleRemaining() },
            textAlign = TextAlign.End,
        )
    }
}

/** Gesture HUD, unlock pill, hold-speed, seek feedback and swipe-seek
 *  preview, extracted from PlayerScreen (JVM method-size limit). */
@Composable
private fun PlayerFeedbackOverlays(
    gestureHud: GestureHud?,
    controlsVisible: Boolean,
    controlsLocked: Boolean,
    showUnlockPill: Boolean,
    onUnlock: () -> Unit,
    holdSpeedActive: Boolean,
    holdSpeed: Int,
    seekFeedback: Pair<Boolean, Int>?,
    seekRippleKey: Int,
    swipeSeekPreview: Pair<Long, Long>?,
) {
// Gesture HUD (2026-11-14 redesign): slim pill under the top bar,
// not the big vertical edge bar. Its background matches the title
// and player buttons (moon's pick 2026-12-07).
gestureHud?.let { hud ->
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                .padding(top = if (controlsVisible) 76.dp else 16.dp)
                .background(
                    MsColors.PlayerHudBg,
                    RoundedCornerShape(50),
                )
                .border(1.dp, MsColors.PlayerHudBorder, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                when (hud) {
                    is GestureHud.Brightness -> Icons.Filled.BrightnessMedium
                    is GestureHud.Volume -> Icons.Filled.VolumeUp
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(4.dp)
                    .background(
                        Color.White.copy(alpha = 0.25f),
                        RoundedCornerShape(50),
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hud.fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(MsColors.Accent, RoundedCornerShape(50)),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "${(hud.fraction * 100).toInt()}%",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace
                ),
                modifier = Modifier.width(36.dp),
            )
        }
    }
}

// Slide-to-unlock pill (mpvex-style): shown on tap while locked,
// auto-hides after 2s via the LaunchedEffect above.
if (controlsLocked && showUnlockPill) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        UnlockSlider(
            onUnlock = onUnlock,
            modifier = Modifier.padding(bottom = 64.dp),
        )
    }
}

// Hold-to-speed indicator.
if (holdSpeedActive) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Text(
            "${holdSpeed}x",
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier
                .padding(top = 24.dp)
                .background(
                    MsColors.PlayerHudBg,
                    RoundedCornerShape(50),
                )
                .border(1.dp, MsColors.PlayerHudBorder, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

// Continuous tap-seek feedback: animated total on the tapped side.
AnimatedVisibility(
    visible = seekFeedback != null,
    enter = fadeIn(animationSpec = tween(150)) +
        scaleIn(initialScale = 0.85f, animationSpec = tween(150)),
    exit = fadeOut(animationSpec = tween(300)),
) {
    seekFeedback?.let { (forward, secs) ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val centerX = maxWidth * if (forward) 0.78f else 0.22f
            val centerY = maxHeight / 2
            // YouTube-style custom chevrons with the accumulated
            // seconds beside them: 10, 20, 30... No + or - sign.
            // Extra taps restart the animation and update the number.
            Row(
                modifier = Modifier
                    .offset(x = centerX - 62.dp, y = centerY - 24.dp)
                    .width(124.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (!forward) {
                    Text(
                        text = secs.toString(),
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                key(seekRippleKey) {
                    AnimatedSeekChevrons(
                        forward = forward,
                        modifier = Modifier
                            .width(72.dp)
                            .height(48.dp),
                    )
                }
                if (forward) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = secs.toString(),
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

// Swipe-to-seek preview (moon's pick 2026-11-10): centre pill with
// the target time + how far it moves, while the finger drags.
// Text only, same as the double-tap feedback (moon's 2026-11-04).
swipeSeekPreview?.let { (targetMs, deltaMs) ->
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val sign = if (deltaMs >= 0) "+" else "−"
        val deltaSecs = kotlin.math.abs(deltaMs) / 1000
        Text(
            "${formatTime(targetMs)}  ($sign${deltaSecs}s)",
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

}

/** Folder browser + ZIP viewer overlays, extracted from PlayerScreen
 *  (JVM method-size limit, 0.15.188 build). */
@Composable
private fun SubtitlePickerOverlays(
    browserOpen: Boolean,
    roots: List<SubtitleBrowserRoot>,
    stack: List<SubtitleBrowserRoot>,
    entries: List<SubtitleBrowserEntry>,
    loading: Boolean,
    zipPicker: SubtitleZipState?,
    zipExtractingPath: String?,
    onAddStorage: () -> Unit,
    onOpenRoot: (SubtitleBrowserRoot) -> Unit,
    onRemoveRoot: (SubtitleBrowserRoot) -> Unit,
    onStackChange: (List<SubtitleBrowserRoot>) -> Unit,
    onEntriesChange: (List<SubtitleBrowserEntry>) -> Unit,
    onLoadFolder: (SubtitleBrowserRoot) -> Unit,
    onPickFile: (SubtitleBrowserEntry) -> Unit,
    onBrowserOpenChange: (Boolean) -> Unit,
    onZipPickerChange: (SubtitleZipState?) -> Unit,
    onZipExtractingChange: (String?) -> Unit,
    onExternalSub: (SubTrack, java.io.File) -> Unit,
    onZipLoaded: () -> Unit,
) {
    val context = LocalContext.current
    val ioScope = rememberCoroutineScope()
    if (browserOpen && zipPicker == null) {
        SubtitleFolderBrowser(
            roots = roots,
            path = stack.map { it.name },
            entries = entries,
            loading = loading,
            onAddStorage = onAddStorage,
            onOpenRoot = onOpenRoot,
            onRemoveRoot = onRemoveRoot,
            onOpenFolder = { entry ->
                val folder = SubtitleBrowserRoot(entry.uri, entry.name)
                onStackChange(stack + folder)
                onEntriesChange(emptyList())
                onLoadFolder(folder)
            },
            onPickFile = onPickFile,
            onBack = {
                if (stack.size > 1) {
                    val next = stack.dropLast(1)
                    onStackChange(next)
                    onEntriesChange(emptyList())
                    onLoadFolder(next.last())
                } else if (stack.size == 1) {
                    onStackChange(emptyList())
                    onEntriesChange(emptyList())
                } else {
                    onBrowserOpenChange(false)
                }
            },
            onDismiss = { onBrowserOpenChange(false) },
        )
    }

    zipPicker?.let { zipState ->
        SubtitleZipPicker(
            zipName = zipState.zipName,
            entries = zipState.entries,
            extractingPath = zipExtractingPath,
            onDismiss = { if (zipExtractingPath == null) onZipPickerChange(null) },
            onPick = { entry ->
                onZipExtractingChange(entry.path)
                ioScope.launch(Dispatchers.IO) {
                    try {
                        val bytes = extractZipSubtitle(context, zipState.uri, entry.path)
                        val file = writePhoneSubtitleCache(context, entry.fileName, bytes)
                        withContext(Dispatchers.Main) {
                            onExternalSub(
                                SubTrack(
                                    Uri.fromFile(file), entry.fileName, zipState.language,
                                ),
                                file,
                            )
                            onZipExtractingChange(null)
                            onZipPickerChange(null)
                            onBrowserOpenChange(false)
                            onZipLoaded()
                            AppLog.i(
                                "PLAYER",
                                "ZIP subtitle loaded: ${entry.path} from ${zipState.zipName}",
                            )
                            MsToast.show(entry.fileName)
                        }
                    } catch (e: Exception) {
                        AppLog.w("PLAYER", "ZIP subtitle extract failed: ${e.message}")
                        withContext(Dispatchers.Main) {
                            onZipExtractingChange(null)
                            MsToast.show("Couldn't extract that subtitle")
                        }
                    }
                }
            },
        )
    }
}

/** One subtitle track: where the bytes come from, its name, its language. */
internal data class SubTrack(val uri: Uri, val fileName: String, val language: String)

private data class SubtitleZipState(
    val uri: Uri,
    val zipName: String,
    val entries: List<ZipSubtitleEntry>,
    val language: String,
)

private fun readSubtitleBytesCapped(input: java.io.InputStream): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        if (read > 0) {
            out.write(buffer, 0, read)
            if (out.size() > LocalSubUri.MAX_BYTES) {
                throw java.io.IOException("Subtitle file is too large")
            }
        }
    }
    if (out.size() == 0) throw java.io.IOException("Subtitle file is empty")
    return out.toByteArray()
}

private fun writePhoneSubtitleCache(
    context: android.content.Context,
    name: String,
    bytes: ByteArray,
): java.io.File {
    val dir = java.io.File(context.cacheDir, "phone-subtitles")
    if (!dir.exists()) dir.mkdirs()
    val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val file = java.io.File(dir, "${System.currentTimeMillis()}-$safeName")
    file.writeBytes(bytes)
    return file
}

private fun readZipSubtitleEntries(
    context: android.content.Context,
    uri: Uri,
): List<ZipSubtitleEntry> {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw java.io.IOException("Could not open ZIP file")
    val entries = mutableListOf<ZipSubtitleEntry>()
    input.use { stream ->
        java.util.zip.ZipInputStream(stream).use { zip ->
            var entry = zip.nextEntry
            var scanned = 0
            while (entry != null && scanned < 10_000) {
                scanned++
                val path = entry.name.replace('\\', '/')
                val fileName = path.substringAfterLast('/')
                val ext = fileName.substringAfterLast('.', "").lowercase()
                if (!entry.isDirectory && ext in setOf("srt", "ass", "ssa", "vtt", "sub") &&
                    !path.startsWith("__MACOSX/") && !fileName.startsWith("._")
                ) {
                    entries += ZipSubtitleEntry(path, entry.size)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }
    return entries
}

private fun extractZipSubtitle(
    context: android.content.Context,
    uri: Uri,
    entryPath: String,
): ByteArray {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw java.io.IOException("Could not open ZIP file")
    input.use { stream ->
        java.util.zip.ZipInputStream(stream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name.replace('\\', '/') == entryPath) {
                    return readSubtitleBytesCapped(zip)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }
    throw java.io.IOException("Subtitle not found inside ZIP")
}


private const val SUBTITLE_BROWSER_PREFS = "subtitle_browser"
private const val SUBTITLE_BROWSER_ROOTS = "roots"

private fun loadSubtitleBrowserRoots(
    context: android.content.Context,
): List<SubtitleBrowserRoot> {
    val raw = context.getSharedPreferences(SUBTITLE_BROWSER_PREFS, android.content.Context.MODE_PRIVATE)
        .getStringSet(SUBTITLE_BROWSER_ROOTS, emptySet()).orEmpty()
    val granted = raw.mapNotNull { value ->
        val parts = value.split("\n", limit = 2)
        if (parts.size != 2) null
        else SubtitleBrowserRoot(Uri.parse(parts[0]), parts[1])
    }.sortedBy { it.name.lowercase() }
    // Full storage access (moon 2026-12-16): when allowed in
    // Settings, internal storage incl. Downloads browses directly.
    return if (android.os.Build.VERSION.SDK_INT >= 30 &&
        android.os.Environment.isExternalStorageManager()
    ) {
        listOf(
            SubtitleBrowserRoot(
                Uri.fromFile(android.os.Environment.getExternalStorageDirectory()),
                "Internal storage (full)",
            ),
        ) + granted
    } else {
        granted
    }
}

private fun saveSubtitleBrowserRoot(
    context: android.content.Context,
    root: SubtitleBrowserRoot,
): List<SubtitleBrowserRoot> {
    val roots = (loadSubtitleBrowserRoots(context)
        .filterNot { it.uri == root.uri } + root)
        .sortedBy { it.name.lowercase() }
    context.getSharedPreferences(SUBTITLE_BROWSER_PREFS, android.content.Context.MODE_PRIVATE)
        .edit()
        .putStringSet(
            SUBTITLE_BROWSER_ROOTS,
            roots.map { "${it.uri}\n${it.name}" }.toSet(),
        )
        .apply()
    return roots
}

private fun removeSubtitleBrowserRoot(
    context: android.content.Context,
    root: SubtitleBrowserRoot,
): List<SubtitleBrowserRoot> {
    try {
        context.contentResolver.releasePersistableUriPermission(
            root.uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    } catch (e: Exception) { /* root may already be gone */ }
    val roots = loadSubtitleBrowserRoots(context).filterNot { it.uri == root.uri }
    context.getSharedPreferences(SUBTITLE_BROWSER_PREFS, android.content.Context.MODE_PRIVATE)
        .edit()
        .putStringSet(
            SUBTITLE_BROWSER_ROOTS,
            roots.map { "${it.uri}\n${it.name}" }.toSet(),
        )
        .apply()
    return roots
}

private fun subtitleBrowserRootFor(
    context: android.content.Context,
    uri: Uri,
): SubtitleBrowserRoot {
    val docName = androidx.documentfile.provider.DocumentFile
        .fromTreeUri(context, uri)?.name
    val decoded = Uri.decode(uri.toString()).lowercase()
    val name = when {
        decoded.contains("primary:") || decoded.endsWith("primary") ->
            if (docName.isNullOrBlank() || docName == "primary") {
                "Internal storage"
            } else {
                "Internal storage · $docName"
            }
        docName.isNullOrBlank() -> "External storage"
        else -> "External storage · $docName"
    }
    return SubtitleBrowserRoot(uri, name)
}

private fun listSubtitleBrowserEntries(
    context: android.content.Context,
    uri: Uri,
): List<SubtitleBrowserEntry> {
    if (uri.scheme == "file") {
        val dir = java.io.File(uri.path ?: return emptyList())
        return (dir.listFiles()?.toList() ?: emptyList())
            .mapNotNull { file ->
                val name = file.name
                if (name.startsWith(".")) return@mapNotNull null
                val ext = name.substringAfterLast('.', "").lowercase()
                if (!file.isDirectory && ext != "zip" &&
                    ext !in setOf("srt", "ass", "ssa", "vtt", "sub")
                ) {
                    return@mapNotNull null
                }
                SubtitleBrowserEntry(
                    uri = Uri.fromFile(file),
                    name = name,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isDirectory) 0L else file.length(),
                )
            }
            .sortedWith(
                compareBy<SubtitleBrowserEntry> { !it.isDirectory }
                    .thenBy { it.name.lowercase() },
            )
    }
    val folder = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)
        ?: return emptyList()
    return folder.listFiles()
        .mapNotNull { doc ->
            val name = doc.name ?: return@mapNotNull null
            if (name.startsWith(".")) return@mapNotNull null
            val ext = name.substringAfterLast('.', "").lowercase()
            if (!doc.isDirectory && ext != "zip" &&
                ext !in setOf("srt", "ass", "ssa", "vtt", "sub")
            ) {
                return@mapNotNull null
            }
            SubtitleBrowserEntry(
                uri = doc.uri,
                name = name,
                isDirectory = doc.isDirectory,
                sizeBytes = if (doc.isDirectory) 0L else doc.length(),
            )
        }
        .sortedWith(
            compareBy<SubtitleBrowserEntry> { !it.isDirectory }
                .thenBy { it.name.lowercase() },
        )
}

/** Display name of a content:// Uri (system file picker), or null. */
private fun contentResolverDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    } catch (e: Exception) {
        null
    }
}

/** Read a subtitle file's bytes through the player's data source
 * (tdsub://, localsub://, http:// server, or content:// phone file), or null. */
private suspend fun readSubtitleBytes(context: android.content.Context, uri: Uri): ByteArray? =
    withContext(Dispatchers.IO) {
        try {
            val ds = com.moon.moonstream.ui.player.MsDataSourceFactory(context).createDataSource()
            ds.open(androidx.media3.datasource.DataSpec(uri))
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = ds.read(buf, 0, buf.size)
                if (n == -1) break
                out.write(buf, 0, n)
            }
            try { ds.close() } catch (ignored: Exception) { /* ignore */ }
            out.toByteArray()
        } catch (e: Exception) {
            AppLog.w("PLAYER", "Subtitle list read failed: ${e.message}")
            null
        }
    }

/** Build the player's media item: video + subtitle tracks (mime from real file names). */
@OptIn(UnstableApi::class)
private fun buildMediaItem(video: Uri, subs: List<SubTrack>): MediaItem =
    MediaItem.Builder()
        .setUri(video)
        .setSubtitleConfigurations(
            subs.mapIndexed { index, sub ->
                MediaItem.SubtitleConfiguration.Builder(sub.uri)
                    .setMimeType(
                        when {
                            sub.fileName.endsWith(".vtt", ignoreCase = true) -> "text/vtt"
                            sub.fileName.endsWith(".ass", ignoreCase = true) ||
                                sub.fileName.endsWith(".ssa", ignoreCase = true) -> "text/x-ssa"
                            else -> "application/x-subrip"
                        },
                    )
                    // Real language so Media3 can pick by preference; "und"
                    // when the indexer had no hint (those stay manual).
                    .setLanguage(LanguagePrefs.iso(sub.language) ?: "und")
                    .setLabel(sub.fileName)
                    .setId("sub_$index")
                    .build()
            },
        )
        .build()

/** YouTube-style animated seek chevrons, drawn as custom paths. */
@Composable
private fun AnimatedSeekChevrons(
    forward: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(durationMillis = 750, easing = FastOutSlowInEasing),
        )
    }
    Canvas(modifier = modifier) {
        val dir = if (forward) 1f else -1f
        val centers = if (forward) {
            listOf(size.width * 0.35f, size.width * 0.65f)
        } else {
            listOf(size.width * 0.65f, size.width * 0.35f)
        }
        centers.forEachIndexed { index, baseX ->
            // Each chevron gets its own staggered wave: it slides in
            // from behind, grows slightly, brightens, then travels
            // outward and fades. The second chevron follows the first,
            // so the pair reads as one flowing >> / << motion.
            val local = ((progress.value - index * 0.18f) / 0.82f)
                .coerceIn(0f, 1f)
            val alpha = when {
                local < 0.25f -> local / 0.25f
                local < 0.65f -> 1f
                else -> 1f - (local - 0.65f) / 0.35f
            }.coerceIn(0f, 1f) * 0.95f
            if (alpha <= 0f) return@forEachIndexed

            val travel = -6f + local * 16f
            val cx = baseX + dir * travel.dp.toPx()
            val cy = size.height / 2f
            val scale = 0.82f + local * 0.24f
            val halfWidth = 10.dp.toPx() * scale
            val halfHeight = 16.dp.toPx() * scale
            val path = Path().apply {
                moveTo(cx - dir * halfWidth, cy - halfHeight)
                lineTo(cx + dir * halfWidth, cy)
                lineTo(cx - dir * halfWidth, cy + halfHeight)
            }
            // Soft shadow first, so the chevrons stay readable on
            // bright scenes without needing a disc behind them.
            drawPath(
                path = path,
                color = Color.Black.copy(alpha = alpha * 0.35f),
                style = Stroke(
                    width = 8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = alpha),
                style = Stroke(
                    width = 6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

/** Simple subtitle outline icon chosen from the 2026-12-12 preview. */
@Composable
private fun SubtitleIcon(color: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(
            width = 1.9.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(3f * sx, 5f * sy),
            size = androidx.compose.ui.geometry.Size(18f * sx, 14f * sy),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                3f * sx,
                3f * sy,
            ),
            style = stroke,
        )
        drawLine(color, Offset(7f * sx, 12f * sy), Offset(11f * sx, 12f * sy), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(13f * sx, 12f * sy), Offset(17f * sx, 12f * sy), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(7f * sx, 15.5f * sy), Offset(14f * sx, 15.5f * sy), stroke.width, StrokeCap.Round)
    }
}

/** Subtitle appearance controls, extracted to keep PlayerScreen under
 *  the JVM method-size limit. */
@Composable
private fun SubtitleAppearanceSection(
    subTextSize: Float,
    subLetterSpacing: Float,
    subLineSpacing: Float,
    subFont: String,
    subFontBold: Boolean,
    subStrokeOn: Boolean,
    subStrokeWidth: Float,
    subTextColor: Int,
    subStrokeColor: Int,
    subPosition: Float,
    onApplyMpvrx: () -> Unit,
    onTextSize: (Float) -> Unit,
    onLetterSpacing: (Float) -> Unit,
    onLineSpacing: (Float) -> Unit,
    onFont: (String) -> Unit,
    onBold: (Boolean) -> Unit,
    onStrokeOn: (Boolean) -> Unit,
    onStrokeWidth: (Float) -> Unit,
    onTextColor: (Int) -> Unit,
    onStrokeColor: (Int) -> Unit,
    onPosition: (Float) -> Unit,
) {
    Column {
            // Appearance (moon's pick 2026-11-02).
            Spacer(Modifier.height(4.dp))
            Text(
                "Appearance",
                style = MaterialTheme.typography.labelMedium,
                color = MsColors.TextSecondary,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            // One-tap mpvRx look (moon's 2026-12-13
            // screenshot): condensed regular, clean
            // black outline, tight line spacing.
            SheetOptionBtn(
                "Apply mpvRx style",
                selected = subFont == "condensed" && !subFontBold &&
                    kotlin.math.abs(subLetterSpacing) < 0.001f &&
                    kotlin.math.abs(subLineSpacing - 1.12f) < 0.001f &&
                    kotlin.math.abs(subStrokeWidth - 0.10f) < 0.001f,
                modifier = Modifier.fillMaxWidth(),
            ) { onApplyMpvrx() }
            Spacer(Modifier.height(4.dp))
            // Size as a slider (moon's 2026-11-10): the
            // S/M/L buttons only gave three fixed sizes;
            // a slider fine-tunes it. Range covers S
            // (0.045) through L (0.08) with room either
            // side. Same iOS slider as Position.
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Size",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                MsSlider(
                    // Coerced: a value saved before the
                    // slider existed is always S/M/L
                    // (0.045/0.06/0.08, all in range),
                    // but never trust a stored float.
                    value = subTextSize.coerceIn(0.03f, 0.10f),
                    onValueChange = onTextSize,
                    valueRange = 0.03f..0.10f,
                    modifier = Modifier.weight(1.6f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Letter spacing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                MsSlider(
                    value = subLetterSpacing.coerceIn(-0.05f, 0.30f),
                    onValueChange = onLetterSpacing,
                    valueRange = -0.05f..0.30f,
                    modifier = Modifier.weight(1.6f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Line spacing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                MsSlider(
                    value = subLineSpacing.coerceIn(0.8f, 2.0f),
                    onValueChange = onLineSpacing,
                    valueRange = 0.8f..2.0f,
                    modifier = Modifier.weight(1.6f),
                )
            }
            SubtitleFontPicker(
                selected = subFont,
                bold = subFontBold,
                onSelect = onFont,
                onBoldChange = onBold,
            )

            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Stroke",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                SheetOptionBtn("On", subStrokeOn) { onStrokeOn(true) }
                SheetOptionBtn("Off", !subStrokeOn) { onStrokeOn(false) }
            }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Stroke width",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                MsSlider(
                    value = subStrokeWidth.coerceIn(0.02f, 0.35f),
                    onValueChange = onStrokeWidth,
                    valueRange = 0.02f..0.35f,
                    modifier = Modifier.weight(1.6f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Text color",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                ColorDot(Color.White, subTextColor == Color.White.toArgb()) { onTextColor(Color.White.toArgb()) }
                ColorDot(Color.Yellow, subTextColor == Color.Yellow.toArgb()) { onTextColor(Color.Yellow.toArgb()) }
                ColorDot(Color(0xFF00E5FF), subTextColor == 0xFF00E5FF.toInt()) { onTextColor(0xFF00E5FF.toInt()) }
            }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Stroke color",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                ColorDot(Color.Black, subStrokeColor == Color.Black.toArgb()) { onStrokeColor(Color.Black.toArgb()) }
                ColorDot(Color.White, subStrokeColor == Color.White.toArgb()) { onStrokeColor(Color.White.toArgb()) }
                ColorDot(Color.Yellow, subStrokeColor == Color.Yellow.toArgb()) { onStrokeColor(Color.Yellow.toArgb()) }
            }
            // Position: vertical placement (moon's pick 2026-11-02 —
            // raise subtitles when the video is zoomed).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Position",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                MsSlider(
                    value = subPosition,
                    onValueChange = onPosition,
                    valueRange = 0f..0.4f,
                    modifier = Modifier.weight(1.6f),
                )
            }
    }
}

/** Custom subtitle renderer for letter/line spacing and stroke width. */
@Composable
private fun SubtitleSpacingOverlay(
    text: String,
    textSize: Float,
    lineSpacing: Float,
    letterSpacing: Float,
    typeface: android.graphics.Typeface,
    bold: Boolean,
    textColor: Int,
    strokeOn: Boolean,
    strokeColor: Int,
    strokeWidth: Float,
    position: Float,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fontSizeSp = (maxHeight.value * textSize).coerceAtLeast(10f)
        val baseStyle = TextStyle(
            color = Color(textColor),
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * lineSpacing).sp,
            letterSpacing = (fontSizeSp * letterSpacing).sp,
            fontFamily = FontFamily(typeface),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = maxHeight * position),
            contentAlignment = Alignment.Center,
        ) {
            if (strokeOn) {
                Text(
                    text = text,
                    style = baseStyle.copy(
                        color = Color(strokeColor),
                        drawStyle = Stroke(width = fontSizeSp * strokeWidth),
                    ),
                )
            }
            Text(text = text, style = baseStyle)
        }
    }
}

/** Right-swipe from drawer left edge closes it; inner controls stay safe. */
private fun Modifier.drawerEdgeSwipeClose(
    mode: PlayerSheet,
    onClose: () -> Unit,
): Modifier = pointerInput(mode) {
    awaitEachGesture {
        val down = awaitFirstDown(
            requireUnconsumed = false,
            pass = PointerEventPass.Initial,
        )
        if (down.position.x > 48.dp.toPx()) return@awaitEachGesture
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val dx = change.position.x - down.position.x
            val dy = kotlin.math.abs(change.position.y - down.position.y)
            if (dx > 72.dp.toPx() && dy < dx * 0.6f) {
                onClose()
                break
            }
        }
    }
}

/** A-B loop main icon, drawn from moon's SVG (viewBox 160x100). */
@Composable
private fun AbLoopIcon(color: Color) {
    Canvas(modifier = Modifier.width(38.dp).height(24.dp)) {
        val sx = size.width / 160f
        val sy = size.height / 100f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        val circleStroke = Stroke(width = 6f * sx, cap = StrokeCap.Round)
        val letterStroke = Stroke(width = 3f * sx, cap = StrokeCap.Round)
        drawCircle(color, radius = 36f * sx, center = p(55f, 50f), style = circleStroke)
        drawCircle(color, radius = 36f * sx, center = p(105f, 50f), style = circleStroke)
        val aPath = Path().apply {
            moveTo(38.5f * sx, 62f * sy)
            lineTo(47f * sx, 38f * sy)
            lineTo(55.5f * sx, 62f * sy)
            moveTo(41.3f * sx, 54f * sy)
            lineTo(52.7f * sx, 54f * sy)
        }
        drawPath(aPath, color, style = letterStroke)
        val bPath = Path().apply {
            moveTo(106f * sx, 38f * sy)
            lineTo(106f * sx, 62f * sy)
            moveTo(106f * sx, 38f * sy)
            lineTo(112.5f * sx, 38f * sy)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(
                    left = 106.5f * sx, top = 38f * sy,
                    right = 118.5f * sx, bottom = 50f * sy,
                ),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            lineTo(106f * sx, 50f * sy)
            moveTo(106f * sx, 50f * sy)
            lineTo(115f * sx, 50f * sy)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(
                    left = 109f * sx, top = 50f * sy,
                    right = 121f * sx, bottom = 62f * sy,
                ),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            lineTo(106f * sx, 62f * sy)
        }
        drawPath(bPath, color, style = letterStroke)
    }
}

/** One segment inside an expanded player pill (A-B loop / screenshot). */
@Composable
private fun PlayerPillSegment(
    text: String? = null,
    icon: ImageVector? = null,
    abIcon: Boolean = false,
    contentDescription: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier.size(42.dp).playerPressScale(),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (abIcon) {
                AbLoopIcon(
                    color = if (active) MsColors.Accent
                        else Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                )
            } else if (icon != null) {
                Icon(
                    icon,
                    contentDescription = contentDescription,
                    tint = if (active) MsColors.Accent
                        else Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(
                    text = text.orEmpty(),
                    color = if (active) MsColors.Accent
                        else Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Expandable translucent pill used by A-B loop and screenshot controls. */
@Composable
private fun PlayerExpandablePill(
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MsColors.PlayerHudBg,
                            border = BorderStroke(1.dp, MsColors.PlayerHudBorder),
        modifier = Modifier.height(42.dp).animateContentSize(
            animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            content()
        }
    }
}

/**
 * mpvRx-style player button: 42dp circle, subtle white background +
 * 1dp border, 20dp glyph. No heavy backgrounds, no labels.
 */
@Composable
private fun PlayerIconButton(
    icon: ImageVector,
    subtitleIcon: Boolean = false,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    /** Disabled (dimmed, taps ignored) — used while trimming, so only
     *  Back, Trim, the seekbar and transport stay live (moon's bug
     *  2026-11-10). */
    enabled: Boolean = true,
) {
    // White HUD stays borderless; black HUD gets the mpvRx hairline
    // outline (moon's 2026-12-13).
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MsColors.PlayerHudBg,
                            border = BorderStroke(1.dp, MsColors.PlayerHudBorder),
        modifier = modifier.size(size).playerPressScale(),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val tint = if (active) MsColors.Accent
                else Color.White.copy(alpha = if (enabled) 1f else 0.35f)
            if (subtitleIcon) {
                SubtitleIcon(tint)
            } else {
                Icon(
                    icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

/**
 * iOS-style press feedback (2026-11-14 redesign): the button shrinks to
 * 0.9 while pressed. The tracker never consumes the down event, so the
 * button's own onClick still fires.
 */
@Composable
private fun Modifier.playerPressScale(): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    var up = false
                    while (!up) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: continue
                        if (!change.pressed) up = true
                    }
                    pressed = false
                }
            }
        }
}

/**
 * Soft translucent capsule for the floating Skip / Resume pills
 * (2026-11-14 redesign): white 14% fill, borderless like the title pill
 * (moon's 2026-11-21), 50dp corners, icon + SemiBold label, press-scale.
 */
@Composable
private fun SkipPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MsColors.PlayerHudBgStrong,
                border = BorderStroke(1.dp, MsColors.PlayerHudBorder),
        modifier = modifier.playerPressScale(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Mpv-style seekbar (moon's 2026-11-06): thin (4dp) at rest, thick (10dp)
 * while pressing/dragging to seek, with three distinct shades — played
 * (Accent), buffered ahead (white 0.62, from the bytes actually downloaded
 * ahead) and remaining (white 0.20). The buffer is drawn as its own segment,
 * never hidden under a Slider track (the old Slider's active track is why
 * the buffer kept looking invisible). Tap anywhere to seek; drag to scrub.
 *
 * Precise seeking (moon's 2026-11-07): the bar does NOT seek live while
 * the finger moves. Every live seek re-buffered the stream, so the player
 * could only land on a few coarse points (05:16 → 09:06 → 23:07) and
 * precise seeking was impossible. Instead, dragging only moves a preview:
 * the played fill follows the finger and onScrubChange reports the exact
 * target time, and the player seeks ONCE when the finger lifts.
 */
@Composable
private fun MoonSeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferFrac: Float,
    onSeek: (Long) -> Unit,
    onScrubChange: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    style: Int = 0,
    /** Trimmer selection (moon's pick 2026-11-10): the chosen clip range,
     * drawn as an Accent band so the cut is visible on the bar. */
    trimStartMs: Long? = null,
    trimEndMs: Long? = null,
    /** Skip segments (2026-11-14 redesign): drawn as colored markers on
     * the bar, and named in the scrub bubble while the finger is inside. */
    segments: List<SkipSegment> = emptyList(),
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    val barHeight by animateDpAsState(
        targetValue = when (style) {
            1 -> if (isScrubbing) 12.dp else 8.dp
            2 -> if (isScrubbing) 10.dp else 6.dp
            3 -> if (isScrubbing) 6.dp else 2.dp
            4 -> if (isScrubbing) 10.dp else 7.dp
            5 -> if (isScrubbing) 10.dp else 7.dp
            6 -> if (isScrubbing) 16.dp else 14.dp
            else -> if (isScrubbing) 10.dp else 4.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "seekBarHeight",
    )
    val posFrac = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else 0f
    // Smooth fill (moon's 2026-11-15): the player only reports its
    // position twice a second, so the fill used to jump in visible
    // steps. Glide the displayed fraction toward each new reading over
    // the same 500ms, at a constant speed — the bar now slides like a
    // clock hand. A real seek (a jump of 3%+) snaps straight there
    // instead of gliding, so seeking still feels instant.
    val fillAnim = remember { Animatable(posFrac) }
    LaunchedEffect(posFrac) {
        if (kotlin.math.abs(posFrac - fillAnim.value) > 0.03f) {
            fillAnim.snapTo(posFrac)
        } else {
            fillAnim.animateTo(posFrac, tween(500, easing = LinearEasing))
        }
    }
    // While scrubbing, the played fill follows the finger's target, not
    // the actual playback position — so the bar shows exactly where the
    // seek will land before the finger lifts.
    val displayFrac = if (isScrubbing && scrubMs != null && durationMs > 0L) {
        (scrubMs!!.toFloat() / durationMs).coerceIn(0f, 1f)
    } else fillAnim.value
    val playedColor = when (style) {
        1, 3 -> Color.White
        else -> MsColors.Accent
    }
    val bufferColor = Color.White.copy(alpha = if (style == 1) 0.65f else 0.85f)
    val trackColor = Color.White.copy(alpha = if (style == 1) 0.22f else 0.15f)
    val barShape = if (style == 2) RoundedCornerShape(2.dp) else RoundedCornerShape(50)
    BoxWithConstraints(
        modifier = modifier
            .height(24.dp)
            .pointerInput(durationMs) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown()
                        isScrubbing = true
                        down.consume()
                        val w = size.width.toFloat()
                        fun targetMs(x: Float): Long? {
                            if (w <= 0f || durationMs <= 0L) return null
                            return ((x / w).coerceIn(0f, 1f) * durationMs).toLong()
                        }
                        // Finger down: preview only, do NOT seek yet.
                        scrubMs = targetMs(down.position.x)
                        onScrubChange(scrubMs)
                        // Track the drag manually: awaitHorizontalDragOrCancellation
                        // takes no drag callback in this Compose version, so read
                        // pointer events until this finger lifts or cancels.
                        var dragging = true
                        while (dragging) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: continue
                            if (!change.pressed) {
                                // Finger lifted: seek ONCE to the previewed spot.
                                dragging = false
                                scrubMs?.let { onSeek(it) }
                            } else {
                                change.consume()
                                scrubMs = targetMs(change.position.x)
                                onScrubChange(scrubMs)
                            }
                        }
                        scrubMs = null
                        onScrubChange(null)
                        isScrubbing = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (style == 4) {
            // Segmented style: dashed blocks instead of a continuous bar.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(48) { index ->
                    val centerFrac = (index + 0.5f) / 48f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(barHeight)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                when {
                                    centerFrac <= displayFrac -> playedColor
                                    centerFrac <= bufferFrac -> bufferColor
                                    else -> trackColor
                                },
                            ),
                    )
                }
            }
        } else {
            // Base track (remaining).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(barShape)
                    .background(trackColor),
            )
            // Buffer fill, from the start to the downloaded-ahead point.
            if (bufferFrac > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(bufferFrac.coerceIn(0f, 1f))
                        .height(barHeight)
                        .clip(barShape)
                        .background(bufferColor),
                )
            }
            // Played fill (follows the scrub preview while dragging).
            if (displayFrac > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(displayFrac)
                        .height(barHeight)
                        .clip(barShape)
                        .background(playedColor),
                )
            }
        }
        // Chapter ticks (style 5, moon's 2026-12-16 pick): quarter marks.
        if (style == 5) {
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            IntOffset((frac * constraints.maxWidth).roundToInt() - 1, 0)
                        }
                        .width(2.dp)
                        .height(barHeight + 6.dp)
                        .background(Color(0xFF0B0E14)),
                )
            }
        }
        // Thick pill thumb (style 6, moon's 2026-12-16 pick).
        if (style == 6) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        val x = displayFrac * constraints.maxWidth - 5.dp.toPx()
                        IntOffset(x.roundToInt(), 0)
                    }
                    .width(10.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White),
            )
        }
        // Segment markers (2026-11-14 redesign): drawn above the played
        // fill so they stay visible even after the segment has played.
        segments.forEach { seg ->
            if (durationMs > 0L && seg.endMs > seg.startMs) {
                val startFrac = (seg.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
                val endFrac = (seg.endMs.toFloat() / durationMs).coerceIn(0f, 1f)
                if (endFrac > startFrac) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(endFrac - startFrac)
                            .offset {
                                IntOffset(
                                    (startFrac * constraints.maxWidth).roundToInt(), 0
                                )
                            }
                            .height(barHeight + 2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(skipSegmentColor(seg.label).copy(alpha = 0.9f)),
                    )
                }
            }
        }
        // Trimmer range band (moon's pick 2026-11-10): the marked clip,
        // drawn above the base track so it's visible even before any
        // playback. Only when both ends are set and in order.
        if (durationMs > 0L && trimStartMs != null && trimEndMs != null && trimEndMs > trimStartMs) {
            val startFrac = (trimStartMs.toFloat() / durationMs).coerceIn(0f, 1f)
            val endFrac = (trimEndMs.toFloat() / durationMs).coerceIn(0f, 1f)
            if (endFrac > startFrac) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(endFrac - startFrac)
                        .offset { IntOffset((startFrac * constraints.maxWidth).roundToInt(), 0) }
                        .height(barHeight + 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MsColors.Accent.copy(alpha = 0.85f))
                        .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(50)),
                )
            }
        }
        // Thumb for iOS / Material styles.
        if (style == 1 || style == 2) {
            val thumbSize = when {
                style == 1 && isScrubbing -> 20.dp
                style == 1 -> 16.dp
                isScrubbing -> 16.dp
                else -> 14.dp
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        val x = displayFrac * constraints.maxWidth - thumbSize.toPx() / 2
                        IntOffset(x.roundToInt(), 0)
                    }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(if (style == 1) Color.White else MsColors.Accent)
                    .border(
                        1.dp,
                        Color.Black.copy(alpha = 0.25f),
                        CircleShape,
                    ),
            )
        }
        // Scrub bubble (2026-11-14 redesign): target time above the thumb,
        // with the segment name when the finger is inside one.
        if (isScrubbing && scrubMs != null && durationMs > 0L) {
            val frac = (scrubMs!!.toFloat() / durationMs).coerceIn(0f, 1f)
            val scrubSeg = segments.firstOrNull { scrubMs!! in it.startMs..it.endMs }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        val maxW = constraints.maxWidth
                        val bw = 76.dp.toPx()
                        val x = (frac * maxW - bw / 2)
                            .coerceIn(0f, (maxW - bw).coerceAtLeast(0f))
                        IntOffset(x.roundToInt(), (-54.dp).toPx().roundToInt())
                    }
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatTime(scrubMs!!),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (scrubSeg != null) {
                        Text(
                            scrubSeg.label.removePrefix("Skip "),
                            color = skipSegmentColor(scrubSeg.label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Trimmer panel: Start/End steppers, a dual-handle range slider with a
 * playhead readbar, Set start/end, Preview play/pause, Reset, Save Clip.
 * It sits beside the shrunk player in the split layout. Compact +
 * scrollable so it fits a landscape phone's short height.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TrimDrawer(
    startMs: Long?,
    endMs: Long?,
    currentMs: Long,
    durationMs: Long,
    saving: Boolean,
    progress: Float,
    looping: Boolean,
    previewPlaying: Boolean,
    stepIsFrame: Boolean,
    onToggleStep: () -> Unit,
    onNudgeStart: (Int) -> Unit,
    onNudgeEnd: (Int) -> Unit,
    onSetStart: () -> Unit,
    onSetEnd: () -> Unit,
    onJumpToStart: () -> Unit,
    onJumpToEnd: () -> Unit,
    onRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    onRangeChangeFinished: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
    onPreviewPlayPause: () -> Unit,
    onStopPreview: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val valid = startMs != null && endMs != null && endMs > startMs
    val lengthMs = if (valid) endMs!! - startMs!! else 0L
    // Slider range: unset marks show as the full video; dragging a
    // handle sets that mark (see applyTrimRange).
    val durF = durationMs.coerceAtLeast(1L).toFloat()
    val rawStart = (startMs?.toFloat() ?: 0f).coerceIn(0f, durF)
    val rawEnd = (endMs?.toFloat() ?: durF).coerceIn(0f, durF)
    // RangeSlider crashes if start > end. Marks can cross when Set
    // start/end are captured out of order, so always hand it a sorted
    // range even if the stored marks are temporarily crossed.
    val sliderValue: ClosedFloatingPointRange<Float> =
        minOf(rawStart, rawEnd)..maxOf(rawStart, rawEnd)
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        // Header: scissors + title + step toggle + close.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.ContentCut,
                contentDescription = null,
                tint = MsColors.Accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "Trim Video",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MsColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            MsOutlinePill(
                text = if (stepIsFrame) "Step: 1f" else "Step: 1s",
                onClick = onToggleStep,
                fontSize = 12,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(6.dp))
            BareIconButton(
                icon = Icons.Filled.Close,
                contentDescription = "Close trim",
                onClick = onClose,
            )
        }
        Spacer(Modifier.height(10.dp))
        // Start / End steppers: < time > each; the < > nudge by the
        // header step (1s or 1 frame) and jump the video there.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TrimMarkBox(
                label = "Start",
                timeMs = startMs,
                onNudge = onNudgeStart,
                onJump = onJumpToStart,
                modifier = Modifier.weight(1f),
            )
            TrimMarkBox(
                label = "End",
                timeMs = endMs,
                onNudge = onNudgeEnd,
                onJump = onJumpToEnd,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        // Set start / Set end: capture the playhead into each mark.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MsOutlinePill(
                text = "Set start",
                onClick = onSetStart,
                fontSize = 13,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            )
            MsOutlinePill(
                text = "Set end",
                onClick = onSetEnd,
                fontSize = 13,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        // Dual-handle range slider: drag either handle to move that
        // mark (it sets the mark if it was unset). Disabled until the
        // video length is known. The white readbar and covered segment
        // sit inside the selected area so preview progress is visible
        // against the accent track.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            RangeSlider(
                value = sliderValue,
                onValueChange = onRangeChange,
                onValueChangeFinished = onRangeChangeFinished,
                valueRange = 0f..durF,
                enabled = durationMs > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = MsColors.Accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.12f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (durationMs > 0L) {
                val trackInset = 10.dp
                val trackWidth = (maxWidth - trackInset * 2).coerceAtLeast(0.dp)
                val startFrac = ((startMs ?: 0L).toFloat() / durF).coerceIn(0f, 1f)
                val endFrac = ((endMs ?: durationMs).toFloat() / durF).coerceIn(0f, 1f)
                val currentFrac = (currentMs.toFloat() / durF).coerceIn(0f, 1f)
                val coveredFrac = (minOf(currentFrac, endFrac) - startFrac)
                    .coerceAtLeast(0f)
                if (coveredFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = trackInset + trackWidth * startFrac)
                            .width(trackWidth * coveredFrac)
                            .height(4.dp)
                            .background(
                                Color.White.copy(alpha = 0.9f),
                                RoundedCornerShape(50),
                            )
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = trackInset + trackWidth * currentFrac - 1.dp)
                        .width(2.dp)
                        .height(20.dp)
                        .background(Color.White, RoundedCornerShape(50))
                )
            }
        }
        // Duration + where the video is now (tap a time above to jump).
        Text(
            if (valid) "Duration: ${formatTime(lengthMs)}  ·  Now: ${formatTime(currentMs)}"
            else "Mark a start and an end  ·  Now: ${formatTime(currentMs)}",
            style = MaterialTheme.typography.labelMedium,
            color = MsColors.TextSecondary,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        if (saving) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = MsColors.Accent,
                trackColor = Color.White.copy(alpha = 0.2f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Saving clip… ${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MsColors.TextSecondary,
            )
        } else {
            // Loop preview play/pause: Preview starts at the trim start,
            // Pause keeps the loop armed, Resume continues in the range,
            // and Stop disarms the loop and pauses.
            if (looping) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LimePillButton(
                        text = if (previewPlaying) "Pause preview" else "Resume preview",
                        onClick = onPreviewPlayPause,
                        fontSize = 14,
                        modifier = Modifier.weight(1f),
                    )
                    MsOutlinePill(
                        text = "Stop",
                        onClick = onStopPreview,
                        fontSize = 14,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                MsOutlinePill(
                    text = "Preview",
                    onClick = onPreviewPlayPause,
                    fontSize = 14,
                    enabled = valid,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MsOutlinePill(
                    text = "Reset",
                    onClick = onClear,
                    fontSize = 14,
                    modifier = Modifier.weight(1f),
                )
                LimePillButton(
                    text = "Save Clip",
                    onClick = onSave,
                    fontSize = 14,
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** One Start/End stepper box: < time > with the label above the time.
 * The < > nudge by the panel step; tapping the time jumps there. */
@Composable
private fun TrimMarkBox(
    label: String,
    timeMs: Long?,
    onNudge: (Int) -> Unit,
    onJump: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1C1C1E),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            TrimNudgeButton(
                icon = Icons.Filled.ChevronLeft,
                contentDescription = "Move $label earlier",
                enabled = timeMs != null,
                onClick = { onNudge(-1) },
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = timeMs != null) { onJump() },
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MsColors.TextSecondary,
                )
                Text(
                    timeMs?.let { formatTime(it) } ?: "--:--",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = if (timeMs != null) MsColors.Accent else MsColors.TextSecondary,
                )
            }
            TrimNudgeButton(
                icon = Icons.Filled.ChevronRight,
                contentDescription = "Move $label later",
                enabled = timeMs != null,
                onClick = { onNudge(1) },
            )
        }
    }
}

/** Small round − / + button that nudges one trim mark by the panel's
 * step (1s or 1 frame). Dimmed and inert until its mark is set. */
@Composable
private fun TrimNudgeButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.12f),
        modifier = Modifier.size(32.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Slide-to-unlock pill (mpvex-style): drag the thumb right to unlock.
 * Shown when controls are locked and the user taps the screen.
 */
@Composable
private fun UnlockSlider(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var offsetX by remember { mutableStateOf(0f) }
    var widthPx by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val thumbSize = 48.dp
    val thumbPx = with(density) { thumbSize.toPx() }

    Box(
        modifier = modifier
            .width(240.dp)
            .height(56.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            // Same translucent-white pill as the seekbar section and
            // gesture HUD (moon's pick 2026-12-09).
            .background(MsColors.PlayerHudBg, RoundedCornerShape(28.dp))
            .border(1.dp, MsColors.PlayerHudBorder, RoundedCornerShape(28.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val maxSlide = (widthPx - thumbPx - 8.dp.toPx()).coerceAtLeast(0f)
                        if (maxSlide > 0 && offsetX >= maxSlide * 0.65f) onUnlock()
                        offsetX = 0f
                    },
                    onDragCancel = { offsetX = 0f },
                ) { change, dragAmount ->
                    val maxSlide = (widthPx - thumbPx - 8.dp.toPx()).coerceAtLeast(0f)
                    offsetX = (offsetX + dragAmount).coerceIn(0f, maxSlide)
                    change.consume()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Background hint: lock icon + text.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 52.dp),
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Slide to unlock",
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        // Draggable thumb.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .padding(4.dp)
                .size(thumbSize)
                .background(MsColors.Accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = "Slide",
                tint = Color.Black,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/** Subtitle typeface id -> bundled font resource. "system" (and any
 *  unknown id) is null: the SubtitleView keeps its default, which is
 *  the system font. */
private fun subtitleTypefaceRes(fontId: String, bold: Boolean): Int? =
    when (fontId) {
        "roboto" -> if (bold) R.font.roboto_bold else R.font.roboto_regular
        "ubuntu" -> if (bold) R.font.ubuntu_bold else R.font.ubuntu_regular
        "condensed" ->
            if (bold) R.font.roboto_condensed_bold else R.font.roboto_condensed_regular
        "pt" -> if (bold) R.font.pt_sans_bold else R.font.pt_sans_regular
        "serif" -> if (bold) R.font.noto_serif_bold else R.font.noto_serif_regular
        "nunito" -> if (bold) R.font.nunito_sans_bold else R.font.nunito_sans_regular
        "inter" -> if (bold) R.font.inter_bold else R.font.inter_regular
        "noto_ml" ->
            if (bold) R.font.noto_sans_malayalam_bold
            else R.font.noto_sans_malayalam_regular
        "malayalam" -> if (bold) R.font.manjari_bold else R.font.manjari_regular
        "gayathri" -> if (bold) R.font.gayathri_bold else R.font.gayathri_regular
        "anek" ->
            if (bold) R.font.anek_malayalam_bold
            else R.font.anek_malayalam_regular
        "baloo" ->
            if (bold) R.font.baloo_chettan_bold else R.font.baloo_chettan_regular
        else -> null
    }

/** Preview family for the font picker buttons. */
private fun subtitleFontFamily(fontId: String): FontFamily = when (fontId) {
    "roboto" -> Roboto
    "ubuntu" -> Ubuntu
    "condensed" -> RobotoCondensed
    "pt" -> PtSans
    "serif" -> NotoSerif
    "nunito" -> NunitoSans
    "inter" -> Inter
    "noto_ml" -> NotoSansMalayalam
    "malayalam" -> Manjari
    "gayathri" -> Gayathri
    "anek" -> AnekMalayalam
    "baloo" -> BalooChettan
    else -> FontFamily.Default
}

/** A font picker button: the label previews its own typeface. */
@Composable
private fun SubtitleFontPicker(
    selected: String,
    bold: Boolean,
    onSelect: (String) -> Unit,
    onBoldChange: (Boolean) -> Unit,
) {
    val fonts = listOf(
        "system" to "System",
        "roboto" to "Roboto",
        "ubuntu" to "Ubuntu",
        "condensed" to "Condensed",
        "pt" to "PT Sans",
        "serif" to "Serif",
        "nunito" to "Nunito Sans",
        "inter" to "Inter",
        "noto_ml" to "Noto Malayalam",
        "malayalam" to "Manjari",
        "gayathri" to "Gayathri",
        "anek" to "Anek Malayalam",
        "baloo" to "Baloo Chettan",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        // Weight is its own setting row, like Stroke On/Off — not part
        // of the font-name grid below (moon's 2026-12-13).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Weight",
                style = MaterialTheme.typography.bodyMedium,
                color = MsColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            SheetOptionBtn(
                "Regular",
                !bold,
                fontWeight = FontWeight.Normal,
            ) { onBoldChange(false) }
            SheetOptionBtn(
                "Bold",
                bold,
                fontWeight = FontWeight.Bold,
            ) { onBoldChange(true) }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Font",
            style = MaterialTheme.typography.bodyMedium,
            color = MsColors.TextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        fonts.chunked(2).forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { (fontId, label) ->
                    FontOptionBtn(
                        fontId,
                        label,
                        selected == fontId,
                        bold,
                        Modifier.weight(1f),
                    ) { onSelect(fontId) }
                }
            }
        }
    }
}

@Composable
private fun FontOptionBtn(
    fontId: String,
    label: String,
    selected: Boolean,
    bold: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    SheetOptionBtn(
        label, selected,
        fontFamily = subtitleFontFamily(fontId),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        modifier = modifier,
        onClick = onClick,
    )
}

/** Small pill option button for the player sheets (size, stroke on/off). */
@Composable
private fun SheetOptionBtn(
    label: String,
    selected: Boolean,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MsColors.Accent else MsColors.Bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.Black else MsColors.TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
        )
    }
}

/** Color dot for the subtitle color pickers. */
@Composable
private fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(4.dp)
            .size(34.dp)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MsColors.Accent
                else Color.White.copy(alpha = 0.25f),
                shape = CircleShape,
            )
            .padding(4.dp)
            .background(color, CircleShape)
            .clickable(onClick = onClick),
    )
}

/** One row in the subs/audio picker sheet. */
@Composable
private fun PlayerTopBar(
    title: String,
    alpha: Float,
    enabled: Boolean,
    showEpisodesBtn: Boolean,
    showPlaylistBtn: Boolean,
    trimActive: Boolean,
    onClose: () -> Unit,
    onTitle: () -> Unit,
    onEpisodes: () -> Unit,
    onPlaylist: () -> Unit,
    onTrim: () -> Unit,
    onLock: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha }
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerIconButton(
            icon = Icons.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = onClose,
            enabled = enabled,
        )
        Spacer(Modifier.width(12.dp))
        Surface(
            onClick = onTitle,
            enabled = enabled,
            shape = RoundedCornerShape(50),
            color = MsColors.PlayerHudBg,
                            border = BorderStroke(1.dp, MsColors.PlayerHudBorder),
            modifier = Modifier.playerPressScale(),
        ) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showEpisodesBtn) {
                PlayerIconButton(
                    icon = Icons.Filled.PlaylistPlay,
                    contentDescription = "Episodes",
                    onClick = onEpisodes,
                    enabled = enabled,
                )
            }
            if (showPlaylistBtn) {
                PlayerIconButton(
                    icon = Icons.Filled.List,
                    contentDescription = "Playlist",
                    onClick = onPlaylist,
                    enabled = enabled,
                )
            }
            PlayerIconButton(
                icon = Icons.Filled.ContentCut,
                contentDescription = "Trim clip",
                onClick = onTrim,
                active = trimActive,
                enabled = enabled,
            )
            PlayerIconButton(
                icon = Icons.Filled.Lock,
                contentDescription = "Lock controls",
                onClick = onLock,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun PlayerCenterTransport(
    isPlaying: Boolean,
    enabled: Boolean,
    showSeekButtons: Boolean = true,
    subsAlpha: Float,
    trimAlpha: Float,
    onBack10: () -> Unit,
    onPlayPause: () -> Unit,
    onForward10: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = subsAlpha },
    ) {
        val seekCenterY = maxHeight / 2 - 26.dp
        if (showSeekButtons) PlayerIconButton(
            icon = Icons.Filled.FastRewind,
            contentDescription = "Back 10s",
            onClick = onBack10,
            size = 52.dp,
            iconSize = 32.dp,
            modifier = Modifier
                .offset(x = maxWidth * 0.22f - 26.dp, y = seekCenterY)
                .graphicsLayer { alpha = trimAlpha },
            enabled = enabled,
        )
        Surface(
            onClick = onPlayPause,
            shape = CircleShape,
            color = MsColors.PlayerHudBgStrong,
                border = BorderStroke(1.dp, MsColors.PlayerHudBorder),
            modifier = Modifier
                .align(Alignment.Center)
                .size(52.dp)
                .playerPressScale(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        if (showSeekButtons) PlayerIconButton(
            icon = Icons.Filled.FastForward,
            contentDescription = "Forward 10s",
            onClick = onForward10,
            size = 52.dp,
            iconSize = 32.dp,
            modifier = Modifier
                .offset(x = maxWidth * 0.78f - 26.dp, y = seekCenterY)
                .graphicsLayer { alpha = trimAlpha },
            enabled = enabled,
        )
    }
}

@Composable
private fun FiltersSheetContent(
    preset: Int,
    strength: Int,
    onPreset: (Int) -> Unit,
    onStrength: (Int) -> Unit,
) {
    Text(
        "Post-processing presets. Hardware decoding stays on.",
        style = MaterialTheme.typography.bodySmall,
        color = MsColors.TextSecondary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    VIDEO_FILTER_NAMES.forEachIndexed { index, name ->
        TrackRow(
            label = name,
            selected = preset == index,
            onClick = { onPreset(index) },
        )
    }
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Strength",
            style = MaterialTheme.typography.bodyMedium,
            color = MsColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            "$strength%",
            style = MaterialTheme.typography.bodyMedium,
            color = MsColors.TextSecondary,
        )
    }
    MsSlider(
        value = strength.toFloat(),
        onValueChange = { onStrength(it.roundToInt()) },
        valueRange = 0f..100f,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MsColors.Accent else MsColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Selected",
                tint = MsColors.Accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun formatDelay(ms: Long): String =
    (if (ms >= 0) "+" else "") + "$ms ms"

private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.1f GB".format(mb / 1024) else "%d MB".format(mb.toInt())
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000).toInt()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
