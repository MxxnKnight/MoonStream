package com.moon.moonstream.ui.state

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.moon.moonstream.R
import com.moon.moonstream.index.StremioIds
import com.moon.moonstream.index.db.MsDatabase
import com.moon.moonstream.cache.CacheManager
import com.moon.moonstream.cache.StorageJanitor
import com.moon.moonstream.server.ServedFiles
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Phase 1: in-memory UI state shared across screens (fake data, no backend).
 * TODO(Phase 2+): replace with real ViewModels backed by Room + TDLib.
 */

/**
 * Accent choices for Settings → Appearance. Persisted in SharedPreferences.
 *
 * Each accent carries its full color family:
 * - color / onColor: the UI accent (buttons, switches, progress) + text on it.
 * - glowLight / glowDeep: the signature gradient family — drives the server
 *   card border + inner glow and the splash screen ambient animation, so the
 *   whole app's "aura" follows the accent.
 * - logoRes: per-accent transparent splash logo (null = default app logo).
 */
enum class MsAccent(
    val label: String,
    val color: Color,
    val onColor: Color,
    val glowLight: Color,
    val glowDeep: Color,
    val logoRes: Int? = null,
) {
    LIME(
        "Moon Lime", Color(0xFF7DD956), Color(0xFF0E1116),
        glowLight = Color(0xFFB8F59B), glowDeep = Color(0xFF2E7A1E),
        logoRes = R.drawable.logo_lime,
    ),
    EMBER(
        "Moon Ember", Color(0xFFFF8A3D), Color(0xFF0E1116),
        glowLight = Color(0xFFFFB37D), glowDeep = Color(0xFF9B4A1A),
        logoRes = R.drawable.logo_moon_ember,
    ),
    VIOLET(
        "Moon Violet", Color(0xFFB388FF), Color(0xFF0E1116),
        glowLight = Color(0xFFD3B8FF), glowDeep = Color(0xFF5E35B1),
        logoRes = R.drawable.logo_moon_violet,
    ),
    MOON_BLUE(
        "Moon Blue", Color(0xFF3B82F6), Color(0xFF0E1116),
        glowLight = Color(0xFF7DB4FF), glowDeep = Color(0xFF0B3FA0),
        logoRes = R.drawable.logo_moon_blue,
    ),
    MOON_GOLD(
        "Moon Gold", Color(0xFFFFAA33), Color(0xFF0E1116),
        glowLight = Color(0xFFFFD27D), glowDeep = Color(0xFF8A5A18),
        logoRes = R.drawable.logo_moon_gold,
    ),
    MOON_SILVER(
        "Moon Silver", Color(0xFFC9D4E3), Color(0xFF0E1116),
        glowLight = Color(0xFFFFFFFF), glowDeep = Color(0xFF6B7686),
        logoRes = R.drawable.logo_moon_silver,
    ),
}

data class LogLine(val time: String, val tag: String, val message: String)

object AppUiState {
    /** Saved scroll positions per screen, so Back returns to where you were
     *  (moon's bug 2026-11-01: Logs -> Back landed at top of Settings). */
    private val scrollPositions = mutableMapOf<String, Int>()
    fun saveScroll(key: String, value: Int) { scrollPositions[key] = value }
    fun restoreScroll(key: String): Int = scrollPositions[key] ?: 0
    var serverOn by mutableStateOf(false)
    var port by mutableStateOf(8080)
    /** Separate port for raw file/subtitle bytes (PLAN.md Phase 4). */
    var streamPort by mutableStateOf(8081)

    // Appearance (persisted)
    var accent by mutableStateOf(MsAccent.MOON_BLUE)
    var amoled by mutableStateOf(false)
    /** AMOLED hairline card borders (moon's request 2026-11-03). Default on. */
    var amoledCardBorders by mutableStateOf(true)
    /** Bottom pill look (moon 2026-12-16): 0 blur+border, 1 blur,
     *  2 translucent+border, 3 translucent, 4 solid, 5 white glass. */
    var pillStyle by mutableStateOf(0)
    /** Bottom pill customization (moon 2026-12-16): blur radius dp,
     *  darkness percent, border strength percent, capsule gloss percent. */
    var pillBlurDp by mutableStateOf(4)
    var pillDarkness by mutableStateOf(82)
    var pillBorder by mutableStateOf(22)
    var pillCapsule by mutableStateOf(22)
    /** Settings sub-screen route (moon's bug 2026-11-04: preserve across tab switches).
     *  Null = main settings list, otherwise the section name. */
    var settingsRoute by mutableStateOf<String?>(null)

    // Telegram login state is driven by the real backend's authState;
    // loggedIn here mirrors it for the splash router.
    var loggedIn by mutableStateOf(false)

    // Cache: the limit is a real persisted setting; the used amount is
    // measured from the whole cache — the app cache dir plus Telegram's
    // downloaded video bytes (streamCacheMb below is the video part alone).
    var cacheUsedMb by mutableStateOf(0)
    var cacheMaxMb by mutableStateOf(2048)
    /**
     * Seconds of video the in-app player keeps buffered in memory
     * (Settings "Buffer (seconds)"). Default 50 — what Media3 does
     * when nothing is configured. This is the ONE buffer setting
     * (moon's 2026-11-12 single-buffer change): it decides both how
     * long a network hiccup can last before playback stalls AND how
     * far ahead the app downloads from Telegram (one 1 MB chunk per
     * second, see LowStorageWindow.prefetchChunks). Read once per
     * player instance (AppScreen.Player builds a new one each time),
     * so a change applies to the next video you open.
     */
    var playerBufferS by mutableStateOf(50)
    /** MB under filesDir/tdlib_files — bytes Telegram downloaded while playing video. Read-only. */
    var streamCacheMb by mutableStateOf(0)

    // Logs (fake lines; TODO Phase 4: real ring buffer from the server)
    val logLines = mutableStateListOf<LogLine>()

    var currentIp by mutableStateOf("127.0.0.1")

    val manifestLink: String
        get() = "http://$currentIp:$port/manifest.json"

    fun toggleServer(context: Context) {
        if (!serverOn && !com.moon.moonstream.util.isOnline(context)) {
            com.moon.moonstream.ui.components.MsToast.show(
                "No internet connection — server needs internet",
            )
            return
        }
        if (!serverOn) {
            val ip = com.moon.moonstream.server.MoonStreamServer.getLocalIpAddress()
            currentIp = ip
            com.moon.moonstream.server.MoonStreamServerService.start(context, port, streamPort)
        } else {
            com.moon.moonstream.server.MoonStreamServerService.stop(context)
        }
    }

    private var connectivityWatched = false

    /** Offline awareness (moon 2026-12-17): toast when internet is
     *  off at open, drops mid-use, or comes back. Library browsing
     *  stays usable offline; only network actions are guarded. */
    private fun watchConnectivity(context: Context) {
        if (connectivityWatched) return
        connectivityWatched = true
        val appContext = context.applicationContext
        var wasOnline = com.moon.moonstream.util.isOnline(appContext)
        if (!wasOnline) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                com.moon.moonstream.ui.components.MsToast.show(
                    "No internet connection — library only",
                )
            }, 2500)
        }
        try {
            val cm = appContext.getSystemService(
                android.net.ConnectivityManager::class.java,
            ) ?: return
            cm.registerDefaultNetworkCallback(
                object : android.net.ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: android.net.Network) {
                        if (!wasOnline) {
                            wasOnline = true
                            com.moon.moonstream.ui.components.MsToast.show("Back online")
                        }
                    }
                    override fun onLost(network: android.net.Network) {
                        if (wasOnline &&
                            !com.moon.moonstream.util.isOnline(appContext)
                        ) {
                            wasOnline = false
                            com.moon.moonstream.ui.components.MsToast.show(
                                "No internet connection",
                            )
                        }
                    }
                },
            )
        } catch (e: Exception) { /* watcher is best effort */ }
    }

    private const val PREFS = "moonstream_prefs"

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        accent = MsAccent.values().find { it.name == prefs.getString("accent", null) }
            ?: MsAccent.MOON_BLUE
        amoled = prefs.getBoolean("amoled", false)
        amoledCardBorders = prefs.getBoolean("amoled_card_borders", true)
        pillStyle = prefs.getInt("pill_style", 0).coerceIn(0, 5)
        pillBlurDp = prefs.getInt("pill_blur_dp", 4).coerceIn(0, 24)
        pillDarkness = prefs.getInt("pill_darkness", 82).coerceIn(0, 100)
        pillBorder = prefs.getInt("pill_border", 22).coerceIn(0, 60)
        pillCapsule = prefs.getInt("pill_capsule", 22).coerceIn(0, 60)
        loggedIn = prefs.getBoolean("logged_in", false)
        cacheMaxMb = prefs.getInt("cache_max_mb", 2048).coerceAtLeast(0)
        playerBufferS = prefs.getInt("player_buffer_s", 50).coerceIn(10, 300)
        currentIp = com.moon.moonstream.server.MoonStreamServer.getLocalIpAddress()
        watchConnectivity(context)
        if (logLines.isEmpty()) {
            seedFakeLogs()
        }
        // One-time backfill: rows created before the Stremio-ID scheme get
        // their stable tt/tg ID now, so the addon serves them to clients
        // like Nuvio without a rescan. Asks the database for only the
        // rows still missing an ID (moon's 2026-11-15) — the old version
        // loaded the whole library on every launch to find almost none.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = MsDatabase.get(context).mediaDao()
                dao.getMissingStremioId().forEach { m ->
                    dao.setStremioId(m.id, StremioIds.forMedia(m))
                }
            } catch (_: Exception) {
                // Best-effort: the server falls back to computing IDs on the
                // fly, so a failed backfill is never fatal.
            }
        }
        // Storage janitor (moon's 2026-11-20): keep the app small even
        // with a big library — auto-clean an overgrown stream cache,
        // enforce the Cache MB cap, and sweep server-served files gone
        // idle. Best effort; never blocks startup.
        CoroutineScope(Dispatchers.IO).launch {
            StorageJanitor.maybeAutoClean(context)
            StorageJanitor.enforceCacheCap(context)
            ServedFiles.maybeSweep()
        }
    }

    fun setAccent(a: MsAccent, context: Context) {
        accent = a
        // commit() (synchronous) — the theme must be on disk before this
        // returns, so a force-stop right after picking can never lose it.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("accent", a.name).commit()
    }

    fun setAmoled(on: Boolean, context: Context) {
        amoled = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("amoled", on).commit()
    }

    fun setAmoledCardBorders(on: Boolean, context: Context) {
        amoledCardBorders = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("amoled_card_borders", on).commit()
    }
    fun setPillStyle(style: Int, context: Context) {
        pillStyle = style.coerceIn(0, 5)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("pill_style", pillStyle).commit()
    }
    fun setPillBlurDp(v: Int, context: Context) {
        pillBlurDp = v.coerceIn(0, 24)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("pill_blur_dp", pillBlurDp).commit()
    }
    fun setPillDarkness(v: Int, context: Context) {
        pillDarkness = v.coerceIn(0, 100)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("pill_darkness", pillDarkness).commit()
    }
    fun setPillBorder(v: Int, context: Context) {
        pillBorder = v.coerceIn(0, 60)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("pill_border", pillBorder).commit()
    }
    fun setPillCapsule(v: Int, context: Context) {
        pillCapsule = v.coerceIn(0, 60)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("pill_capsule", pillCapsule).commit()
    }

    fun setLoggedIn(context: Context) {
        loggedIn = true
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("logged_in", true).apply()
    }

    fun setLoggedOut(context: Context) {
        loggedIn = false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("logged_in", false).apply()
    }

    fun setCacheMaxMb(mb: Int, context: Context) {
        cacheMaxMb = mb.coerceAtLeast(0)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("cache_max_mb", cacheMaxMb).apply()
    }

    /** Player buffer in seconds; clamped so a typo can't break playback. */
    fun setPlayerBufferS(seconds: Int, context: Context) {
        playerBufferS = seconds.coerceIn(10, 300)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("player_buffer_s", playerBufferS).apply()
    }

    /** Refresh the used-cache meter from the real total cache size
     *  (app cache dir + Telegram's downloaded video bytes). */
    fun refreshCacheUsed(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val mb = (CacheManager.totalCacheBytes(context) / (1024 * 1024)).toInt()
            val streamMb = (CacheManager.streamCacheBytes(context) / (1024 * 1024)).toInt()
            withContext(Dispatchers.Main) {
                cacheUsedMb = mb
                streamCacheMb = streamMb
            }
        }
    }

    fun addLog(tag: String, message: String) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        logLines.add(LogLine(t, tag, message))
    }

    fun clearLogs() {
        logLines.clear()
    }

    private fun seedFakeLogs() {
        val seeds = listOf(
            "APP" to "MoonStream 0.5.0 started (fake)",
            "SCAN" to "Auto-scan scheduled every 30s (fake)",
            "MATCH" to "Indexed 7,142 files across 4 channels (fake)",
            "SERVER" to "Addon server idle — flip the switch to start (fake)",
            "CACHE" to "Cache usage 312 MB of 2048 MB (fake)",
        )
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        val now = System.currentTimeMillis()
        seeds.forEachIndexed { i, (tag, msg) ->
            logLines.add(LogLine(fmt.format(Date(now - (seeds.size - i) * 4000L)), tag, msg))
        }
    }
}


