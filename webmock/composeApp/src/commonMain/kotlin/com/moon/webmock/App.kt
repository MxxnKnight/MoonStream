package com.moon.webmock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.moon.webmock.screens.PlayerLooks
import com.moon.webmock.screens.PlayerScreen
import com.moon.webmock.screens.SplashLook
import com.moon.webmock.screens.SplashLooks
import com.moon.webmock.screens.SplashScreen
import com.moon.webmock.screens.StatsScreen
import com.moon.webmock.theme.MoonStreamTheme
import com.moon.webmock.theme.MsColors
import com.moon.webmock.theme.doto

/**
 * Mockup switcher (moon's 2026-11-14): Stats stays (he wants to improve
 * it too), and the new Player redesign sits beside it. Stats shows in a
 * phone-width column (420dp) like the app on a phone; the Player is
 * landscape, so it takes the full page width below the switcher bar.
 * Short screen (phone landscape, moon's 2026-11-19 screenshot): the two
 * switcher rows ate the height the player needs, so they merge into one
 * row — the player gets ~50dp back.
 */
private enum class MockScreen(val label: String) {
    STATS("Stats"),
    PLAYER("Player"),
    SPLASH("Splash"),
}

@Composable
fun App() {
    MoonStreamTheme {
        var screen by remember { mutableStateOf(MockScreen.SPLASH) }
        var look by remember { mutableStateOf(PlayerLooks.current) }
        var splashLook by remember { mutableStateOf(SplashLook.MOON_PHASES) }

        // The pill rows, shared by the normal and compact bar layouts.
        @Composable
        fun ScreenPills() {
            Row(
                modifier = Modifier
                    .background(MsColors.SurfaceAlt, RoundedCornerShape(50))
                    .padding(4.dp),
            ) {
                MockScreen.entries.forEach { s ->
                    val selected = screen == s
                    Text(
                        s.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MsColors.OnAccent else MsColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) MsColors.Accent else Color.Transparent,
                            )
                            .clickable { screen = s }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                }
            }
        }

        @Composable
        fun LookPills() {
            Row(
                modifier = Modifier
                    .background(MsColors.SurfaceAlt, RoundedCornerShape(50))
                    .padding(4.dp),
            ) {
                PlayerLooks.all.forEach { option ->
                    val selected = look.id == option.id
                    Text(
                        option.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MsColors.OnAccent else MsColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) MsColors.Accent else Color.Transparent,
                            )
                            .clickable { look = option }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                }
            }
        }

        @Composable
        fun SplashLookPills() {
            // Six pills — scrolls sideways on a narrow window.
            Row(
                modifier = Modifier
                    .background(MsColors.SurfaceAlt, RoundedCornerShape(50))
                    .padding(4.dp)
                    .horizontalScroll(rememberScrollState()),
            ) {
                SplashLooks.all.forEach { option ->
                    val selected = splashLook.id == option.id
                    Text(
                        option.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MsColors.OnAccent else MsColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) MsColors.Accent else Color.Transparent,
                            )
                            .clickable { splashLook = option }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            // Merge the bars only when the screen is short AND wide
            // enough to hold one row (phone landscape); a narrow window
            // keeps the two rows so nothing overflows sideways.
            val compactBars = maxHeight < 480.dp && maxWidth > 700.dp
            Column(modifier = Modifier.fillMaxSize()) {
                if (compactBars) {
                    // One merged row: Mockups + screen pills + Look pills.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Mockups",
                            style = MaterialTheme.typography.titleMedium.doto(),
                            fontWeight = FontWeight.Bold,
                            color = MsColors.TextPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        ScreenPills()
                        if (screen == MockScreen.PLAYER) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "Look",
                                style = MaterialTheme.typography.bodyMedium.doto(),
                                fontWeight = FontWeight.SemiBold,
                                color = MsColors.TextSecondary,
                            )
                            Spacer(Modifier.width(8.dp))
                            LookPills()
                        }
                    }
                } else {
                    // Switcher bar.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Mockups",
                            style = MaterialTheme.typography.titleMedium.doto(),
                            fontWeight = FontWeight.Bold,
                            color = MsColors.TextPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        ScreenPills()
                    }
                    // Look picker (player only): three player designs.
                    if (screen == MockScreen.PLAYER) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Look",
                                style = MaterialTheme.typography.bodyMedium.doto(),
                                fontWeight = FontWeight.SemiBold,
                                color = MsColors.TextSecondary,
                            )
                            Spacer(Modifier.weight(1f))
                            LookPills()
                        }
                    }
                }
                // Splash picker: six designs + what the picked one is.
                // (Its own row in both bar layouts — six pills don't fit
                // in the merged compact row.)
                if (screen == MockScreen.SPLASH) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Look",
                            style = MaterialTheme.typography.bodyMedium.doto(),
                            fontWeight = FontWeight.SemiBold,
                            color = MsColors.TextSecondary,
                        )
                        Spacer(Modifier.width(8.dp))
                        SplashLookPills()
                    }
                    Text(
                        splashLook.blurb,
                        style = MaterialTheme.typography.bodySmall,
                        color = MsColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    when (screen) {
                        MockScreen.STATS -> Box(
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .background(MsColors.Bg),
                        ) {
                            StatsScreen(onBack = {})
                        }
                        MockScreen.PLAYER -> PlayerScreen(look)
                        MockScreen.SPLASH -> Box(
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .background(Color.Black),
                        ) {
                            SplashScreen(splashLook)
                        }
                    }
                }
            }
        }
    }
}
