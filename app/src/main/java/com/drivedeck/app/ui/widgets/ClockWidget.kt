package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.ui.Fonts
import com.drivedeck.app.ui.Sulley
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ClockSize { INLINE, LARGE, HERO }

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

/** Western digits everywhere for legibility at a glance; AM/PM localised. */
fun formatTime(t: LocalDateTime, use24h: Boolean, loc: Locale): Pair<String, String?> =
    if (use24h) t.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US)) to null
    else t.format(DateTimeFormatter.ofPattern("h:mm", Locale.US)) to t.format(DateTimeFormatter.ofPattern("a", loc))

fun formatTimeOneLine(t: LocalDateTime, use24h: Boolean, loc: Locale) =
    formatTime(t, use24h, loc).let { (a, b) -> if (b != null) "$a $b" else a }

fun gregorianDate(d: LocalDate, loc: Locale): String = d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", loc))

fun hijriDate(d: LocalDate, loc: Locale): String = try {
    DateTimeFormatter.ofPattern("d MMMM y", loc).withChronology(HijrahChronology.INSTANCE).format(HijrahDate.from(d))
} catch (_: Exception) { "" }

@Composable
fun ClockWidget(now: LocalDateTime, size: ClockSize, modifier: Modifier = Modifier, showDate: Boolean = true) {
    val c = Sulley.colors
    val loc = currentLocale()
    val (time, ampm) = formatTime(now, AppSettings.use24h, loc)
    val day = now.toLocalDate()
    val g = remember(day, loc) { gregorianDate(day, loc) }
    val h = remember(day, loc) { hijriDate(day, loc) }
    val timeSize: TextUnit = when (size) { ClockSize.INLINE -> 46.sp; ClockSize.LARGE -> 96.sp; ClockSize.HERO -> 132.sp }

    val clock: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.Bottom) {
            // Dot-matrix only where it is large enough to read at a glance.
            val dot = size != ClockSize.INLINE
            Text(time, color = c.text, fontFamily = if (dot) Fonts.Dot else Fonts.Ui,
                fontWeight = if (dot) FontWeight.Bold else FontWeight.Medium, fontSize = timeSize,
                lineHeight = timeSize, maxLines = 1, letterSpacing = if (dot) 0.sp else (-1).sp)
            if (ampm != null) Text(" $ampm", color = c.textDim, fontSize = (timeSize.value * 0.2f).coerceAtLeast(14f).sp,
                modifier = Modifier.padding(bottom = (timeSize.value * 0.12f).dp))
        }
    }
    if (size == ClockSize.INLINE) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            clock()
            if (showDate) {
                Spacer(Modifier.width(18.dp))
                Column {
                    Text(g, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    if (h.isNotEmpty()) Text(h, color = c.textDim, fontSize = 14.sp, maxLines = 1)
                }
            }
        }
    } else {
        Column(modifier) {
            clock()
            if (showDate) {
                Text(g, color = c.text, fontSize = if (size == ClockSize.HERO) 24.sp else 20.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                if (h.isNotEmpty()) Text(h, color = c.textDim, fontSize = if (size == ClockSize.HERO) 19.sp else 16.sp, maxLines = 1)
            }
        }
    }
}
