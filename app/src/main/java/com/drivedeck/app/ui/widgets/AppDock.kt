package com.drivedeck.app.ui.widgets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.*

enum class DockTarget { HOME, APPS, STUDIO, SETTINGS }

/**
 * App dock: Home · Apps · Maps · Music · Phone · favourites · Settings, as labelled
 * tiles big enough to hit while driving. Long-press a favourite to remove it;
 * long-press Maps for Home/Work/Fuel shortcuts, Settings for Sulley Studio. Away from the dashboard a mini player joins.
 */
@Composable
fun AppDock(
    vertical: Boolean,
    current: DockTarget?,
    showMiniPlayer: Boolean,
    onNavigate: (DockTarget) -> Unit,
    onControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val apps by AppsRepo.apps.collectAsState()
    val np by MediaRepo.nowPlaying.collectAsState()
    val favs = remember(apps, AppSettings.dockApps) {
        AppSettings.dockApps.mapNotNull { key -> apps.firstOrNull { it.component.flattenToString() == key } }
    }
    val shape = RoundedCornerShape(30.dp)
    val base = modifier.clip(shape).background(c.glassBrush).border(1.dp, c.edgeBrush, shape)
    var navOpen by remember { mutableStateOf(false) }
    if (navOpen) Dialog(onDismissRequest = { navOpen = false }) {
        NavigationWidget(Modifier.width(600.dp).height(124.dp),
            onOpenSettings = { navOpen = false; onNavigate(DockTarget.SETTINGS) }, withSearch = false)
    }
    val openMusic = {
        val pkg = np?.packageName ?: AppSettings.btAppPackage
        if (pkg != null) Launchers.openPackage(ctx, pkg) else Launchers.openBluetooth(ctx)
    }

    val tiles: @Composable (Modifier) -> Unit = { m ->
        val small = vertical || isCompactHeight()
        DockTile(Icons.Filled.Home, stringResource(R.string.nav_home), current == DockTarget.HOME, m, small) { onNavigate(DockTarget.HOME) }
        DockTile(Icons.Filled.GridView, stringResource(R.string.nav_apps), current == DockTarget.APPS, m, small) { onNavigate(DockTarget.APPS) }
        DockTile(Icons.Filled.LocationOn, stringResource(R.string.nav_maps), false, m, small,
            onLongClick = { navOpen = true }) { Launchers.openMaps(ctx) }
        DockTile(Icons.Filled.MusicNote, stringResource(R.string.nav_music), false, m, small, onClick = openMusic)
        DockTile(Icons.Filled.Phone, stringResource(R.string.nav_phone), false, m, small) { Launchers.openDialer(ctx) }
        favs.forEach { app ->
            DockTile(null, app.label, false, m, small, image = app.icon,
                onLongClick = { AppSettings.toggleDock(app.component.flattenToString()); Launchers.toast(ctx, R.string.dock_removed) },
            ) { Launchers.openApp(ctx, app.component) }
        }
        DockTile(Icons.Filled.Settings, stringResource(R.string.nav_settings),
            current == DockTarget.SETTINGS || current == DockTarget.STUDIO, m, small,
            onLongClick = { onNavigate(DockTarget.STUDIO) }) { onNavigate(DockTarget.SETTINGS) }
    }

    if (vertical) {
        Column(
            base.width(104.dp).fillMaxHeight().padding(8.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { tiles(Modifier.fillMaxWidth().height(88.dp)) }
    } else {
        Row(
            base.fillMaxWidth().height(if (isCompactHeight()) 84.dp else 112.dp).padding(if (isCompactHeight()) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            tiles(Modifier.weight(1f).fillMaxHeight())
            AnimatedVisibility(showMiniPlayer, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                MiniPlayer()
            }
        }
    }
}

/** Icon over label. Selected: accent icon, glowing accent edge. */
@Composable
private fun DockTile(
    icon: ImageVector?,
    label: String,
    selected: Boolean,
    modifier: Modifier,
    compact: Boolean,
    image: androidx.compose.ui.graphics.ImageBitmap? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = Sulley.colors
    val shape = RoundedCornerShape(22.dp)
    var m = modifier.pressable(onLongClick = onLongClick, onClick = onClick)
    if (selected && c.gradients) m = m.shadow(14.dp, shape, clip = false, ambientColor = c.accent, spotColor = c.accent)
    m = m.clip(shape)
        .then(if (selected) Modifier.background(c.bg) else Modifier)
        .background(if (selected) c.accent.copy(alpha = 0.14f) else c.cardHi.copy(alpha = 0.55f))
        .border(if (selected) 2.dp else 1.dp, if (selected) SolidColor(c.accent) else c.edgeBrush, shape)
    Column(m.padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (image != null) Image(image, null, Modifier.size(if (compact) 34.dp else 40.dp))
        else if (icon != null) Icon(icon, null, tint = if (selected) c.accent else c.text, modifier = Modifier.size(if (compact) 32.dp else 38.dp))
        Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
        Text(label, color = c.text, fontSize = if (compact) 13.sp else 19.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Compact now-playing shown in the dock away from the dashboard. */
@Composable
private fun MiniPlayer() {
    val c = Sulley.colors
    val np by MediaRepo.nowPlaying.collectAsState()
    val art = np?.art
    val img = remember(art) { art?.asImageBitmap() }
    Row(
        Modifier.padding(horizontal = 6.dp).width(250.dp).height(60.dp).clip(RoundedCornerShape(18.dp)).background(c.cardHi)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(c.card), contentAlignment = Alignment.Center) {
            if (img != null) Image(img, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Filled.MusicNote, null, tint = c.textFaint)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(np?.title ?: stringResource(R.string.media_nothing), color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            np?.artist?.let { Text(it, color = c.textDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        RoundButton(if (np?.isPlaying == true) Icons.Filled.Pause else Icons.Filled.PlayArrow, 48.dp, MediaRepo::playPause,
            brush = c.accentBrush, tint = c.onAccent)
    }
}

