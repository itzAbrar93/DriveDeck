package com.drivedeck.app.ui.widgets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.data.PrayerTimes
import com.drivedeck.app.data.WeatherRepo
import com.drivedeck.app.ui.GlassCard
import com.drivedeck.app.ui.Sulley
import com.drivedeck.app.ui.isCompactHeight
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Large clock, short date and Hijri date, then the current weather (only once it has really been fetched). */
@Composable
fun ClockWeatherCard(now: LocalDateTime, modifier: Modifier) {
    val c = Sulley.colors
    val loc = currentLocale()
    val (time, ampm) = formatTime(now, AppSettings.use24h, loc)
    val day = now.toLocalDate()
    val date = remember(day, loc) { day.format(DateTimeFormatter.ofPattern("EEE, MMM d", loc)) }
    val hijri = remember(day, loc) { hijriDate(day, loc) }
    val w by WeatherRepo.weather.collectAsState()
    val weather = w.takeIf { AppSettings.showWeather }

    val k = if (isCompactHeight()) 0.74f else 1f
    GlassCard(modifier, padding = (22 * k).dp) {
        Column(Modifier.fillMaxSize()) {
            if (AppSettings.showClock) {
                Row {
                    Text(time, color = c.text, fontSize = (64 * k).sp, lineHeight = (64 * k).sp, fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1.5).sp, maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline())
                    if (ampm != null) Text(" $ampm", color = c.text, fontSize = (20 * k).sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline())
                }
                Spacer(Modifier.height(6.dp))
            }
            Text(date, color = c.text.copy(alpha = 0.86f), fontSize = (22 * k).sp, maxLines = 1)
            if (hijri.isNotEmpty() && k == 1f) Text(hijri, color = c.textFaint, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            if (weather != null) {
                val (icon, label) = weatherInfo(weather)
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.stroke))
                Spacer(Modifier.height((14 * k).dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = if (icon == Icons.Filled.WbSunny) c.warn else Color(0xFFC3CEE3),
                        modifier = Modifier.size((56 * k).dp))
                    Spacer(Modifier.width((18 * k).dp))
                    Column {
                        Text("${Math.round(weather.tempC)}°", color = c.text, fontSize = (44 * k).sp, lineHeight = (44 * k).sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(stringResource(label), color = c.textDim, fontSize = (17 * k).sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Next prayer and its time; tap for the whole day. */
@Composable
fun PrayerTile(now: LocalDateTime, modifier: Modifier) {
    val c = Sulley.colors
    val lat = AppSettings.lastLat
    val lng = AppSettings.lastLng
    val (prayer, at) = remember(now, lat, lng) { PrayerTimes.next(now, lat, lng) }
    val loc = currentLocale()
    var showAll by remember { mutableStateOf(false) }
    val (time, ampm) = formatTime(at, AppSettings.use24h, loc)
    val left = Duration.between(now, at)
    val h = left.toHours()
    val m = left.toMinutes() % 60 + if (left.seconds % 60 > 0) 1 else 0
    val countdown = if (h > 0) "$h${stringResource(R.string.hours_short)} $m${stringResource(R.string.minutes_short)}"
        else "$m${stringResource(R.string.minutes_short)}"

    val k = if (isCompactHeight()) 0.78f else 1f
    GlassCard(modifier, onClick = { showAll = true }, padding = (20 * k).dp) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Mosque, null, tint = c.accent2, modifier = Modifier.size((50 * k).dp))
            Spacer(Modifier.width((14 * k).dp))
            Column(Modifier.weight(1f)) {
                Text(prayerName(prayer), color = c.textDim, fontSize = (19 * k).sp, maxLines = 1)
                Row {
                    Text(time, color = c.text, fontSize = (36 * k).sp, lineHeight = (40 * k).sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        softWrap = false, modifier = Modifier.alignByBaseline())
                    if (ampm != null) Text(" $ampm", color = c.textDim, fontSize = 14.sp, maxLines = 1, softWrap = false,
                        modifier = Modifier.alignByBaseline())
                }
                if (k == 1f) Text(stringResource(R.string.prayer_in_fmt, countdown), color = c.textFaint, fontSize = 14.sp, maxLines = 1)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.text, modifier = Modifier.size(26.dp))
        }
    }
    if (showAll) PrayerDayDialog(now, prayer, onDismiss = { showAll = false })
}

/** GPS speed. "--" without a fresh fix: never an estimate. Turns red above the alert limit. */
@Composable
fun SpeedTile(modifier: Modifier) {
    val c = Sulley.colors
    val speed by LocationRepo.speedKmh.collectAsState()
    val v = speed ?: 0f
    val anim by animateFloatAsState(v, tween(800), label = "speed")
    val over = speed != null && AppSettings.speedAlertOn && v > AppSettings.speedLimit
    val color by animateColorAsState(if (over) c.danger else c.accent, tween(400), label = "speedTint")
    val k = if (isCompactHeight()) 0.78f else 1f
    GlassCard(modifier, padding = (20 * k).dp) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Filled.Speed, null, tint = color, modifier = Modifier.size((50 * k).dp))
            Spacer(Modifier.width((16 * k).dp))
            Row {
                Text(if (speed == null) "--" else Math.round(anim).toString(), color = if (over) c.danger else c.text,
                    fontSize = (50 * k).sp, lineHeight = (52 * k).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                    modifier = Modifier.alignByBaseline())
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.speed_unit), color = c.text, fontSize = (18 * k).sp, maxLines = 1, softWrap = false,
                    modifier = Modifier.alignByBaseline())
            }
        }
    }
}
