package com.drivedeck.app.ui

import androidx.compose.foundation.layout.*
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
        ThemeId.SIGNATURE, ThemeId.MIDNIGHT -> SignatureDashboard(now, actions, modifier)
        ThemeId.MINIMAL -> MinimalDashboard(now, actions, modifier, hero = false)
        ThemeId.MUSIC -> MusicDashboard(now, actions, modifier)
        ThemeId.COCKPIT -> CockpitDashboard(now, actions, modifier)
    }
}

/** Clock · (spacer) · Bluetooth · weather. */
@Composable
private fun StatusRow(now: LocalDateTime, actions: DashboardActions, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        if (AppSettings.showClock) ClockWidget(now, ClockSize.INLINE)
        Spacer(Modifier.weight(1f))
        ConnectionStatusWidget(actions.requestBluetooth)
        Spacer(Modifier.width(10.dp))
        WeatherWidget()
    }
}

/** Two items in a row, honouring the "music first" position setting. */
@Composable
private fun Ordered(first: Boolean, a: @Composable RowScope.() -> Unit, b: @Composable RowScope.() -> Unit, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Gap)) {
        if (first) { a(); b() } else { b(); a() }
    }
}

// ------------------------------------------------------------ Signature / Midnight: the main dashboard

/**
 * Top bar (wordmark, Google, status, time) over three columns:
 * clock + weather · the music card · next prayer + speed.
 */
@Composable
private fun SignatureDashboard(now: LocalDateTime, actions: DashboardActions, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        TopBar(now, actions)
        Spacer(Modifier.height(if (isCompactHeight()) 10.dp else 16.dp))
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(Gap)) {
            // A side dock takes width: give the edge cards a larger share so their text still fits.
            val side = AppSettings.showDock && AppSettings.dockPosition != DockPosition.BOTTOM
            if (AppSettings.showClock || AppSettings.showWeather) ClockWeatherCard(now, Modifier.weight(if (side) 1.05f else 0.9f).fillMaxHeight())
            MusicCard(Modifier.weight(if (side) 1.7f else 2f).fillMaxHeight())
            if (AppSettings.showPrayer || AppSettings.showSpeed) {
                Column(Modifier.weight(if (side) 1.1f else 0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
                    val prayer: @Composable () -> Unit = { if (AppSettings.showPrayer) PrayerTile(now, Modifier.fillMaxWidth().weight(1f)) }
                    val speed: @Composable () -> Unit = { if (AppSettings.showSpeed) SpeedTile(Modifier.fillMaxWidth().weight(1f)) }
                    if (AppSettings.speedFirst) { speed(); prayer() } else { prayer(); speed() }
                }
            }
        }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ConnectionStatusWidget(actions.requestBluetooth)
                    Spacer(Modifier.width(10.dp))
                    WeatherWidget()
                }
                Spacer(Modifier.weight(1f))
                if (AppSettings.showGoogle || AppSettings.showNavigation) GoogleWidget(Modifier.fillMaxWidth(), height = 68.dp)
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
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (AppSettings.showClock) ClockWidget(now, ClockSize.INLINE, showDate = false)
            Spacer(Modifier.width(16.dp))
            if (AppSettings.showGoogle) GoogleWidget(Modifier.weight(1f), height = 56.dp, showMaps = true)
            else Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            ConnectionStatusWidget(actions.requestBluetooth)
        }
        MusicWidget(Modifier.fillMaxWidth().weight(1f), MusicLayout.HERO)
    }
}

// ------------------------------------------------------------ Cockpit: GPS speed and trip

@Composable
private fun CockpitDashboard(now: LocalDateTime, actions: DashboardActions, modifier: Modifier) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        StatusRow(now, actions)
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
