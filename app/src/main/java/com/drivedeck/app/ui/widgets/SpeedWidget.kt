package com.drivedeck.app.ui.widgets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.ui.DeckCard
import com.drivedeck.app.ui.Fonts
import com.drivedeck.app.ui.Sulley

/** GPS speed gauge. "--" when there is no fresh fix: no estimated speed is shown. */
@Composable
fun SpeedWidget(modifier: Modifier, big: Boolean = false) {
    val c = Sulley.colors
    val speed by LocationRepo.speedKmh.collectAsState()
    val limit = AppSettings.speedLimit
    val v = speed ?: 0f
    val anim by animateFloatAsState(v, tween(800), label = "speed")
    val over = speed != null && v > limit
    val color by animateColorAsState(if (over) c.danger else c.accent, tween(400), label = "speedColor")
    val track = c.stroke
    val warnZone = c.accent2

    DeckCard(modifier, padding = 14.dp) {
        Canvas(Modifier.fillMaxSize().padding(if (big) 10.dp else 4.dp)) {
            val stroke = (if (big) 14.dp else 10.dp).toPx()
            val d = minOf(size.width, size.height * 1.15f) - stroke
            val tl = Offset((size.width - d) / 2, (size.height - d * 0.87f) / 2 + stroke / 2)
            val arc = Size(d, d)
            drawArc(track, 150f, 240f, false, tl, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            if (big) { // limit marker
                val at = 150f + 240f * (limit / 200f).coerceIn(0f, 1f)
                drawArc(warnZone, at, 2.5f, false, tl, arc, style = Stroke(stroke * 1.6f))
            }
            val sweep = 240f * (anim / 200f).coerceIn(0f, 1f)
            if (sweep > 0.5f) drawArc(color, 150f, sweep, false, tl, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            val size = if (big) 104.sp else 46.sp
            Text(if (speed == null) "--" else Math.round(anim).toString(), color = if (over) c.danger else c.text,
                fontFamily = if (big) Fonts.Dot else Fonts.Ui, fontWeight = if (big) FontWeight.Bold else FontWeight.Medium,
                fontSize = size, lineHeight = size)
            Text(stringResource(R.string.speed_unit), color = c.textDim, fontSize = if (big) 18.sp else 13.sp)
        }
        Text(
            if (speed == null) stringResource(R.string.speed_no_gps) else stringResource(R.string.speed_limit_fmt, limit.toString()),
            color = c.textFaint, fontSize = if (big) 14.sp else 11.sp, modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
