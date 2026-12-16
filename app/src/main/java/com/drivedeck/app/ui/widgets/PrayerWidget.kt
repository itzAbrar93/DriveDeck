package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.Prayer
import com.drivedeck.app.data.PrayerTimes
import com.drivedeck.app.ui.DeckCard
import com.drivedeck.app.ui.Sulley
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun prayerName(p: Prayer) = stringResource(
    when (p) {
        Prayer.FAJR -> R.string.fajr; Prayer.SUNRISE -> R.string.sunrise; Prayer.DHUHR -> R.string.dhuhr
        Prayer.ASR -> R.string.asr; Prayer.MAGHRIB -> R.string.maghrib; Prayer.ISHA -> R.string.isha
    }
)

/** Next prayer with countdown; tap for the full day. Computed offline. */
@Composable
fun PrayerWidget(modifier: Modifier, now: LocalDateTime) {
    val c = Sulley.colors
    val lat = AppSettings.lastLat
    val lng = AppSettings.lastLng
    val (prayer, at) = remember(now, lat, lng) { PrayerTimes.next(now, lat, lng) }
    val loc = currentLocale()
    var showAll by remember { mutableStateOf(false) }

    val left = Duration.between(now, at)
    val h = left.toHours()
    val m = left.toMinutes() % 60 + if (left.seconds % 60 > 0) 1 else 0
    val hs = stringResource(R.string.hours_short)
    val ms = stringResource(R.string.minutes_short)
    val countdown = if (h > 0) "$h$hs $m$ms" else "$m$ms"

    DeckCard(modifier, onClick = { showAll = true }, padding = 16.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Mosque, null, tint = c.good, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.prayer_title), color = c.textDim, fontSize = 13.sp, maxLines = 1)
            }
            Column {
                Text(prayerName(prayer), color = c.text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Text(formatTimeOneLine(at, AppSettings.use24h, loc), color = c.textDim, fontSize = 18.sp)
            }
            Text(stringResource(R.string.prayer_in_fmt, countdown), color = c.good, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }

    if (showAll) PrayerDayDialog(now, prayer, onDismiss = { showAll = false })
}

/** All of today's prayer times, the next one highlighted. */
@Composable
fun PrayerDayDialog(now: LocalDateTime, next: Prayer, onDismiss: () -> Unit) {
    val c = Sulley.colors
    val loc = currentLocale()
    val lat = AppSettings.lastLat
    val lng = AppSettings.lastLng
    val all = remember(now.toLocalDate(), lat, lng) { PrayerTimes.forDate(now.toLocalDate(), lat, lng) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.ok)) } },
        containerColor = c.cardHi,
        title = { Text(now.toLocalDate().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", loc)), color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                all.forEach { (p, t) ->
                    Row(Modifier.width(260.dp)) {
                        Text(prayerName(p), color = if (p == next) c.good else c.text, fontSize = 20.sp,
                            fontWeight = if (p == next) FontWeight.Bold else FontWeight.Normal)
                        Spacer(Modifier.weight(1f))
                        Text(formatTimeOneLine(t, AppSettings.use24h, loc), color = c.textDim, fontSize = 20.sp)
                    }
                }
            }
        },
    )
}
