package com.moon.moonstream.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moon.moonstream.R
import com.moon.moonstream.ui.state.AppUiState

// ---------------------------------------------------------------------------
// Design tokens — taken from the approved mockup. Use these, never raw
// Material3 defaults.
//
// v0.3.1: Accent + backgrounds are DYNAMIC — they read AppUiState (accent
// picker + pure AMOLED toggle, persisted). Because the backing fields are
// Compose mutableState, every composable that reads MsColors recomposes
// instantly when the user changes them in Settings → Appearance.
// ---------------------------------------------------------------------------
object MsColors {
    /** Primary accent — follows the Settings → Appearance accent picker. */
    val Accent: Color
        get() = AppUiState.accent.color

    /** Text/icons drawn ON the accent (dark, readable on all accents). */
    val OnAccent: Color
        get() = AppUiState.accent.onColor

    /**
     * Signature glow family — follows the accent picker. Drives the server
     * card border/inner glow and the splash ambient animation, so the app's
     * "aura" matches the accent. Works with AMOLED on or off.
     */
    val GlowLight: Color
        get() = AppUiState.accent.glowLight
    val GlowDeep: Color
        get() = AppUiState.accent.glowDeep
    /** Darkest glow tone, for gradient edge stops. */
    val GlowDark: Color
        get() = AppUiState.accent.glowDeep.copy(alpha = 0.55f)

    val Bg: Color
        get() = if (AppUiState.amoled) Color(0xFF000000) else Color(0xFF0E1116)
    val Surface: Color
        get() = if (AppUiState.amoled) Color(0xFF181818) else Color(0xFF161B24)
    val SurfaceAlt: Color
        get() = if (AppUiState.amoled) Color(0xFF222222) else Color(0xFF1E2532)
    val Blue = Color(0xFF6A9BFF)        // sparing use (e.g. ANIME badge)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9AA0A6)
    val TrackOff: Color
        get() = if (AppUiState.amoled) Color(0xFF2A2A2A) else Color(0xFF3A4356)
    val Divider: Color
        get() = if (AppUiState.amoled) Color(0xFF1C1C1C) else Color(0xFF232A38)
    /** Hairline card border for AMOLED (moon's request 2026-11-03):
     *  pure black melts cards together, so a 1dp white-at-8% outline
     *  defines boundaries without killing the AMOLED look.
     *  Off when AMOLED is off, or when the user disables the toggle. */
    val CardBorder: Color
        get() = if (AppUiState.amoled && AppUiState.amoledCardBorders)
                    Color.White.copy(alpha = 0.08f)
                else Color.Transparent
    /** Player HUD glass: white normally, black in AMOLED so bright
     *  video scenes do not wash out the controls (moon's 2026-12-11). */
    val PlayerHudBg: Color
        get() = if (AppUiState.amoled) Color.Black.copy(alpha = 0.55f)
                else Color.White.copy(alpha = 0.12f)
    val PlayerHudBgStrong: Color
        get() = if (AppUiState.amoled) Color.Black.copy(alpha = 0.62f)
                else Color.White.copy(alpha = 0.14f)
    /** mpvRx-style hairline outline, black HUD only (moon's 2026-12-13).
     *  White HUD stays borderless. */
    val PlayerHudBorder: Color
        get() = if (AppUiState.amoled) Color.White.copy(alpha = 0.28f)
                else Color.Transparent
}

object MsRadii {
    val Card = 20.dp
    val Field = 16.dp
    val Poster = 16.dp
    val Chip = 8.dp
}

// ---------------------------------------------------------------------------
// Bundled fonts. The target device's handwriting system font restyles any UI
// that falls back to the system default — so every family below is bundled
// and forced through the typography styles; no style may fall back to the
// system default.
//   - Inter: body/UI text (readability)
//   - Doto: display + headline styles (main screen titles, NoxMedia-style)
//   - Redaction35: accents/metas (serif counterpoint, applied per-screen)
// ---------------------------------------------------------------------------
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

val Doto = FontFamily(
    Font(R.font.doto_regular, FontWeight.Normal),
    Font(R.font.doto_bold, FontWeight.Bold),
)

val Redaction35 = FontFamily(
    Font(R.font.redaction35_regular, FontWeight.Normal),
    Font(R.font.redaction35_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.redaction35_bold, FontWeight.Bold),
)

// Subtitle typefaces (moon's 2026-11-18): preview families for the
// player's subtitle font picker. Single-weight families — the
// picker buttons show the selected Regular/Bold subtitle weight.
val Roboto = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_bold, FontWeight.Bold),
)

val Ubuntu = FontFamily(
    Font(R.font.ubuntu_regular, FontWeight.Normal),
    Font(R.font.ubuntu_bold, FontWeight.Bold),
)

val RobotoCondensed = FontFamily(
    Font(R.font.roboto_condensed_regular, FontWeight.Normal),
    Font(R.font.roboto_condensed_bold, FontWeight.Bold),
)

val PtSans = FontFamily(
    Font(R.font.pt_sans_regular, FontWeight.Normal),
    Font(R.font.pt_sans_bold, FontWeight.Bold),
)

val NotoSerif = FontFamily(
    Font(R.font.noto_serif_regular, FontWeight.Normal),
    Font(R.font.noto_serif_bold, FontWeight.Bold),
)

val NunitoSans = FontFamily(
    Font(R.font.nunito_sans_regular, FontWeight.Normal),
    Font(R.font.nunito_sans_bold, FontWeight.Bold),
)

val NotoSansMalayalam = FontFamily(
    Font(R.font.noto_sans_malayalam_regular, FontWeight.Normal),
    Font(R.font.noto_sans_malayalam_bold, FontWeight.Bold),
)

val Manjari = FontFamily(
    Font(R.font.manjari_regular, FontWeight.Normal),
    Font(R.font.manjari_bold, FontWeight.Bold),
)

val Gayathri = FontFamily(
    Font(R.font.gayathri_regular, FontWeight.Normal),
    Font(R.font.gayathri_bold, FontWeight.Bold),
)

val AnekMalayalam = FontFamily(
    Font(R.font.anek_malayalam_regular, FontWeight.Normal),
    Font(R.font.anek_malayalam_bold, FontWeight.Bold),
)

val BalooChettan = FontFamily(
    Font(R.font.baloo_chettan_regular, FontWeight.Normal),
    Font(R.font.baloo_chettan_bold, FontWeight.Bold),
)

/** Public extension: apply Doto display font to any TextStyle. */
fun TextStyle.doto() = copy(fontFamily = Doto)

private fun Typography.withBrandFonts(): Typography {
    fun TextStyle.inter() = copy(fontFamily = Inter)
    return copy(
        displayLarge = displayLarge.doto(),
        displayMedium = displayMedium.doto(),
        displaySmall = displaySmall.doto(),
        headlineLarge = headlineLarge.doto(),
        headlineMedium = headlineMedium.doto(),
        headlineSmall = headlineSmall.doto(),
        titleLarge = titleLarge.inter(),
        titleMedium = titleMedium.inter(),
        titleSmall = titleSmall.inter(),
        bodyLarge = bodyLarge.inter(),
        bodyMedium = bodyMedium.inter(),
        bodySmall = bodySmall.inter(),
        labelLarge = labelLarge.inter(),
        labelMedium = labelMedium.inter(),
        labelSmall = labelSmall.inter(),
    )
}

@Composable
fun MoonStreamTheme(content: @Composable () -> Unit) {
    // Built inside the composable (not a static val) so the scheme follows
    // the live accent / AMOLED state on every recomposition.
    val scheme = darkColorScheme(
        primary = MsColors.Accent,
        onPrimary = MsColors.OnAccent,
        secondary = MsColors.Blue,
        background = MsColors.Bg,
        surface = MsColors.Surface,
        surfaceVariant = MsColors.SurfaceAlt,
        onBackground = MsColors.TextPrimary,
        onSurface = MsColors.TextPrimary,
        onSurfaceVariant = MsColors.TextSecondary,
        outline = MsColors.Divider,
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography().withBrandFonts(),
        content = content,
    )
}
