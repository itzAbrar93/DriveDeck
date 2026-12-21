package com.drivedeck.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.AppsRepo
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.ui.widgets.AppDock
import java.time.LocalDateTime

/** Sulley Studio: look, widgets, layout and dock, with a live preview. */
@Composable
fun StudioScreen(now: LocalDateTime, onPickBackgroundImage: () -> Unit) {
    if (isMoving()) { ParkedOnlyNotice(); return }
    val c = Sulley.colors
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(0.9f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SulleyMark(28.dp)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.studio_title), color = c.text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            SectionLabel(stringResource(R.string.studio_preview))
            Spacer(Modifier.height(8.dp))
            LivePreview(now, AppSettings.theme, Modifier.fillMaxWidth())
        }
        LazyColumn(Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)) {
            item { ThemeSection() }
            item { AccentSection() }
            item { BackgroundSection(onPickBackgroundImage) }
            item { WidgetsSection() }
            item { LayoutSection() }
            item { FavoritesSection() }
            item { ResetSection() }
        }
    }
}

/** The real dashboard + dock, scaled down and non-interactive. */
@Composable
fun LivePreview(now: LocalDateTime, theme: ThemeId, modifier: Modifier) {
    val colors = remember(theme, AppSettings.accent) { SulleyPalettes.of(theme, AppSettings.accent) }
    val w = 1024.dp; val h = 600.dp
    BoxWithConstraints(modifier.aspectRatio(w / h)) {
        val scale = maxWidth / w
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).border(1.dp, Sulley.colors.stroke, RoundedCornerShape(18.dp))) {
            SulleyTheme(colors) {
                Box(Modifier.requiredSize(w, h).graphicsLayer { scaleX = scale; scaleY = scale }) {
                    LauncherFrame(
                        screen = Screen.HOME, now = now, theme = theme,
                        actions = DashboardActions({}, {}), onNavigate = {}, onControls = {},
                    ) {}
                }
            }
            // Swallow touches so the preview never launches anything.
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture { awaitFirstDown().consume(); do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed }) }
            })
        }
    }
}

@Composable
private fun ThemeSection() {
    val c = Sulley.colors
    Section(stringResource(R.string.set_theme)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemeId.entries.forEach { id -> ThemeCard(id, AppSettings.theme == id) { AppSettings.updateTheme(id) } }
        }
        Spacer(Modifier.height(10.dp))
        SwitchRow(stringResource(R.string.night_switch), AppSettings.autoNight, onChange = AppSettings::updateAutoNight)
        if (AppSettings.autoNight) {
            Text(stringResource(R.string.night_theme), color = c.textDim, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            FlowRowCompat(ThemeId.entries.filter { it != ThemeId.SUNLIGHT }) { id ->
                Segment(stringResource(themeName(id)), AppSettings.nightTheme == id) { AppSettings.updateNightTheme(id) }
            }
        }
    }
}

@Composable
private fun ThemeCard(id: ThemeId, selected: Boolean, onClick: () -> Unit) {
    val c = Sulley.colors
    val p = remember(id) { SulleyPalettes.of(id) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).pressable(onClick = onClick).clip(shape).background(c.cardHi)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.stroke, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.clip(RoundedCornerShape(10.dp))) {
            listOf(p.bg, p.card, p.accent, p.accent2).forEach { Box(Modifier.size(14.dp, 40.dp).background(it)) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(themeName(id)), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(themeDesc(id)), color = c.textDim, fontSize = 14.sp)
        }
        if (selected) Icon(Icons.Filled.CheckCircle, null, tint = c.accent)
    }
}

@Composable
private fun AccentSection() {
    val c = Sulley.colors
    Section(stringResource(R.string.set_accent)) {
        FlowRowCompat(SulleyPalettes.accentChoices) { col ->
            val selected = AppSettings.accent == col
            Box(
                Modifier.size(TouchTarget).pressable { AppSettings.updateAccent(col) }.clip(CircleShape)
                    .border(if (selected) 3.dp else 1.dp, if (selected) c.text else c.stroke, CircleShape).padding(6.dp)
                    .clip(CircleShape).background(col ?: SulleyPalettes.of(AppSettings.theme).accent),
                contentAlignment = Alignment.Center,
            ) {
                if (col == null) Text("A", color = Color.Black.copy(alpha = 0.7f), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BackgroundSection(onPickImage: () -> Unit) {
    Section(stringResource(R.string.set_background)) {
        val opts = listOf(
            // The design is flat: the theme's plain colour, or your own picture.
            BackgroundStyle.THEME to R.string.bg_theme,
            BackgroundStyle.IMAGE to R.string.bg_image,
        )
        FlowRowCompat(opts) { (style, label) ->
            Segment(stringResource(label), AppSettings.background == style || (style == BackgroundStyle.THEME && AppSettings.background != BackgroundStyle.IMAGE)) {
                if (style == BackgroundStyle.IMAGE) onPickImage() else AppSettings.updateBackground(style)
            }
        }
    }
}

@Composable
private fun WidgetsSection() {
    Section(stringResource(R.string.set_widgets)) {
        SwitchRow(stringResource(R.string.w_clock), AppSettings.showClock, onChange = AppSettings::updateShowClock)
        SwitchRow(stringResource(R.string.w_google), AppSettings.showGoogle, onChange = AppSettings::updateShowGoogle)
        SwitchRow(stringResource(R.string.w_visualizer), AppSettings.showVisualizer, onChange = AppSettings::updateShowVisualizer)
        SwitchRow(stringResource(R.string.w_navigation), AppSettings.showNavigation, onChange = AppSettings::updateShowNavigation)
        SwitchRow(stringResource(R.string.w_weather), AppSettings.showWeather, onChange = AppSettings::updateShowWeather)
        SwitchRow(stringResource(R.string.w_prayer), AppSettings.showPrayer, onChange = AppSettings::updateShowPrayer)
        SwitchRow(stringResource(R.string.w_speed), AppSettings.showSpeed, onChange = AppSettings::updateShowSpeed)
        SwitchRow(stringResource(R.string.w_dock), AppSettings.showDock, onChange = AppSettings::updateShowDock)
    }
}

@Composable
private fun LayoutSection() {
    val c = Sulley.colors
    Section(stringResource(R.string.set_layout)) {
        SwitchRow(stringResource(R.string.l_music_first), AppSettings.musicFirst, onChange = AppSettings::updateMusicFirst)
        SwitchRow(stringResource(R.string.l_speed_first), AppSettings.speedFirst, onChange = AppSettings::updateSpeedFirst)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.dock_position), color = c.textDim, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(DockPosition.BOTTOM to R.string.dock_bottom, DockPosition.LEFT to R.string.dock_left,
                DockPosition.RIGHT to R.string.dock_right).forEach { (pos, label) ->
                Segment(stringResource(label), AppSettings.dockPosition == pos, enabled = AppSettings.showDock) {
                    AppSettings.updateDockPosition(pos)
                }
            }
        }
    }
}

@Composable
private fun FavoritesSection() {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val apps by AppsRepo.apps.collectAsState()
    var picking by remember { mutableStateOf(false) }
    Section(stringResource(R.string.set_dock)) {
        val favs = AppSettings.dockApps.mapNotNull { k -> apps.firstOrNull { it.component.flattenToString() == k } }
        favs.forEachIndexed { i, app ->
            Row(Modifier.fillMaxWidth().heightIn(min = TouchTarget), verticalAlignment = Alignment.CenterVertically) {
                Image(app.icon, null, Modifier.size(36.dp))
                Spacer(Modifier.width(12.dp))
                Text(app.label, color = c.text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                val key = app.component.flattenToString()
                RoundButton(Icons.Filled.KeyboardArrowUp, 44.dp, { AppSettings.moveDockApp(key, -1) }, enabled = i > 0)
                Spacer(Modifier.width(6.dp))
                RoundButton(Icons.Filled.KeyboardArrowDown, 44.dp, { AppSettings.moveDockApp(key, 1) }, enabled = i < favs.lastIndex)
                Spacer(Modifier.width(6.dp))
                RoundButton(Icons.Filled.Close, 44.dp, { AppSettings.toggleDock(key) })
            }
        }
        Text(stringResource(R.string.dock_hint), color = c.textFaint, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
        Chip(Icons.Filled.Add, stringResource(R.string.choose_apps), { picking = true })
    }
    if (picking) AppPickerDialog(
        title = stringResource(R.string.set_dock), apps = apps,
        isSelected = { AppSettings.isDocked(it.component.flattenToString()) },
        onToggle = { if (!AppSettings.toggleDock(it.component.flattenToString())) Launchers.toast(ctx, R.string.dock_full) },
        onDismiss = { picking = false },
    )
}

@Composable
private fun ResetSection() {
    val c = Sulley.colors
    var confirm by remember { mutableStateOf(false) }
    Section(stringResource(R.string.reset_title)) {
        Chip(Icons.Filled.RestartAlt, stringResource(R.string.reset_title), { confirm = true }, tint = c.danger)
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = c.cardHi,
        title = { Text(stringResource(R.string.reset_title), color = c.text) },
        text = { Text(stringResource(R.string.reset_body), color = c.textDim) },
        confirmButton = { TextButton({ AppSettings.resetStudio(); confirm = false }) { Text(stringResource(R.string.reset_title)) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** Simple wrapping row (keeps us off experimental FlowRow APIs). */
@Composable
fun <T> FlowRowCompat(items: List<T>, item: @Composable (T) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { items.forEach { item(it) } }
}
