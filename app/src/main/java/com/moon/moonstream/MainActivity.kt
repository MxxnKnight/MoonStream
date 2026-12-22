package com.moon.moonstream

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.ripple.LocalRippleTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.moon.moonstream.backend.BackendProvider
import com.moon.moonstream.ui.components.NeutralRippleTheme
import com.moon.moonstream.ui.theme.Inter
import com.moon.moonstream.ui.screens.ChannelsScreen
import com.moon.moonstream.ui.screens.CreateScreen
import com.moon.moonstream.ui.screens.DetailScreen
import com.moon.moonstream.ui.screens.LibraryScreen
import com.moon.moonstream.ui.screens.PlayerScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import com.moon.moonstream.ui.screens.LoginScreen
import com.moon.moonstream.ui.screens.LogsScreen
import com.moon.moonstream.ui.screens.ServerScreen
import com.moon.moonstream.ui.screens.SettingsScreen
import com.moon.moonstream.ui.screens.SplashScreen
import com.moon.moonstream.ui.screens.StatsScreen
import com.moon.moonstream.ui.model.CreatePrefill
import com.moon.moonstream.ui.model.PrefillFile
import com.moon.moonstream.ui.state.AppUiState
import com.moon.moonstream.ui.theme.MoonStreamTheme
import com.moon.moonstream.ui.theme.MsColors
import kotlin.math.roundToInt

/**
 * Phase 1: hand-rolled navigation (no navigation-compose in the offline mirror).
 * TODO(Phase 2): switch to navigation-compose when CI builds with network access.
 */
sealed interface AppScreen {
    data object Splash : AppScreen
    data object Login : AppScreen
    data object Server : AppScreen
    data object Library : AppScreen
    data class Detail(val mediaId: Long) : AppScreen
    data object Channels : AppScreen
    data class Create(val prefill: CreatePrefill? = null) : AppScreen
    data object Settings : AppScreen
    data object Logs : AppScreen
    /** Watch Stats (moon's pick 2026-11-10): opened from the stats card
     *  on the home screen, under the Library card. */
    data object Stats : AppScreen
    data class Player(
        val videoUrl: String,
        val title: String,
        val mediaId: Long = 0L,
        val streamFileId: Long = 0L,
        val mediaTitle: String = "",
    ) : AppScreen
}

private data class Tab(
    val screen: AppScreen,
    val label: String,
    val iconFilled: ImageVector,
    val iconOutlined: ImageVector,
)

private val tabs = listOf(
    Tab(AppScreen.Server, "Home", Icons.Filled.Dns, Icons.Outlined.Dns),
    Tab(AppScreen.Library, "Library", Icons.Filled.Archive, Icons.Outlined.Archive),
    Tab(AppScreen.Channels, "Channels", Icons.Filled.RssFeed, Icons.Outlined.RssFeed),
    Tab(AppScreen.Settings, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    // RippleTheme is error-deprecated in Compose 1.7, but its replacement
    // (RippleConfiguration) only exists from 1.8 — suppressed on this
    // experiment branch; the theme still works exactly as before.
    @Suppress("DEPRECATION_ERROR")
    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    com.moon.moonstream.util.AppLog.init(this)
    // Start TelegramManager before AppUiState reads prefs: the one-time
    // TDLib database wipe writes logged_in=false there, and reading the
    // pref first left loggedIn=true in memory with no session.
    val telegramManager = com.moon.moonstream.tdlib.TelegramManager.getInstance(this)
    telegramManager.start()
    AppUiState.init(this)
    BackendProvider.init(this)
    com.moon.moonstream.server.ServerTelemetry.load(this)

    // One-time cleanup: delete library entries with no streams and no subtitles
    // (moon's request 2026-11-04: "we don't need a entry without any streams").
    // Runs in background on every start; only touches truly empty entries.
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
        // Optimization 3 (2026-12-16): let splash/first frame win; this
        // cleanup is not needed for the first screen.
        kotlinx.coroutines.delay(4_000)
        try {
            val db = com.moon.moonstream.index.db.MsDatabase.get(this@MainActivity)
            val n = db.mediaDao().deleteEmpty()
            if (n > 0) com.moon.moonstream.util.AppLog.i("LIB", "deleted $n empty entries")
            // One-time repair (moon's 2026-11-19): the Set-episode dialog
            // saved episode numbers without refreshing the stored counts,
            // so some entries show a stale episode count up top while the
            // season list is right. Recompute every entry's aggregates
            // once, then never again (the flag is set only on success, so
            // a failed run retries next launch).
            if (!com.moon.moonstream.ui.state.SettingsPrefs.getBool(this@MainActivity, "aggregates_repaired_20261119", false)) {
                db.mediaDao().refreshAllAggregates()
                com.moon.moonstream.ui.state.SettingsPrefs.setBool(this@MainActivity, "aggregates_repaired_20261119", true)
                com.moon.moonstream.util.AppLog.i("LIB", "repaired stored aggregates (one-time)")
            }
        } catch (e: Exception) {
            com.moon.moonstream.util.AppLog.w("LIB", "empty-entry cleanup failed: ${e.message}")
        }
    }

    setContent {
        MoonStreamTheme {
            CompositionLocalProvider(LocalRippleTheme provides NeutralRippleTheme, androidx.compose.foundation.LocalOverscrollConfiguration provides null) {
                MoonStreamApp(telegramManager = telegramManager)
            }
        }
    }
}
}

@OptIn(ExperimentalHazeApi::class) // HazeEffectScope.inputScale is experimental
@Composable
fun MoonStreamApp(telegramManager: com.moon.moonstream.tdlib.TelegramManager) {
    val authState by telegramManager.authState.collectAsState()
    val context = LocalContext.current
    // Low-RAM / animations-off switch, read once (see ui/theme/Motion.kt).
    // On the G96 the screen slide gets shorter and drops its scale fade.
    val reducedMotion = com.moon.moonstream.ui.theme.rememberReducedMotion()

    // Haze blur state (experiment branch): the screens are the blur source,
    // the bottom pill is the blurred overlay.
    val hazeState = remember { HazeState() }

    // Warm the library list at launch so the Library tab opens instantly.
    LaunchedEffect(Unit) { com.moon.moonstream.index.db.LibraryCache.items(context) }

    // Auto-scan on app open (moon's pick 2026-11-06, option 1): once per
    // launch, when Telegram is Ready, quietly run an incremental scan of all
    // channels so new files appear in the library by themselves. Guarded by
    // the Settings toggle (ScanPrefs.isAutoScan, default off since
    // 2026-12-22) and by
    // ScanService's own running flag, so a second start is ignored.
    var autoScanDone by remember { mutableStateOf(false) }

    // Auto-scan once Telegram is Ready. BackendProvider.init already
    // installed the real backend; replacing it here created a second backend
    // whose auth mirror briefly reported LOGGED_OUT, which could make the
    // Channels screen clear its rows and miss the startup scan.
    LaunchedEffect(authState) {
        if (authState is com.moon.moonstream.tdlib.AuthState.Ready &&
            !autoScanDone &&
            com.moon.moonstream.index.scan.ScanPrefs.isAutoScan(context)
        ) {
            // Optimization 3: brief settle after Ready so first screen
            // draws before scan work starts competing for CPU/IO.
            delay(1_500)
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                var attempt = 0
                while (!autoScanDone && attempt < 3) {
                    attempt++
                    try {
                        val db = com.moon.moonstream.index.db.MsDatabase.get(context)
                        val targets = db.channelConfigDao().all()
                            .filter { !it.removed }
                            .map {
                                com.moon.moonstream.index.scan.ScanTarget(
                                    it.channelId, it.title, it.isAnime, it.manualOnly,
                                )
                            }
                        if (targets.isNotEmpty()) {
                            com.moon.moonstream.util.AppLog.i(
                                "SCAN", "Auto-scan on open: ${targets.size} channel(s)",
                            )
                            com.moon.moonstream.index.scan.ScanService.start(
                                context, targets,
                                com.moon.moonstream.index.scan.ScanMode.INCREMENTAL,
                            )
                        } else {
                            com.moon.moonstream.util.AppLog.i("SCAN", "Auto-scan on open: no channels")
                        }
                        autoScanDone = true
                    } catch (e: Exception) {
                        com.moon.moonstream.util.AppLog.e(
                            "SCAN", "Auto-scan start failed (attempt $attempt): ${e.message}",
                        )
                        if (attempt < 3) delay(2_000)
                    }
                }
            }
        }
    }
    val backStack = remember { mutableStateListOf<AppScreen>(AppScreen.Splash) }
    // Saved stack per tab, so switching away and back restores where that
    // tab was left (e.g. Library -> opened Detail -> Settings -> Library
    // returns to the Detail, not the library list).
    val tabStacks = remember { mutableMapOf<AppScreen, List<AppScreen>>() }
    val current = backStack.last()
    // Slide direction for the next screen switch (+1 = new screen comes
    // from the right, -1 = from the left, 0 = plain fade). Set by go /
    // goTab / back, read by the AnimatedContent transitionSpec. This is
    // how every screen — Splash, Login, Create, Player, Detail — gets a
    // directional slide, and every back gets the reverse slide.
    var slideDir by remember { mutableStateOf(0) }
    // True for the duration of a screen switch (2026-11-09, moon — "screen
    // switching animations seem slow, optimise for low-end phones"). While it
    // is true the pill drops its backdrop blur and shows a plain dark tint:
    // Haze re-captures and re-blurs the whole screen every frame, which is the
    // most expensive thing on this phone's GPU and competes with the slide.
    // It is invisible because the tint is already near-black, and it comes
    // back the moment the switch lands.
    var screenSwitching by remember { mutableStateOf(false) }
    // Player rotation blackout (moon's 2026-11-15): the window rotation
    // turns the whole screen as a rigid plane — the Detail page visibly
    // lying on its side for ~0.5s. Fade to black first, rotate behind
    // black, fade back in when the new orientation lands.
    var playerBlackout by remember { mutableStateOf(false) }
    val blackoutAlpha by animateFloatAsState(
        targetValue = if (playerBlackout) 1f else 0f,
        animationSpec = tween(if (playerBlackout) 150 else 250),
        label = "playerBlackout",
    )
    val navScope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current

    // Detail belongs to the Library tab; Create belongs to Channels; Logs to Settings.
    val selectedTab = when (current) {
        // Detail keeps the tab it was opened from (moon
        // 2026-12-18): Home entry keeps pill on Home.
        is AppScreen.Detail -> backStack.dropLast(1).lastOrNull()
            ?.takeIf { it == AppScreen.Server || it == AppScreen.Library }
            ?: AppScreen.Library
        is AppScreen.Create -> AppScreen.Channels
        AppScreen.Logs -> AppScreen.Settings
        else -> current
    }

    // Tab index for a screen, for the directional slide: Detail -> Library,
    // Create -> Channels, Logs -> Settings; -1 for screens with no tab
    // (Splash/Login/Player), which keep the plain fade.
    fun AppScreen.tabIndex(): Int {
        val tab = when (this) {
            is AppScreen.Detail -> AppScreen.Library
            is AppScreen.Create -> AppScreen.Channels
            AppScreen.Logs -> AppScreen.Settings
            else -> this
        }
        return tabs.indexOfFirst { it.screen == tab }
    }

    // Back: the screen underneath slides in from the left.
    fun back() {
        slideDir = -1
        backStack.removeLast()
    }

    fun go(screen: AppScreen) {
        // Forward push: the new screen slides in from the right.
        slideDir = 1
        backStack.add(screen)
    }

    fun goReplace(screen: AppScreen) {
        // Swap the top screen (a Detail deleted by a merge) so Back
        // lands on the screen underneath, not the deleted one.
        slideDir = 1
        backStack.removeLast()
        backStack.add(screen)
    }

    fun goTab(screen: AppScreen) {
        // Tab switch: direction follows the pill (a tab to the right
        // comes from the right, to the left from the left). From a
        // non-tab screen (Login/Splash) it's a forward move.
        val fromIdx = current.tabIndex()
        val toIdx = screen.tabIndex()
        slideDir = when {
            fromIdx < 0 -> 1
            toIdx < 0 || fromIdx == toIdx -> 0
            toIdx > fromIdx -> 1
            else -> -1
        }
        if (fromIdx >= 0 && selectedTab != screen) {
            // Normalize the saved stack root to its tab. A Detail opened
            // from Home has stack [Server, Detail] but belongs to the
            // Library tab; saving it unchanged made Back from the
            // preserved entry return to Home instead of Library.
            val stack = backStack.toList()
            tabStacks[selectedTab] = if (stack.isEmpty()) {
                listOf(selectedTab)
            } else {
                listOf(selectedTab) + stack.drop(1)
            }
        }
        val targetStack = tabStacks[screen]
        if (selectedTab != screen && targetStack != null &&
            targetStack.lastOrNull() != screen
        ) {
            // Returning to a preserved opened entry: fade only. Sliding
            // keeps the heavy Detail screen and outgoing screen composed
            // together for the whole transition, which lagged on return.
            slideDir = 0
        }
        backStack.clear()
        if (selectedTab == screen) {
            // Tapping the current tab again returns to its root.
            tabStacks.remove(screen)
            backStack.add(screen)
        } else {
            val restored = tabStacks[screen] ?: listOf(screen)
            backStack.addAll(
                if (restored.isEmpty()) listOf(screen)
                else listOf(screen) + restored.drop(1),
            )
        }
    }

    // Open the player behind a blackout (moon's 2026-11-15): fade to
    // black, then navigate — the rotation happens behind black and the
    // orientation effect below fades back in when landscape lands.
    fun openPlayer(
        videoUrl: String,
        title: String,
        mediaTitle: String,
        mediaId: Long,
        streamFileId: Long,
    ) {
        if (playerBlackout) return
        navScope.launch {
            playerBlackout = true
            delay(180)
            go(AppScreen.Player(videoUrl, title, mediaId, streamFileId, mediaTitle))
        }
    }

    // Close the player behind a blackout: same fade, reversed.
    fun closePlayer() {
        if (playerBlackout) return
        navScope.launch {
            playerBlackout = true
            delay(180)
            back()
        }
    }

    // If TDLib still needs a login after the splash already passed (slow
    // first start after the database wipe), route to Login instead of
    // leaving the main screens open with a dead session.
    LaunchedEffect(authState) {
        val needsLogin = authState is com.moon.moonstream.tdlib.AuthState.WaitingPhoneNumber ||
            authState is com.moon.moonstream.tdlib.AuthState.WaitingCode ||
            authState is com.moon.moonstream.tdlib.AuthState.WaitingPassword
        if (needsLogin && current !is AppScreen.Splash &&
            current !is AppScreen.Login && current !is AppScreen.Player
        ) {
            slideDir = 1
            backStack.clear()
            backStack.add(AppScreen.Login)
        }
    }

    // No going back from Splash or Login. Back from the player fades
    // out through the same blackout instead of a bare pop.
    BackHandler(enabled = backStack.size > 1 && current !is AppScreen.Splash && current !is AppScreen.Login) {
        if (current is AppScreen.Player) closePlayer() else back()
    }

    // Back on a tab root goes Home first; back on Home exits
    // (moon 2026-12-17). Settings sub-pages keep their own handler.
    BackHandler(
        enabled = backStack.size == 1 && (
            current is AppScreen.Library ||
                current is AppScreen.Channels ||
                current is AppScreen.Settings
            ),
    ) {
        goTab(AppScreen.Server)
    }

    // Keep the pill blur off while a screen slide runs (see screenSwitching).
    LaunchedEffect(current) {
        screenSwitching = true
        // Matches the slide below: the pill keeps its cheap tint for the
        // whole switch and gets its blur back when the slide lands.
        delay(if (reducedMotion) 150 else 520)
        screenSwitching = false
    }

    // Clear the blackout when the rotation it hides has landed: the
    // Player wants landscape, everything else wants portrait.
    LaunchedEffect(configuration.orientation, current) {
        if (playerBlackout) {
            val isLandscape =
                configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (isLandscape == (current is AppScreen.Player)) {
                playerBlackout = false
            }
        }
    }

    // Safety net: if the rotation never lands, never leave the screen
    // black for good.
    LaunchedEffect(playerBlackout) {
        if (playerBlackout) {
            delay(2500)
            playerBlackout = false
        }
    }

    // Floating pill nav (v0.4.0, NoxMedia-style): detached from the edges,
    // not the old edge-to-edge bar. Hidden on Splash, Login and Player
    // (a video player is immersive — no nav pill over it).
    val showNav = current !is AppScreen.Splash && current !is AppScreen.Login &&
        current !is AppScreen.Player

    Scaffold(
        containerColor = MsColors.Bg,
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Content runs full-bleed behind the floating pill (NoxMedia-style);
            // edge fades below make the scroll-under-pill effect readable.
            // Screens keep their own bottom insets inside their scrollables
            // so the last item can still scroll fully into view.
            // AnimatedContent gives fast, fluid tab switches (180ms slide).
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    // Low-end fast switch (moon's 2026-12-11): only the
                    // incoming screen animates and the old screen drops
                    // immediately. Keeping both heavy screens composed,
                    // fading and scaling them together lagged on the G96.
                    val dir = slideDir
                    val ms = if (reducedMotion) 120 else 180
                    val ease = androidx.compose.animation.core.CubicBezierEasing(
                        0.32f, 0.72f, 0f, 1f,
                    )
                    // Fade only (moon 2026-12-18): slide+fade of
                    // heavy Home/Detail screens glitched and lagged.
                    androidx.compose.animation.EnterTransition.None togetherWith
                        ExitTransition.None
                },
                label = "screenSwitch",
                modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            ) { screen ->
                when (screen) {
                    AppScreen.Splash -> SplashScreen(
    onDone = {
        // Give TDLib a moment to restore the session
        // For now we still use the old loggedIn flag.
        // Later we can make it smarter.
        // Real auth state wins over the stale flag (moon
        // 2026-12-17: TDLib wipe left logged_in=true, library
        // opened with no session, ID 0).
        val needsLogin = authState is com.moon.moonstream.tdlib.AuthState.WaitingPhoneNumber ||
            authState is com.moon.moonstream.tdlib.AuthState.WaitingCode ||
            authState is com.moon.moonstream.tdlib.AuthState.WaitingPassword
        if (AppUiState.loggedIn && !needsLogin) {
            goTab(AppScreen.Server)
        } else {
            go(AppScreen.Login)
        }
    },
)
                    AppScreen.Login -> LoginScreen(onLoggedIn = { goTab(AppScreen.Server) })
                    AppScreen.Server -> ServerScreen(
                        onOpenLibrary = { go(AppScreen.Library) },
                        onOpenDetail = { id -> go(AppScreen.Detail(id)) },
                        onOpenStats = { go(AppScreen.Stats) },
                    )
                    AppScreen.Stats -> StatsScreen(onBack = { back() })
                    AppScreen.Library ->
                        LibraryScreen(onOpenDetail = { id -> go(AppScreen.Detail(id)) })
                    is AppScreen.Detail ->
                        DetailScreen(
                            mediaId = screen.mediaId,
                            onBack = { back() },
                            onOpenCreate = { prefill -> go(AppScreen.Create(prefill)) },
                            onOpenDetail = { id -> goReplace(AppScreen.Detail(id)) },
                            onPlayInApp = { videoUrl, title, mediaTitle, mediaId, streamFileId ->
                                openPlayer(videoUrl, title, mediaTitle, mediaId, streamFileId)
                            },
                        )
                    AppScreen.Channels ->
                        ChannelsScreen(
                            onPlayInApp = { videoUrl, title, mediaTitle, mediaId, streamFileId ->
                                openPlayer(videoUrl, title, mediaTitle, mediaId, streamFileId)
                            },
                            onCreateEntry = { file ->
                                go(
                                    AppScreen.Create(
                                        if (file == null) null
                                        else CreatePrefill(
                                            files = listOf(
                                                PrefillFile(
                                                    channelId = file.channelId,
                                                    messageId = file.messageId,
                                                    fileName = file.fileName,
                                                    fileSize = file.fileSize,
                                                ),
                                            ),
                                        ),
                                    ),
                                )
                            },
                            onCreateEntryBulk = { files ->
                                go(
                                    AppScreen.Create(
                                        CreatePrefill(
                                            files = files.map {
                                                PrefillFile(
                                                    channelId = it.channelId,
                                                    messageId = it.messageId,
                                                    fileName = it.fileName,
                                                    fileSize = it.fileSize,
                                                )
                                            },
                                        ),
                                    ),
                                )
                            },
                        )
                    is AppScreen.Create -> CreateScreen(
                        prefill = screen.prefill ?: CreatePrefill(),
                        onDone = { id ->
                            // Swap Create for the new entry's Detail screen.
                            back()
                            go(AppScreen.Detail(id))
                        },
                        onCancel = { back() },
                    )
                    is AppScreen.Player -> PlayerScreen(
                        videoUri = android.net.Uri.parse(screen.videoUrl),
                        title = screen.title,
                        mediaTitle = screen.mediaTitle.ifBlank { screen.title },
                        mediaId = screen.mediaId,
                        streamFileId = screen.streamFileId,
                        onClose = { closePlayer() },
                        onSwitchPlayer = { url, t, mt, mid, fid ->
                            // Episode switch: replace this player with the new file's.
                            back()
                            go(AppScreen.Player(url, t, mid, fid, mt))
                        },
                    )
                    AppScreen.Settings -> SettingsScreen(
                        onOpenLogs = { go(AppScreen.Logs) },
                        onLoggedOut = {
                            // Logout: Login slides in from the right, like a fresh start.
                            slideDir = 1
                            backStack.clear()
                            backStack.add(AppScreen.Login)
                        },
                    )
                    AppScreen.Logs -> LogsScreen(onBack = { back() })
                }
            }

            if (showNav) {
                // Bottom fade: content glides behind the pill instead of
                // clipping hard. Drawn under the pill, above the content;
                // it never consumes touches.
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to MsColors.Bg,
                            ),
                        ),
                )
                // Top fade: slight, softens content reaching the top edge.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to MsColors.Bg.copy(alpha = 0.55f),
                                1f to Color.Transparent,
                            ),
                        ),
                )
                // iOS-style tab bar (moon's iOS rebuild 2026-11-04): icon + label,
                // blue selected, gray unselected. Keeps floating pill + swipe.
                // Basic black blur look (moon's request 2026-11-04): simple dark
                // translucent pill like the reference — no GPU blur, light on RAM.
                // Full pill (moon's 2026-11-07: "more rounded like nuvio"):
                // 50dp clamps to half the bar height, so the ends are true
                // semicircles like Nuvio's bar — was 24dp, which left the
                // ends visibly flatter than a capsule.
                val pillShape = RoundedCornerShape(50)
                // Pill highlight — NUVIO geometry (moon's pick 2026-11-07):
                // the selection FILLS the whole selected tab slot, like
                // Nuvio's pill. The old versions failed because the bar
                // was only as wide as the tab contents (no fillMaxWidth,
                // no weight), so each slot was narrow and the capsule in
                // it read as a rounded square — small and pure next to
                // the bar. Now the bar spans the full width and the four
                // tabs share it equally (weight 1f each), so a slot is
                // ~75dp wide and ~46dp tall: the capsule filling it is a
                // proper horizontal stadium (50dp tall, bar height minus
                // 4dp top and bottom, fully rounded). Only its centre X
                // and its width animate (snap on first measure, spring
                // on later switches). It is vertically centered by the
                // container's alignment, so it can never drift high or
                // low the way the 0.15.123 orb did. Tap and swipe switch.
                val density = LocalDensity.current
                val tabBounds = remember {
                    mutableStateListOf<Rect>().apply {
                        repeat(tabs.size) { add(Rect.Zero) }
                    }
                }
                // One shared interaction source for the tabs, with NO ripple
                // (moon's 2026-11-07): the tab clickable's default ripple
                // drew a second rounded-rect "selection" around the capsule,
                // so the pill showed two selections at once. Only the
                // capsule is the selection now — taps show nothing else.
                val tabInteractionSource = remember { MutableInteractionSource() }
                // Scope for moving the capsule: the drag loop runs inside
                // awaitPointerEventScope (a RESTRICTED scope — it refuses
                // Animatable suspend calls like snapTo/animateTo), so the
                // capsule moves go through this launched scope instead.
                val pillScope = rememberCoroutineScope()
                val selIdx = tabs.indexOfFirst { it.screen == selectedTab }.coerceAtLeast(0)
                val currentSelIdx by rememberUpdatedState(selIdx)
                val selBounds = tabBounds.getOrNull(selIdx) ?: Rect.Zero
                // The tabs' bounds are measured relative to the Row's CONTENT
                // area (after its 4dp horizontal padding), but the capsule
                // is positioned relative to the bar (the Row's outer edge).
                // Without this +4dp the capsule sat 4dp left of its tab
                // (moon's 2026-11-07 screenshot: Channels icon at 653px,
                // capsule centre at 636px). Keep this in sync with the
                // Row's horizontal padding below.
                val rowHPaddingPx = with(density) { 4.dp.toPx() }
                // Drag threshold (moon's 2026-11-07): a tap must never trip
                // the drag. The old 24px (8dp) was so small that the tiny
                // finger movement of pressing a tab engaged the drag and the
                // capsule SNAPPED to the finger (teleport) instead of
                // sliding via the spring. 16dp gives a tap real headroom;
                // a deliberate drag still engages quickly and then follows
                // the finger exactly.
                val dragThresholdPx = with(density) { 16.dp.toPx() }
                // (Capsule height is 47dp — moon's 2026-11-09, compact
                // low-end. Set in the capsule's .size() below.)
                val pillCenterX = remember { Animatable(0f) }
                val indW = remember { Animatable(0f) }
                var indReady by remember { mutableStateOf(false) }
                // True only while the finger is actually dragging the capsule
                // (2026-11-09). Used to tint the capsule while grabbed and to
                // keep its height glued to the measured bar height below.
                var capsuleDragging by remember { mutableStateOf(false) }
                // Capsule X while the finger holds it. Null = follow the
                // Animatable (tab slides). A plain float state so a drag
                // writes one value per event without starting a coroutine;
                // on release the Animatable is moved here first, then this
                // is cleared (see the release branch).
                var dragPillX by remember { mutableStateOf<Float?>(null) }
                // Measured height of the pill bar. The capsule is sized from
                // this instead of a hardcoded dp (2026-11-09 — "position and
                // space all good"): with a hardcoded 47dp the capsule was
                // 1dp off the bar's ends at the default font size and poked
                // out of the bar when the system font size grew, because the
                // icon + label row grows with the text but 47dp does not.
                var barHeightPx by remember { mutableStateOf(0) }
                // Gap between the capsule and the bar's top/bottom ends.
                // Zero since 2026-11-09 (moon: "capsule has no padding"):
                // the capsule now IS the bar's full height, so its rounded
                // ends sit exactly inside the bar's instead of floating
                // 3dp short of them.
                val capsuleInsetPx = with(density) { 4.dp.toPx() }
                // One running capsule animation at a time (moon's bug
                // 2026-11-09: the capsule landed on the wrong tab).
                // The slide-to-tab, the drag catch-up and the release
                // snap-back all move pillCenterX, and they run in
                // different scopes (LaunchedEffect vs pillScope), so a
                // stale drag animation could outlive the gesture and
                // drag the capsule back to the old tab after the
                // selection already changed. Every capsule animation
                // goes through this holder: a new one cancels the old,
                // so only the latest move runs.
                val capsuleAnim = remember { object { var job: Job? = null; var target: Float? = null } }
                // Glide spec (moon's 2026-11-09, mpvRx video): the old
                // spring (stiffness MediumLow, no bounce) was so fast the
                // slide was over before you could see it. A softer spring
                // glides visibly and smoothly, like mpvRx — slow enough
                // to watch, fast enough not to feel laggy. Same spec is
                // used for the Library tabs thumb.
                val navSlideSpec = spring<Float>(
                    dampingRatio = 0.95f,
                    stiffness = 380f,
                )
                // One capsule animation, never restarted for the same
                // target. Press-glide starts toward the tapped tab; the
                // selection change on finger-lift used to cancel and
                // restart that same spring from zero velocity, which
                // read as lag/stutter in moon's 2026-12-13 video.
                fun animateCapsuleTo(target: Float) {
                    if (capsuleAnim.job?.isActive == true && capsuleAnim.target == target) return
                    capsuleAnim.job?.cancel()
                    capsuleAnim.target = target
                    capsuleAnim.job = pillScope.launch {
                        try {
                            pillCenterX.animateTo(target, navSlideSpec)
                        } finally {
                            if (capsuleAnim.target == target) capsuleAnim.target = null
                        }
                    }
                }
                // Press-glide can move the capsule toward a tab that never
                // becomes selected (finger lifts outside the tab, gesture
                // is cancelled, or the tap is interrupted). Without a
                // snap-home the capsule stays parked between tabs, which
                // is exactly moon's 2026-12-13 screenshots. Delay briefly
                // so a successful tap can change selection first; if the
                // selection changed, the selection slide owns the capsule.
                fun snapCapsuleHomeIfStillSelected(pressedSelIdx: Int, delayMs: Long) {
                    val homeCenter = tabBounds.getOrNull(pressedSelIdx)?.center?.x
                        ?.plus(rowHPaddingPx) ?: return
                    pillScope.launch {
                        if (delayMs > 0) delay(delayMs)
                        if (currentSelIdx != pressedSelIdx) return@launch
                        if (dragPillX != null) return@launch
                        if (kotlin.math.abs(pillCenterX.value - homeCenter) < 1f) return@launch
                        animateCapsuleTo(homeCenter)
                    }
                }
                // Snap into place on first measure, slide on every change.
                LaunchedEffect(selIdx, selBounds) {
                    if (selBounds == Rect.Zero) return@LaunchedEffect
                    val targetCenterX = selBounds.center.x + rowHPaddingPx
                    val targetW = selBounds.width
                    if (!indReady) {
                        pillCenterX.snapTo(targetCenterX)
                        indW.snapTo(targetW)
                        indReady = true
                    } else {
                        // Cancel any drag animation still running — a
                        // tap's catch-up or snap-back can outlive the
                        // gesture and fight this slide to the new tab.
                        if (kotlin.math.abs(indW.value - targetW) > 1f) {
                            pillScope.launch { indW.animateTo(targetW, navSlideSpec) }
                        }
                        animateCapsuleTo(targetCenterX)
                    }
                }
                // Bottom pill (Nuvio-style capsule, moon's pick 2026-11-06):
                // a black-tinted blurred bar; the selected tab sits in a
                // frosted capsule that slides between tabs. Tap and swipe
                // both switch. The capsule is drawn as a child of the
                // container, behind the tabs, above the blurred bar.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // Floating pill (moon's 2026-11-09): narrower and
                        // taller, hovering above the bottom edge — 28dp
                        // sides, 20dp bottom (was 16/14, bar ~49dp).
                        .padding(start = 28.dp, end = 28.dp, bottom = 20.dp)
                        // Report the bar's real height so the capsule can sit
                        // 3dp inside it at any font size (2026-11-09).
                        .onGloballyPositioned { barHeightPx = it.size.height }
                        .pointerInput(selectedTab) {
                            // Drag-the-capsule to switch (moon's 2026-11-07):
                            // press the pill and drag it to another tab — the
                            // capsule follows the finger, and on release it
                            // snaps to the nearest tab and switches to it.
                            // The old `draggable` never fired — it fought the
                            // `clickable` on each tab for the gesture, so
                            // swipes did nothing and only taps worked.
                            // Manual loop instead: track the finger, consume
                            // moves only once it's clearly a horizontal
                            // drag, decide on release. A plain tap consumes
                            // nothing, so the tab clickables still fire.
                            // Listen in the Initial pass (requireUnconsumed
                            // = false): the tab clickables eat the down in
                            // the Main pass, so a drag that starts ON a tab
                            // never reached this loop. In the Initial pass
                            // the parent sees the finger first.
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial,
                                    )
                                    // Press-glide (moon's 2026-11-09, mpvRx
                                    // video): the capsule glides to the
                                    // finger the moment it is placed, instead
                                    // of waiting for the lift. Find the tab
                                    // under the finger and glide the capsule
                                    // there now — visual only, the tab itself
                                    // still switches on release via the
                                    // clickable, so a press that turns into
                                    // a drag is not committed early. Runs
                                    // through capsuleAnim so a drag or a
                                    // tap's slide cancels it cleanly.
                                    val downX = down.position.x
                                    var pressTab = -1
                                    var pressBest = Float.MAX_VALUE
                                    tabBounds.forEachIndexed { i, bounds ->
                                        if (bounds == Rect.Zero) return@forEachIndexed
                                        val d = kotlin.math.abs(
                                            (bounds.center.x + rowHPaddingPx) - downX
                                        )
                                        if (d < pressBest) {
                                            pressBest = d
                                            pressTab = i
                                        }
                                    }
                                    if (pressTab >= 0 && pressTab != selIdx) {
                                        val pressCenter =
                                            tabBounds[pressTab].center.x + rowHPaddingPx
                                        animateCapsuleTo(pressCenter)
                                    }
                                    var accum = 0f
                                    var dragging = false
                                    // The capsule's centre when the drag
                                    // starts (the selected tab's centre).
                                    val startCenterX = pillCenterX.value
                                    // Where the finger actually is/was. The
                                    // release decision uses the FINGER, not
                                    // the capsule: the capsule follows with a
                                    // one-event gliding step, so on a fast
                                    // flick it can still be a few px behind
                                    // and would otherwise pick the tab it came
                                    // from.
                                    var fingerX = startCenterX
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null) {
                                            // Gesture cancelled (another
                                            // handler took the pointer). Park
                                            // the capsule on the selected tab
                                            // again — without this the drag
                                            // override would stay set and the
                                            // capsule would hang wherever the
                                            // finger left it.
                                            capsuleDragging = false
                                            val held = dragPillX
                                            if (held != null && dragging) {
                                                val homeCenter =
                                                    tabBounds.getOrNull(selIdx)?.center?.x
                                                        ?.plus(rowHPaddingPx) ?: startCenterX
                                                pillScope.launch {
                                                    pillCenterX.snapTo(held)
                                                    dragPillX = null
                                                    animateCapsuleTo(homeCenter)
                                                }
                                            } else {
                                                dragPillX = null
                                                snapCapsuleHomeIfStillSelected(selIdx, 0)
                                            }
                                            break
                                        }
                                        if (!change.pressed) {
                                            // Finger lifted: hand the capsule
                                            // to the selection animation from
                                            // exactly where the drag left it,
                                            // then snap to the nearest tab.
                                            capsuleAnim.job?.cancel()
                                            capsuleAnim.job = null
                                            capsuleAnim.target = null
                                            capsuleDragging = false
                                            val releaseX = dragPillX ?: pillCenterX.value
                                            if (dragging) {
                                                var nearest = selIdx
                                                var best = Float.MAX_VALUE
                                                tabBounds.forEachIndexed { i, bounds ->
                                                    if (bounds == Rect.Zero) return@forEachIndexed
                                                    // Bounds are in Row-content coords;
                                                    // pillCenterX is in bar coords (+padding).
                                                    val d = kotlin.math.abs(
                                                        (bounds.center.x + rowHPaddingPx) - fingerX
                                                    )
                                                    if (d < best) {
                                                        best = d
                                                        nearest = i
                                                    }
                                                }
                                                // Bounds are in Row-content
                                                // coords; add the padding.
                                                val homeCenter = tabBounds.getOrNull(selIdx)?.center?.x
                                                    ?.plus(rowHPaddingPx) ?: startCenterX
                                                // Move the real Animatable to the
                                                // drag position BEFORE dropping
                                                // the override, otherwise the
                                                // capsule would flash back to
                                                // the tab it came from for one
                                                // frame and then slide from
                                                // there (the old "jump" moon
                                                // saw at the end of a drag).
                                                pillScope.launch {
                                                    pillCenterX.snapTo(releaseX)
                                                    dragPillX = null
                                                    if (nearest != selIdx) {
                                                        goTab(tabs[nearest].screen)
                                                    } else {
                                                        // Same tab: spring back
                                                        // home from the finger.
                                                        animateCapsuleTo(homeCenter)
                                                    }
                                                }
                                            } else {
                                                // Grabbed but never crossed the
                                                // drag threshold (a tap that
                                                // wobbled): drop the override.
                                                dragPillX = null
                                                // If this tap switches tabs,
                                                // selection changes during
                                                // the delay and this does
                                                // nothing. If it does not
                                                // switch, glide back home
                                                // instead of staying between
                                                // tabs.
                                                snapCapsuleHomeIfStillSelected(selIdx, 160)
                                            }
                                            break
                                        }
                                        val dx = change.position.x - change.previousPosition.x
                                        accum += dx
                                        // Wait for a clear horizontal move
                                        // before claiming the gesture, so
                                        // taps (and vertical scrolls) still work.
                                        if (!dragging && kotlin.math.abs(accum) < dragThresholdPx) continue
                                        val wasDragging = dragging
                                        dragging = true
                                        change.consume()
                                        // Capsule follows the finger EXACTLY
                                        // (moon's 2026-11-07, mpvRx video):
                                        // its centre sits under the finger,
                                        // not offset from it. The old code
                                        // moved it by the finger's delta
                                        // (startCenterX + accum), so the
                                        // capsule kept its distance from the
                                        // finger — press on Channels and the
                                        // capsule on Home would slide in
                                        // parallel but never come under the
                                        // finger. Now the centre IS the
                                        // finger's X, clamped to the
                                        // first/last tab centres so it can't
                                        // leave the bar. A plain tap never
                                        // engages, so it still slides to the
                                        // tab with the spring.
                                        // (Bounds are in Row-content coords;
                                        // add the padding to match pillCenterX.)
                                        val firstCenter = tabBounds.firstOrNull()?.center?.x
                                        val lastCenter = tabBounds.lastOrNull()?.center?.x
                                        if (firstCenter != null && lastCenter != null
                                            && firstCenter != 0f && lastCenter != 0f
                                        ) {
                                            val minCenter = firstCenter + rowHPaddingPx
                                            val maxCenter = lastCenter + rowHPaddingPx
                                            fingerX = change.position.x.coerceIn(minCenter, maxCenter)
                                            // Drag feel (rewritten 2026-11-09:
                                            // moon — "capsule dragging is not
                                            // perfect"). The old code launched a
                                            // spring animation on the first
                                            // engage and then cancelled +
                                            // relaunched it on EVERY pointer
                                            // event. A spring that is thrown
                                            // away 100+ times per second never
                                            // settles, so on this phone the
                                            // capsule crawled behind the finger,
                                            // and the coroutine churn made the
                                            // pill stutter while the list
                                            // underneath was scrolling.
                                            // Now it is one plain snapTo per
                                            // event (no coroutines, no
                                            // allocation): a fast exponential
                                            // follow, so the capsule runs to the
                                            // finger from its tab and then sits
                                            // under it 1:1, while still gliding
                                            // if touch events arrive sparsely.
                                            capsuleAnim.job?.cancel()
                                            capsuleAnim.job = null
                                            capsuleAnim.target = null
                                            capsuleDragging = true
                                            val follow = if (wasDragging) 0.85f else 0.45f
                                            val cur = dragPillX ?: pillCenterX.value
                                            val next = cur + (fingerX - cur) * follow
                                            // Plain state write: no coroutine, no
                                            // Animatable, so a fast drag costs
                                            // nothing. Animatable.snapTo cannot
                                            // even be called here —
                                            // awaitPointerEventScope is a
                                            // restricted scope.
                                            if (kotlin.math.abs(next - cur) > 0.05f) {
                                                dragPillX = next
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    ) {
                        // Pill background: blurred, black-tinted, bordered.
                        // matchParentSize so it sizes to the tabs Row.
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(pillShape)
                                .then(
                                    when {
                                        // Pill looks (moon 2026-12-16, Settings
                                        // -> Appearance -> Bottom pill):
                                        // 0 blur+border, 1 blur,
                                        // 2 translucent+border, 3 translucent,
                                        // 4 solid, 5 white glass.
                                        AppUiState.pillStyle == 4 ->
                                            Modifier.background(Color(0xFF151A24))
                                        AppUiState.pillStyle == 2 || AppUiState.pillStyle == 3 ->
                                            Modifier.background(Color(0xFF121620).copy(alpha = AppUiState.pillDarkness / 100f))
                                        screenSwitching ->
                                            Modifier.background(
                                                if (AppUiState.pillStyle == 5) {
                                                    Color.White.copy(alpha = 0.14f)
                                                } else {
                                                    Color.Black.copy(alpha = 0.80f)
                                                }
                                            )
                                        // Dark base under the blur
                                        // (moon 2026-12-17 video): after
                                        // a screen switch Haze needs a
                                        // moment to capture the new
                                        // screen; without this the pill
                                        // showed clear glass for seconds
                                        // before the frost appeared.
                                        else -> Modifier
                                            .background(
                                                if (AppUiState.pillStyle == 5) {
                                                    Color.White.copy(alpha = 0.14f)
                                                } else {
                                                    Color.Black.copy(
                                                        alpha = (AppUiState.pillDarkness / 100f) * 0.72f,
                                                    )
                                                },
                                            )
                                            .hazeEffect(hazeState) {
                                            style = if (AppUiState.pillStyle == 5) {
                                                HazeStyle(
                                                    backgroundColor = Color.White.copy(alpha = 0.12f),
                                                    tint = HazeTint(Color.White.copy(alpha = 0.10f)),
                                                    blurRadius = 6.dp,
                                                    noiseFactor = 0f,
                                                )
                                            } else {
                                                HazeStyle(
                                                    backgroundColor = Color.Black.copy(alpha = AppUiState.pillDarkness / 100f),
                                                    tint = HazeTint(Color.Black.copy(alpha = (AppUiState.pillDarkness * 0.73f) / 100f)),
                                                    blurRadius = minOf(AppUiState.pillBlurDp, 6).dp,
                                                    noiseFactor = 0f,
                                                )
                                            }
                                            // Dark frost hides detail, so
                                            // blur at 1/10 resolution:
                                            // ~6x fewer pixels than 0.25
                                            // (moon 2026-12-17 heat).
                                            inputScale = HazeInputScale.Fixed(0.1f)
                                        }
                                    },
                                )
                                .then(
                                    if (AppUiState.pillStyle == 0 ||
                                        AppUiState.pillStyle == 2 ||
                                        AppUiState.pillStyle == 5
                                    ) {
                                        Modifier.border(
                                            1.dp,
                                            Color.White.copy(alpha = AppUiState.pillBorder / 100f),
                                            pillShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                        // The sliding capsule (behind the tabs): it fills
                        // the whole selected slot — Nuvio's shape. Fully
                        // rounded, frosted white, 50dp tall (bar height
                        // minus 4dp top and bottom) so it reads as a wide
                        // horizontal capsule, never a rounded square.
                        if (indReady) {
                            // Height = measured bar height minus 3dp top and
                            // bottom (2026-11-09). This is what makes the
                            // capsule sit perfectly centred with an even gap
                            // at both ends: it no longer depends on a guessed
                            // 47dp, so it stays right when the icon/label row
                            // grows with the system font size, and it can
                            // never poke out of the bar's rounded ends.
                            val capsuleHPx = if (barHeightPx > 0) {
                                (barHeightPx - capsuleInsetPx * 2).coerceAtLeast(1f)
                            } else with(density) { 40.dp.toPx() }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .offset {
                                        IntOffset(
                                            ((dragPillX ?: pillCenterX.value) - (indW.value - capsuleInsetPx) / 2).roundToInt(),
                                            0,
                                        )
                                    }
                                    .size(
                                        with(density) { (indW.value - capsuleInsetPx).coerceAtLeast(1f).toDp() },
                                        with(density) { capsuleHPx.toDp() },
                                    )
                                    // Full pill shape, same as the bar, so the
                                    // curved ends nest inside it.
                                    .clip(RoundedCornerShape(50))
                                    // Brighter while the finger holds it, so a
                                    // drag reads as "I grabbed it" (2026-11-09).
                                    .background(
                                        Color.White.copy(alpha = (AppUiState.pillCapsule + if (capsuleDragging) 8 else 0) / 100f)
                                    ),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Bar height (moon 2026-11-09: "55 or 58"):
                                // 10dp top + 10dp bottom around the tab
                                // column, so the bar is ~57dp tall.
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                        ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == tab.screen
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coords ->
                                        tabBounds[idx] = coords.boundsInParent()
                                    }
                                    // No ripple (moon's 2026-11-07): the
                                    // default ripple drew a second rounded
                                    // rect around the capsule. Only the
                                    // capsule is the selection now.
                                    .clickable(
                                        interactionSource = tabInteractionSource,
                                        indication = null,
                                    ) { goTab(tab.screen) }
                                    // 2dp breathing room above/below the
                                    // icon + label stack (part of the
                                    // ~48dp bar, moon 2026-11-09).
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    if (selected) tab.iconFilled else tab.iconOutlined,
                                    contentDescription = tab.label,
                                    tint = if (selected) MsColors.Accent else Color(0xFF98989F),
                                    // 22dp (moon 2026-11-09: bar back to ~48dp;
                                    // was 20dp in the too-small pill, 24dp before).
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = tab.label,
                                    // Inter (moon 2026-11-09: the labels were
                                    // rendering in his handwriting system
                                    // font — this Text passes its own bare
                                    // style, which replaces the theme
                                    // default, so the font must be set here).
                                    fontFamily = Inter,
                                    // 10sp (moon 2026-11-09: "make labels
                                    // bigger"; was 9sp).
                                    fontSize = 10.sp,
                                    // Tight label: the default
                                    // includeFontPadding adds ~2dp of empty
                                    // ascent/descent around the label, which
                                    // was the visible gap between the icon and
                                    // the text and under the text. An 11sp line
                                    // height keeps the two glued.
                                    lineHeight = 11.sp,
                                    style = androidx.compose.ui.text.TextStyle(
                                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(
                                            includeFontPadding = false,
                                        ),
                                    ),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MsColors.Accent else Color(0xFF98989F),
                                )
                            }
                        }
                    }
                }
            }
            // In-app toast overlay (above content, below nothing — it's last).
            com.moon.moonstream.ui.components.MsToastHost(
                state = com.moon.moonstream.ui.components.MsToast.host,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            // Player rotation blackout (moon's 2026-11-15): covers the
            // window while it turns, so the tilt is never visible. Eats
            // touches while up so nothing can be tapped mid-transition.
            if (blackoutAlpha > 0.01f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = blackoutAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {},
                )
            }
        }
    }
}
