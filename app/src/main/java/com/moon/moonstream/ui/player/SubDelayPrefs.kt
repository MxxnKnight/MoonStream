package com.moon.moonstream.ui.player

import android.content.Context
import android.graphics.Color

/**
 * Per-entry subtitle prefs, set from the player's Subs sheet.
 * Delay: the server shifts SRT/VTT cue timestamps when ?delayMs= is present.
 * Appearance: applied to the player's SubtitleView (moon's pick 2026-11-02 —
 * all subtitle settings live in the player).
 */
object SubDelayPrefs {
    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("player_prefs", Context.MODE_PRIVATE)

    fun get(ctx: Context, mediaId: Long): Long =
        prefs(ctx).getLong("sub_delay_$mediaId", 0L)

    fun set(ctx: Context, mediaId: Long, ms: Long) {
        prefs(ctx).edit().putLong("sub_delay_$mediaId", ms).apply()
    }

    fun getTextSize(ctx: Context, mediaId: Long): Float =
        prefs(ctx).getFloat("sub_size_$mediaId", 0.06f)

    fun setTextSize(ctx: Context, mediaId: Long, v: Float) {
        prefs(ctx).edit().putFloat("sub_size_$mediaId", v).apply()
    }

    fun getStrokeOn(ctx: Context, mediaId: Long): Boolean =
        prefs(ctx).getBoolean("sub_stroke_$mediaId", true)

    fun setStrokeOn(ctx: Context, mediaId: Long, on: Boolean) {
        prefs(ctx).edit().putBoolean("sub_stroke_$mediaId", on).apply()
    }

    fun getTextColor(ctx: Context, mediaId: Long): Int =
        prefs(ctx).getInt("sub_text_color_$mediaId", Color.WHITE)

    fun setTextColor(ctx: Context, mediaId: Long, color: Int) {
        prefs(ctx).edit().putInt("sub_text_color_$mediaId", color).apply()
    }

    fun getStrokeColor(ctx: Context, mediaId: Long): Int =
        prefs(ctx).getInt("sub_stroke_color_$mediaId", Color.BLACK)

    fun setStrokeColor(ctx: Context, mediaId: Long, color: Int) {
        prefs(ctx).edit().putInt("sub_stroke_color_$mediaId", color).apply()
    }

    /**
     * Subtitle vertical position as bottom-padding fraction (0f = at the
     * very bottom, 0.4f = 40% up). Fixes subtitles being cropped when the
     * video is zoomed (moon's pick 2026-11-02).
     */
    fun getPosition(ctx: Context, mediaId: Long): Float =
        prefs(ctx).getFloat("sub_pos_$mediaId", 0.08f)

    fun setPosition(ctx: Context, mediaId: Long, v: Float) {
        prefs(ctx).edit().putFloat("sub_pos_$mediaId", v).apply()
    }

    /**
     * Subtitle typeface id ("system" / "inter" / "serif" /
     * "malayalam"). GLOBAL, not per-title: a typeface is taste, not
     * a per-title tweak like delay or position (moon's 2026-11-18).
     */
    fun getFont(ctx: Context): String =
        when (val saved = prefs(ctx).getString("sub_font", "system")) {
            // Removed display/decorative choices migrate to the closest
            // subtitle-proven sans instead of silently becoming System.
            "poppins" -> "roboto"
            "montserrat", "open" -> "ubuntu"
            "noto" -> "roboto"
            "lato" -> "pt"
            "chilanka" -> "baloo"
            null -> "system"
            else -> saved
        }

    fun setFont(ctx: Context, fontId: String) {
        prefs(ctx).edit().putString("sub_font", fontId).apply()
    }

    /** Global subtitle weight. Bold preserves the previous look. */
    fun getFontBold(ctx: Context): Boolean =
        prefs(ctx).getBoolean("sub_font_bold", true)

    fun setFontBold(ctx: Context, bold: Boolean) {
        prefs(ctx).edit().putBoolean("sub_font_bold", bold).apply()
    }

    /** Global subtitle letter spacing in em (0 = font default). */
    fun getLetterSpacing(ctx: Context): Float =
        prefs(ctx).getFloat("sub_letter_spacing", 0f).coerceIn(-0.05f, 0.30f)

    fun setLetterSpacing(ctx: Context, v: Float) {
        prefs(ctx).edit().putFloat("sub_letter_spacing", v.coerceIn(-0.05f, 0.30f)).apply()
    }

    /** Global subtitle line-height multiplier (1 = font default). */
    fun getLineSpacing(ctx: Context): Float =
        prefs(ctx).getFloat("sub_line_spacing", 1f).coerceIn(0.8f, 2.0f)

    fun setLineSpacing(ctx: Context, v: Float) {
        prefs(ctx).edit().putFloat("sub_line_spacing", v.coerceIn(0.8f, 2.0f)).apply()
    }

    /** Global subtitle stroke width as a fraction of font size. */
    fun getStrokeWidth(ctx: Context): Float =
        prefs(ctx).getFloat("sub_stroke_width", 0.14f).coerceIn(0.02f, 0.35f)

    fun setStrokeWidth(ctx: Context, v: Float) {
        prefs(ctx).edit().putFloat("sub_stroke_width", v.coerceIn(0.02f, 0.35f)).apply()
    }
}
