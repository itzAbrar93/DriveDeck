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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * App dock: Home · Maps · Phone · favourites · (mini player) · Controls · Apps · Studio · Settings.
 * Long-press a favourite to remove it.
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
    val favs = remember(apps, AppSettings.dockApps) {
        AppSettings.dockApps.mapNotNull { key -> apps.firstOrNull { it.component.flattenToString() == key } }
    }
    val shape = RoundedCornerShape(28.dp)
    val base = modifier.clip(shape).background(c.card).border(1.dp, c.stroke, shape)

    val leading: @Composable () -> Unit = {
        DockIcon(Icons.Filled.Home, stringResource(R.string.nav_home), current == DockTarget.HOME) { onNavigate(DockTarget.HOME) }
        DockIcon(Icons.Filled.Map, stringResource(R.string.nav_maps), false) { Launchers.openMaps(ctx) }
        DockIcon(Icons.Filled.Phone, stringResource(R.string.nav_phone), false) { Launchers.openDialer(ctx) }
    }
    val favorites: @Composable () -> Unit = {
        favs.forEach { app ->
            Box(
                Modifier.size(TouchTarget + 8.dp).pressable(onLongClick = {
                    AppSettings.toggleDock(app.component.flattenToString()); Launchers.toast(ctx, R.string.dock_removed)
                }) { Launchers.openApp(ctx, app.component) },
                contentAlignment = Alignment.Center,
            ) { Image(app.icon, app.label, Modifier.size(44.dp)) }
        }
    }
    val trailing: @Composable () -> Unit = {
        DockIcon(Icons.Filled.Tune, stringResource(R.string.nav_controls), false, onControls)
        DockIcon(Icons.Filled.Apps, stringResource(R.string.nav_apps), current == DockTarget.APPS) { onNavigate(DockTarget.APPS) }
        DockIcon(Icons.Filled.Palette, stringResource(R.string.nav_studio), current == DockTarget.STUDIO) { onNavigate(DockTarget.STUDIO) }
        DockIcon(Icons.Filled.Settings, stringResource(R.string.nav_settings), current == DockTarget.SETTINGS) { onNavigate(DockTarget.SETTINGS) }
    }

    if (vertical) {
        Column(base.width(88.dp).fillMaxHeight().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            leading()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                if (favs.isNotEmpty()) DockDivider(true)
                favorites()
            }
            trailing()
        }
    } else {
        Row(base.fillMaxWidth().height(80.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                if (favs.isNotEmpty()) DockDivider(false)
                favorites()
            }
            AnimatedVisibility(showMiniPlayer, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                MiniPlayer()
            }
            trailing()
        }
    }
}

@Composable
private fun DockDivider(vertical: Boolean) {
    val c = Sulley.colors
    Box(if (vertical) Modifier.padding(vertical = 6.dp).size(40.dp, 1.dp).background(c.stroke)
        else Modifier.padding(horizontal = 6.dp).size(1.dp, 40.dp).background(c.stroke))
}

@Composable
private fun DockIcon(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Sulley.colors
    Box(Modifier.size(TouchTarget + 8.dp).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(if (selected) c.accent.copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, tint = if (selected) c.accent else c.textDim, modifier = Modifier.size(28.dp)) }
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

