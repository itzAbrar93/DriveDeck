package com.drivedeck.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import com.drivedeck.app.R
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.widgets.DockTarget
import com.drivedeck.app.ui.widgets.NavigationWidget
import com.drivedeck.app.ui.widgets.currentLocale
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Text typed in the Apps page search (the top bar's field on that page). */
object AppsQuery { var text by mutableStateOf("") }

/** A flat card: fill, 1px edge, 22px corners. */
@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    fill: Color = Sulley.colors.card,
    edge: Color = Sulley.colors.stroke,
    radius: Int = 22,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius.u)
    Box(modifier.clip(shape).background(fill).border(1.u, edge, shape), content = content)
}

/** Time for the top bar: "1:44" + "AM", or "13:44" in 24-hour mode. Western digits. */
fun shortTime(t: LocalDateTime, use24h: Boolean, loc: Locale): Pair<String, String?> =
    if (use24h) t.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US)) to null
    else t.format(DateTimeFormatter.ofPattern("h:mm", Locale.US)) to t.format(DateTimeFormatter.ofPattern("a", loc))

// ------------------------------------------------------------------ top bar

/** Wordmark · search · Bluetooth, network and time. On the Apps page the search filters apps. */
@Composable
fun TopBar(now: LocalDateTime, actions: DashboardActions, appsSearch: Boolean) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    Row(Modifier.fillMaxWidth().height(56.u), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.u)) {
        Row(Modifier.width(300.u), verticalAlignment = Alignment.Bottom) {
            Text(stringResource(R.string.wordmark), color = c.text, fontSize = 32.us, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.64f).us, maxLines = 1)
            Spacer(Modifier.width(2.u))
            Box(Modifier.padding(bottom = 9.u).size(10.u).clip(RoundedCornerShape(2.u)).background(c.accent))
        }
        SearchField(Modifier.weight(1f), appsSearch)
        Row(Modifier.width(300.u), horizontalArrangement = Arrangement.spacedBy(22.u, Alignment.End),
            verticalAlignment = Alignment.CenterVertically) {
            val bt by BluetoothRepo.status.collectAsState()
            val net by NetworkRepo.kind.collectAsState()
            val btTint = when {
                bt.device != null -> c.olive
                bt.supported && bt.enabled -> c.text
                else -> c.textFaint
            }
            TapIcon(SulleyIcons.Bluetooth, btTint, bt.device ?: stringResource(R.string.nav_bluetooth), 20, 22) {
                if (!bt.permission) actions.requestBluetooth() else Launchers.openBluetooth(ctx)
            }
            val (netIcon, netTint, netLabel) = when (net) {
                NetKind.WIFI -> Triple(SulleyIcons.Wifi, c.text, R.string.net_wifi)
                NetKind.CELLULAR, NetKind.OTHER -> Triple(SulleyIcons.Cellular, c.text, R.string.net_cell)
                NetKind.NONE -> Triple(SulleyIcons.WifiOff, c.textFaint, R.string.net_none)
            }
            TapIcon(netIcon, netTint, stringResource(netLabel), 24, 22) { Launchers.openWifi(ctx) }
            // Tap the time for volume and brightness.
            val (time, ampm) = shortTime(now, AppSettings.use24h, currentLocale())
            Row(Modifier.pressable(onClick = actions.openControls), verticalAlignment = Alignment.Bottom) {
                Text(time, color = c.text, fontFamily = Fonts.Num, fontWeight = FontWeight.SemiBold, fontSize = 30.us, maxLines = 1)
                if (ampm != null) Text(" $ampm", color = c.textDim, fontFamily = Fonts.Num, fontWeight = FontWeight.SemiBold,
                    fontSize = 18.us, maxLines = 1, modifier = Modifier.padding(bottom = 4.u))
            }
        }
    }
}

@Composable
private fun TapIcon(icon: ImageVector, tint: Color, label: String, w: Int, h: Int, onClick: () -> Unit) {
    Box(Modifier.size(44.u).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(w.u, h.u))
    }
}

@Composable
private fun SearchField(modifier: Modifier, appsSearch: Boolean) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val shape = RoundedCornerShape(14.u)
    val moving = isMoving()
    Row(
        modifier.height(52.u).clip(shape).background(c.card).border(1.u, c.stroke, shape)
            .then(if (appsSearch) Modifier else Modifier.pressable { Launchers.googleSearch(ctx) })
            .padding(horizontal = 20.u),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.u),
    ) {
        Icon(SulleyIcons.Search, null, tint = c.textDim, modifier = Modifier.size(22.u))
        val style = TextStyle(color = c.text, fontFamily = Fonts.Ui, fontWeight = FontWeight.Medium, fontSize = 17.us)
        if (appsSearch) {
            BasicTextField(
                AppsQuery.text, { AppsQuery.text = it }, singleLine = true, enabled = !moving, textStyle = style,
                cursorBrush = SolidColor(c.accent), modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (AppsQuery.text.isEmpty()) Text(stringResource(R.string.search_apps), style = style.copy(color = c.textDim))
                    inner()
                },
            )
        } else {
            Text(stringResource(R.string.search_destination), style = style.copy(color = c.textDim), maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Box(Modifier.size(44.u).pressable { Launchers.voiceSearch(ctx) }, contentAlignment = Alignment.Center) {
            Icon(SulleyIcons.Mic, stringResource(R.string.voice_search), tint = c.text, modifier = Modifier.size(20.u, 22.u))
        }
    }
}

// ------------------------------------------------------------------ dock

/**
 * Home · Apps · Maps · Music · Phone · Settings (favourites join before Settings).
 * Home, Apps and Settings switch pages; Maps opens Google Maps, Music the player, Phone the dialer.
 * Long-press Maps for Home/Work/Fuel shortcuts and Settings for Sulley Studio.
 */
@Composable
fun Dock(current: DockTarget?, vertical: Boolean, onNavigate: (DockTarget) -> Unit) {
    val ctx = LocalContext.current
    val apps by AppsRepo.apps.collectAsState()
    val np by MediaRepo.nowPlaying.collectAsState()
    val favs = remember(apps, AppSettings.dockApps) {
        AppSettings.dockApps.mapNotNull { key -> apps.firstOrNull { it.component.flattenToString() == key } }
    }
    var navOpen by remember { mutableStateOf(false) }
    if (navOpen) Dialog(onDismissRequest = { navOpen = false }) {
        NavigationWidget(Modifier.width(600.u).height(124.u),
            onOpenSettings = { navOpen = false; onNavigate(DockTarget.SETTINGS) }, withSearch = false)
    }
    val openMusic = {
        val pkg = np?.packageName ?: AppSettings.btAppPackage
        if (pkg != null) Launchers.openPackage(ctx, pkg) else Launchers.openBluetooth(ctx)
    }
    val tiles: @Composable (Modifier) -> Unit = { m ->
        DockTile(SulleyIcons.Home, stringResource(R.string.nav_home), current == DockTarget.HOME, m) { onNavigate(DockTarget.HOME) }
        DockTile(SulleyIcons.Apps, stringResource(R.string.nav_apps), current == DockTarget.APPS, m) { onNavigate(DockTarget.APPS) }
        DockTile(SulleyIcons.Maps, stringResource(R.string.nav_maps), false, m, onLongClick = { navOpen = true }) { Launchers.openMaps(ctx) }
        DockTile(SulleyIcons.Music, stringResource(R.string.nav_music), false, m, onClick = openMusic)
        DockTile(SulleyIcons.Phone, stringResource(R.string.nav_phone), false, m) { Launchers.openDialer(ctx) }
        favs.forEach { app ->
            DockTile(null, app.label, false, m, image = app.icon,
                onLongClick = { AppSettings.toggleDock(app.component.flattenToString()); Launchers.toast(ctx, R.string.dock_removed) },
            ) { Launchers.openApp(ctx, app.component) }
        }
        DockTile(SulleyIcons.Settings, stringResource(R.string.nav_settings),
            current == DockTarget.SETTINGS || current == DockTarget.STUDIO, m,
            onLongClick = { onNavigate(DockTarget.STUDIO) }) { onNavigate(DockTarget.SETTINGS) }
    }
    if (vertical) {
        Column(Modifier.width(110.u).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.u)) { tiles(Modifier.fillMaxWidth().height(88.u)) }
    } else {
        Row(Modifier.fillMaxWidth().height(100.u), horizontalArrangement = Arrangement.spacedBy(12.u)) {
            tiles(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun DockTile(
    icon: ImageVector?,
    label: String,
    selected: Boolean,
    modifier: Modifier,
    image: ImageBitmap? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = Sulley.colors
    val shape = RoundedCornerShape(20.u)
    val fg = if (selected) c.onAccent else c.text
    Column(
        modifier.pressable(onLongClick = onLongClick, onClick = onClick).clip(shape)
            .background(if (selected) c.accent else c.card).border(1.u, if (selected) c.accent else c.stroke, shape)
            .padding(horizontal = 6.u),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.u, Alignment.CenterVertically),
    ) {
        if (image != null) Image(image, null, Modifier.size(28.u).clip(RoundedCornerShape(7.u)))
        else if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(28.u))
        Text(label, color = fg, fontSize = 16.us, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center)
    }
}

/** "MADE FOR THE DRIVE", spaced capitals. */
@Composable
fun Footer() {
    val c = Sulley.colors
    val text = stringResource(R.string.tagline).trimEnd('.').uppercase(currentLocale())
    Box(Modifier.fillMaxWidth().height(20.u), contentAlignment = Alignment.Center) {
        Text(text, color = c.textFaint, fontSize = 13.us, fontWeight = FontWeight.SemiBold, letterSpacing = 3.9f.us, maxLines = 1)
    }
}
