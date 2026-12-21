package com.drivedeck.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.ui.widgets.*
import java.time.LocalDateTime

private val Gap = 14.dp

/** Callbacks a dashboard needs from the activity. */
class DashboardActions(
    val openSettings: () -> Unit,
    val requestBluetooth: () -> Unit,
    val openControls: () -> Unit = {},
    val openStudio: () -> Unit = {},
)

/** Picks the layout for a theme. Every layout works LTR and RTL. */
@Composable
fun Dashboard(theme: ThemeId, now: LocalDateTime, actions: DashboardActions, modifier: Modifier = Modifier) {
    when (theme) {
        // Midnight is the dimmed night twin of Signature: same layout, low-brightness colours.
        ThemeId.SIGNATURE, ThemeId.MIDNIGHT, ThemeId.SUNLIGHT -> Box(modifier) { HomeDashboard(now) }
        ThemeId.MINIMAL -> MinimalDashboard(now, actions, modifier, hero = false)
        ThemeId.MUSIC -> MusicDashboard(now, actions, modifier)
        ThemeId.COCKPIT -> CockpitDashboard(now, actions, modifier)
    }
}

/** Two items in a row, honouring the "music first" position setting. */
@Composable
private fun Ordered(first: Boolean, a: @Composable RowScope.() -> Unit, b: @Composable RowScope.() -> Unit, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Gap)) {
        if (first) { a(); b() } else { b(); a() }
    }
}

// ------------------------------------------------------------ Minimal / Midnight: clock, music, Google

@Composable
private fun MinimalDashboard(now: LocalDateTime, actions: DashboardActions, modifier: Modifier, hero: Boolean) {
    Ordered(
        !AppSettings.musicFirst, // the clock leads by default
        {
            Column(Modifier.weight(1f).fillMaxHeight().padding(top = 8.dp)) {
                if (AppSettings.showClock) ClockWidget(now, if (hero) ClockSize.HERO else ClockSize.LARGE)
                Spacer(Modifier.height(18.dp))
                WeatherWidget()
            }
        },
        { MusicWidget(Modifier.weight(1.1f).fillMaxHeight(), MusicLayout.COMPACT) },
        modifier.fillMaxSize(),
    )
}

// ------------------------------------------------------------ Music: full-screen player

@Composable
private fun MusicDashboard(now: LocalDateTime, actions: DashboardActions, modifier: Modifier) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        MusicWidget(Modifier.fillMaxWidth().weight(1f), MusicLayout.HERO)
    }
}

// ------------------------------------------------------------ Cockpit: GPS speed and trip

@Composable
private fun CockpitDashboard(now: LocalDateTime, actions: DashboardActions, modifier: Modifier) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(Gap)) {
            val music: @Composable RowScope.() -> Unit = { MusicWidget(Modifier.weight(1f).fillMaxHeight(), MusicLayout.COMPACT) }
            val gauge: @Composable RowScope.() -> Unit = {
                if (AppSettings.showSpeed) SpeedWidget(Modifier.weight(1.05f).fillMaxHeight(), big = true)
            }
            if (AppSettings.musicFirst) { music(); gauge() } else { gauge(); music() }
            Column(Modifier.weight(0.75f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
                TripWidget(Modifier.fillMaxWidth().weight(1f))
                if (AppSettings.showPrayer) PrayerWidget(Modifier.fillMaxWidth().weight(1f), now)
                else if (AppSettings.showGoogle) GoogleWidget(Modifier.fillMaxWidth(), height = 60.dp, showMaps = false)
            }
        }
    }
}
