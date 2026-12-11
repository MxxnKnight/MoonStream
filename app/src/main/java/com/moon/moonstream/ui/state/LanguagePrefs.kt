package com.moon.moonstream.ui.state

import android.content.Context

/**
 * First/second language preference for the in-app player.
 *
 * Stored with the same short labels the indexer writes into the DB ("Mal",
 * "Eng", …) so a preference can be compared against a subtitle row directly.
 * The player asks for the first choice, falls back to the second when the
 * first isn't available, and only then leaves tracks to the file.
 */
object LanguagePrefs {

    /** Languages worth offering in Settings (matches FilenameParser's map). */
    val CHOICES = listOf("Mal", "Eng", "Hin", "Tam", "Tel", "Kan", "Jap", "Kor")

    /** Meaning "no preference" in a slot. */
    const val NONE = "None"

    private const val KEY_SUB_FIRST = "lang_sub_first"
    private const val KEY_SUB_SECOND = "lang_sub_second"
    private const val KEY_AUDIO_FIRST = "lang_audio_first"
    private const val KEY_AUDIO_SECOND = "lang_audio_second"
    private const val KEY_DOUBLE_TAP_CENTER_PAUSE = "player_dt_center_pause"
    private const val KEY_HOLD_TO_SPEED = "player_hold_to_speed"
    private const val KEY_HOLD_SPEED = "player_hold_speed"
    private const val KEY_PLAYER_BRIGHTNESS = "player_brightness_percent"
    private const val KEY_SEEKBAR_STYLE = "player_seekbar_style"
    private const val KEY_VIDEO_FILTER = "player_video_filter"
    private const val KEY_VIDEO_FILTER_STRENGTH = "player_video_filter_strength"

    fun subtitleFirst(context: Context): String =
        SettingsPrefs.getString(context, KEY_SUB_FIRST, "Mal")

    fun subtitleSecond(context: Context): String =
        SettingsPrefs.getString(context, KEY_SUB_SECOND, "Eng")

    fun audioFirst(context: Context): String =
        SettingsPrefs.getString(context, KEY_AUDIO_FIRST, "Mal")

    fun audioSecond(context: Context): String =
        SettingsPrefs.getString(context, KEY_AUDIO_SECOND, "Eng")

    fun setSubtitleFirst(context: Context, label: String) =
        SettingsPrefs.setString(context, KEY_SUB_FIRST, label)

    fun setSubtitleSecond(context: Context, label: String) =
        SettingsPrefs.setString(context, KEY_SUB_SECOND, label)

    fun setAudioFirst(context: Context, label: String) =
        SettingsPrefs.setString(context, KEY_AUDIO_FIRST, label)

    fun setAudioSecond(context: Context, label: String) =
        SettingsPrefs.setString(context, KEY_AUDIO_SECOND, label)

    /** Double-tap the middle of the video pauses/plays (moon's 2026-11-18). Off by default. */
    fun doubleTapCenterPause(context: Context): Boolean =
        SettingsPrefs.getBool(context, KEY_DOUBLE_TAP_CENTER_PAUSE, false)

    fun setDoubleTapCenterPause(context: Context, enabled: Boolean) =
        SettingsPrefs.setBool(context, KEY_DOUBLE_TAP_CENTER_PAUSE, enabled)

    /** Hold the video to play faster (moon's pick 2026-12-09). Off by default. */
    fun holdToSpeed(context: Context): Boolean =
        SettingsPrefs.getBool(context, KEY_HOLD_TO_SPEED, false)

    fun setHoldToSpeed(context: Context, enabled: Boolean) =
        SettingsPrefs.setBool(context, KEY_HOLD_TO_SPEED, enabled)

    /** Hold-to-speed multiplier: 2x, 3x, 4x, or 5x. */
    fun holdSpeed(context: Context): Int =
        SettingsPrefs.getInt(context, KEY_HOLD_SPEED, 2).coerceIn(2, 5)

    fun setHoldSpeed(context: Context, speed: Int) =
        SettingsPrefs.setInt(context, KEY_HOLD_SPEED, speed.coerceIn(2, 5))

    /** Last brightness set with the player gesture, or null if never set. */
    fun playerBrightness(context: Context): Float? {
        val percent = SettingsPrefs.getInt(context, KEY_PLAYER_BRIGHTNESS, -1)
        return if (percent in 0..100) percent / 100f else null
    }

    fun setPlayerBrightness(context: Context, brightness: Float) =
        SettingsPrefs.setInt(
            context,
            KEY_PLAYER_BRIGHTNESS,
            (brightness.coerceIn(0f, 1f) * 100f).toInt(),
        )

    /** Seekbar style: 0 Moon, 1 iOS, 2 Material, 3 Slim, 4 Segmented. */
    fun seekbarStyle(context: Context): Int =
        SettingsPrefs.getInt(context, KEY_SEEKBAR_STYLE, 0).coerceIn(0, 4)

    fun setSeekbarStyle(context: Context, style: Int) =
        SettingsPrefs.setInt(context, KEY_SEEKBAR_STYLE, style.coerceIn(0, 4))

    /** Video filter preset: 0 None, 1 Natural, 2 Vivid, 3 Cinematic,
     *  4 Anime, 5 Clean. */
    fun videoFilter(context: Context): Int =
        SettingsPrefs.getInt(context, KEY_VIDEO_FILTER, 0).coerceIn(0, 5)

    fun setVideoFilter(context: Context, preset: Int) =
        SettingsPrefs.setInt(context, KEY_VIDEO_FILTER, preset.coerceIn(0, 5))

    /** Video filter strength percent, 0..100. */
    fun videoFilterStrength(context: Context): Int =
        SettingsPrefs.getInt(context, KEY_VIDEO_FILTER_STRENGTH, 70).coerceIn(0, 100)

    fun setVideoFilterStrength(context: Context, strength: Int) =
        SettingsPrefs.setInt(
            context,
            KEY_VIDEO_FILTER_STRENGTH,
            strength.coerceIn(0, 100),
        )

    /** ISO-639-2 code Media3 understands, or null for "no preference". */
    private val ISO = mapOf(
        "Mal" to "mal",
        "Eng" to "eng",
        "Hin" to "hin",
        "Tam" to "tam",
        "Tel" to "tel",
        "Kan" to "kan",
        "Jap" to "jpn",
        "Kor" to "kor",
    )

    fun iso(label: String): String? = ISO[label]

    /**
     * True when an indexed value belongs to [label]. Handles "Mal"/"mal",
     * "malayalam" and mismatched casing without a lookup table per call.
     */
    fun matches(dbValue: String, label: String): Boolean {
        if (label.isBlank() || label == NONE) return false
        val a = dbValue.trim().lowercase()
        val b = label.trim().lowercase()
        if (a.isEmpty() || a == "unknown") return false
        if (a == b) return true
        if (a.length >= 3 && b.length >= 3 && a.take(3) == b.take(3)) return true
        return a.startsWith(b) || b.startsWith(a)
    }

    /** First choice actually present in [languages], or null when neither is. */
    fun chooseSubtitle(languages: List<String>, first: String, second: String): String? =
        when {
            first != NONE && languages.any { matches(it, first) } -> first
            second != NONE && languages.any { matches(it, second) } -> second
            else -> null
        }
}
