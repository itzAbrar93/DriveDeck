package com.drivedeck.app.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.data.SystemControls
import kotlin.math.roundToInt

/** Volume and brightness sheet with large targets. */
@Composable
fun QuickControls(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val c = Sulley.colors
    var vol by remember { mutableStateOf(SystemControls.volume(ctx)) }
    var bright by remember { mutableFloatStateOf(activity?.let { SystemControls.brightness(it) } ?: 0.5f) }
    val canWrite = remember { SystemControls.canWriteSystem(ctx) }
    fun setVol(v: Int) { SystemControls.setVolume(ctx, v.coerceIn(0, vol.second)); vol = SystemControls.volume(ctx) }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 640.dp).fillMaxWidth().clip(CardShape).background(c.cardHi)
                .border(1.dp, c.stroke, CardShape)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ControlRow(Icons.AutoMirroredVolume, stringResource(R.string.volume), "${vol.first}/${vol.second}",
                vol.first.toFloat() / vol.second.coerceAtLeast(1), onMinus = { setVol(vol.first - 1) }, onPlus = { setVol(vol.first + 1) },
                onSlide = { setVol((it * vol.second).roundToInt()) })
            ControlRow(Icons.Filled.LightMode, stringResource(R.string.brightness), "${(bright * 100).roundToInt()}%", bright,
                onMinus = { bright = (bright - 0.1f).coerceIn(0.02f, 1f); activity?.let { SystemControls.setBrightness(it, bright) } },
                onPlus = { bright = (bright + 0.1f).coerceIn(0.02f, 1f); activity?.let { SystemControls.setBrightness(it, bright) } },
                onSlide = { bright = it.coerceIn(0.02f, 1f); activity?.let { a -> SystemControls.setBrightness(a, bright) } })
            if (!canWrite) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.brightness_window), color = c.textFaint, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Chip(Icons.Filled.Settings, stringResource(R.string.brightness_allow), { Launchers.openWriteSettings(ctx) })
            }
        }
    }
}

private val Icons.AutoMirroredVolume: ImageVector get() = Icons.Filled.VolumeUp

@Composable
private fun ControlRow(
    icon: ImageVector, label: String, value: String, fraction: Float,
    onMinus: () -> Unit, onPlus: () -> Unit, onSlide: (Float) -> Unit,
) {
    val c = Sulley.colors
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(value, color = c.textDim, fontSize = 16.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Filled.Remove, TouchTarget, onMinus)
            Slider(fraction.coerceIn(0f, 1f), onSlide, Modifier.weight(1f).padding(horizontal = 12.dp),
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.stroke))
            RoundButton(Icons.Filled.Add, TouchTarget, onPlus)
        }
    }
}
