package com.drivedeck.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.drivedeck.app.R
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.widgets.PrayerDayDialog
import com.drivedeck.app.ui.widgets.currentLocale
import com.drivedeck.app.ui.widgets.prayerName
import com.drivedeck.app.ui.widgets.weatherInfo
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Category filter: null = All. */
private val filters: List<Pair<AppCategory?, Int>> = listOf(
    null to R.string.cat_all, AppCategory.DRIVING to R.string.cat_driving, AppCategory.MEDIA to R.string.cat_media,
    AppCategory.CALLS to R.string.cat_calls, AppCategory.DAILY to R.string.cat_daily,
)

private fun AppCategory.label() = when (this) {
    AppCategory.DRIVING -> R.string.cat_driving
    AppCategory.MEDIA -> R.string.cat_media
    AppCategory.CALLS -> R.string.cat_calls
    AppCategory.DAILY -> R.string.cat_daily
}

/** One tile: a Sulley shortcut (prayer, weather, fuel) or an installed app. */
private class Tile(
    val key: String,
    val name: String,
    val category: AppCategory,
    val app: AppEntry? = null,
    val glyph: ImageVector? = null,
    val glyphBg: Color = Color.Unspecified,
    val glyphTint: Color = Color.Unspecified,
    val subtitle: String? = null,
    val onClick: () -> Unit = {},
)

/**
 * Apps: Sulley's own shortcuts plus every installed app, filtered by category and by
 * the search field in the top bar. Long-press an app to pin it to the dock.
 */
@Composable
fun AppsScreen(now: LocalDateTime = LocalDateTime.now()) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val loc = currentLocale()
    val apps by AppsRepo.apps.collectAsState()
    val np by MediaRepo.nowPlaying.collectAsState()
    val weather by WeatherRepo.weather.collectAsState()
    var cat by rememberSaveable { mutableStateOf<AppCategory?>(null) }
    var prayerDialog by remember { mutableStateOf(false) }

    val (prayer, prayerAt) = remember(now, AppSettings.lastLat, AppSettings.lastLng) {
        PrayerTimes.next(now, AppSettings.lastLat, AppSettings.lastLng)
    }
    val prayerSub = "${prayerName(prayer)} ${prayerAt.format(DateTimeFormatter.ofPattern(if (AppSettings.use24h) "HH:mm" else "hh:mm", Locale.US))}"
    val weatherSub = weather?.let { "${Math.round(it.tempC)}° ${stringResource(weatherInfo(it).second)}" }
    val fuelQ = stringResource(R.string.q_fuel)
    val labels = AppCategory.entries.associateWith { stringResource(it.label()) }
    val playingNow = stringResource(R.string.playing_now)

    val builtIns = listOf(
        Tile("sulley:prayer", stringResource(R.string.tile_prayer), AppCategory.DAILY, glyph = SulleyIcons.Mosque,
            glyphBg = c.olive, glyphTint = c.bg, subtitle = prayerSub) { prayerDialog = true },
        Tile("sulley:weather", stringResource(R.string.tile_weather), AppCategory.DAILY,
            glyph = SulleyIcons.Sun.takeIf { weather?.isDay != false } ?: SulleyIcons.Moon,
            glyphBg = c.text, glyphTint = c.bg, subtitle = weatherSub),
        Tile("sulley:fuel", stringResource(R.string.tile_fuel), AppCategory.DRIVING, glyph = SulleyIcons.Fuel,
            glyphBg = c.stroke, glyphTint = c.accent, subtitle = stringResource(R.string.tile_fuel_sub)) {
            Launchers.searchNearby(ctx, fuelQ)
        },
    )
    val installed = apps.map { a ->
        Tile(a.component.flattenToString(), a.label, a.category, app = a,
            subtitle = if (np?.packageName == a.component.packageName && np?.isPlaying == true) playingNow else labels[a.category]) {
            Launchers.openApp(ctx, a.component)
        }
    }
    val query = AppsQuery.text.trim()
    val shown = (builtIns + installed).filter { t ->
        (cat == null || t.category == cat) && (query.isEmpty() || t.name.contains(query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.u)) {
        Row(Modifier.fillMaxWidth().height(52.u), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.u)) {
            Row(Modifier.width(300.u), verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.nav_apps), color = c.text, fontSize = 34.us, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.68f).us, maxLines = 1)
                Text(" ${shown.size}", color = c.textDim, fontSize = 18.us, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 6.u))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.u)) {
                filters.forEach { (id, label) ->
                    val on = cat == id
                    Box(
                        Modifier.height(48.u).pressable { cat = id }.clip(RoundedCornerShape(24.u))
                            .background(if (on) c.text else Color.Transparent).border(1.u, if (on) c.text else c.stroke, RoundedCornerShape(24.u))
                            .padding(horizontal = 22.u),
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(label), color = if (on) c.bg else c.text, fontSize = 16.us, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.apps_none), color = c.textDim, fontSize = 18.us)
            }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(6), Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.u), verticalArrangement = Arrangement.spacedBy(18.u),
            ) {
                items(shown, key = { it.key }) { t -> AppTile(t) }
            }
        }
    }
    if (prayerDialog) PrayerDayDialog(now, prayer, onDismiss = { prayerDialog = false })
}

@Composable
private fun AppTile(t: Tile) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val key = t.app?.component?.flattenToString()
    val docked = key != null && AppSettings.isDocked(key)
    val longPress: (() -> Unit)? = key?.let {
        {
            when {
                docked -> { AppSettings.toggleDock(it); Launchers.toast(ctx, R.string.dock_removed) }
                AppSettings.toggleDock(it) -> Launchers.toast(ctx, R.string.dock_added)
                else -> Launchers.toast(ctx, R.string.dock_full)
            }
        }
    }
    FlatCard(Modifier.fillMaxWidth().height(178.u).pressable(onLongClick = longPress, onClick = t.onClick)) {
        Column(Modifier.fillMaxSize().padding(20.u), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(64.u).clip(RoundedCornerShape(18.u)).then(if (t.app == null) Modifier.background(t.glyphBg) else Modifier),
                contentAlignment = Alignment.Center) {
                when {
                    t.app != null -> AppIcon(t.app.icon)
                    t.glyph != null -> Icon(t.glyph, null, tint = t.glyphTint, modifier = Modifier.size(32.u))
                }
            }
            Column {
                Text(t.name, color = c.text, fontSize = 19.us, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                t.subtitle?.let {
                    Text(it, color = c.textDim, fontSize = 14.us, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.u))
                }
            }
        }
        if (docked) Box(Modifier.align(Alignment.TopEnd).padding(16.u).size(10.u).clip(CircleShape).background(c.accent))
    }
}

@Composable
private fun AppIcon(icon: ImageBitmap) = Image(icon, null, Modifier.fillMaxSize())
