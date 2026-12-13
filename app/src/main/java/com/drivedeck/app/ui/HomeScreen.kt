package com.drivedeck.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.data.MediaRepo
import com.drivedeck.app.data.NowPlaying
import com.drivedeck.app.data.Prayer
import com.drivedeck.app.data.PrayerTimes
import com.drivedeck.app.data.Weather
import com.drivedeck.app.data.WeatherRepo
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(now: LocalDateTime, onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TopBar(now)
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MediaCard(Modifier.weight(1.25f).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                NavCard(Modifier.fillMaxWidth().weight(1f), onOpenSettings)
                Row(Modifier.fillMaxWidth().weight(1.05f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SpeedCard(Modifier.weight(1f).fillMaxHeight())
                    PrayerCard(Modifier.weight(1f).fillMaxHeight(), now)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- top bar

@Composable
private fun TopBar(now: LocalDateTime) {
    val ctx = LocalContext.current
    val loc = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val weather by WeatherRepo.weather.collectAsState()
    val (time, ampm) = formatTime(now, AppSettings.use24h, loc)
    val gDate = remember(now.toLocalDate(), loc) { now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", loc)) }
    val hDate = remember(now.toLocalDate(), loc) {
        try {
            DateTimeFormatter.ofPattern("d MMMM y", loc).withChronology(HijrahChronology.INSTANCE)
                .format(HijrahDate.from(now.toLocalDate()))
        } catch (_: Exception) { "" }
    }
    Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(time, color = C.Text, fontSize = 46.sp, fontWeight = FontWeight.Light, lineHeight = 46.sp)
            if (ampm != null) Text(" $ampm", color = C.TextDim, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        Spacer(Modifier.width(18.dp))
        Column {
            Text(gDate, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (hDate.isNotEmpty()) Text(hDate, color = C.TextDim, fontSize = 14.sp)
        }
        Spacer(Modifier.weight(1f))
        weather?.let { WeatherChip(it) }
        Spacer(Modifier.width(10.dp))
        RoundButton(Icons.Filled.Bluetooth, 48.dp, { Launchers.openBluetooth(ctx) }, tint = C.Accent)
    }
}

fun formatTime(now: LocalDateTime, use24h: Boolean, loc: Locale): Pair<String, String?> =
    if (use24h) now.format(DateTimeFormatter.ofPattern("HH:mm", loc)) to null
    else now.format(DateTimeFormatter.ofPattern("h:mm", loc)) to now.format(DateTimeFormatter.ofPattern("a", loc))

@Composable
private fun WeatherChip(w: Weather) {
    val (icon, label) = weatherInfo(w)
    Row(
        Modifier.clip(RoundedCornerShape(24.dp)).background(C.Card).border(1.dp, C.Stroke, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = C.Warn, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Text("${Math.round(w.tempC)}°", color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(stringResource(label), color = C.TextDim, fontSize = 13.sp)
            Text("↑${Math.round(w.maxC)}°  ↓${Math.round(w.minC)}°", color = C.TextFaint, fontSize = 12.sp)
        }
    }
}

private fun weatherInfo(w: Weather): Pair<ImageVector, Int> = when (w.code) {
    0 -> (if (w.isDay) Icons.Filled.WbSunny else Icons.Filled.Bedtime) to R.string.w_clear
    1, 2 -> Icons.Filled.WbCloudy to R.string.w_partly
    3 -> Icons.Filled.Cloud to R.string.w_cloudy
    45, 48 -> Icons.Filled.Dehaze to R.string.w_fog
    in 51..57 -> Icons.Filled.Grain to R.string.w_drizzle
    in 61..67, in 80..82 -> Icons.Filled.Umbrella to R.string.w_rain
    in 71..77, 85, 86 -> Icons.Filled.AcUnit to R.string.w_snow
    in 95..99 -> Icons.Filled.Thunderstorm to R.string.w_storm
    else -> Icons.Filled.WbCloudy to R.string.w_cloudy
}

// ---------------------------------------------------------------- media

@Composable
private fun MediaCard(modifier: Modifier) {
    val ctx = LocalContext.current
    val np by MediaRepo.nowPlaying.collectAsState()
    val access by MediaRepo.hasAccess.collectAsState()
    val art = np?.art

    DeckCard(modifier, padding = 0.dp) {
        // Album art as a soft, dimmed backdrop.
        AnimatedContent(art, transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(600)) }, label = "bg") { bmp ->
            if (bmp != null) {
                Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(0.22f))
            } else Box(Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, C.Card.copy(alpha = 0.92f)))))

        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AlbumArt(art, Modifier.fillMaxHeight(0.92f).aspectRatio(1f, matchHeightConstraintsFirst = true))
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    if (!access) {
                        Text(stringResource(R.string.media_need_access), color = C.Text, fontSize = 18.sp)
                        Spacer(Modifier.height(14.dp))
                        Chip(Icons.Filled.MusicNote, stringResource(R.string.media_allow), { Launchers.openNotificationAccess(ctx) })
                    } else {
                        TrackInfo(np)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // Transport controls read left-to-right in every language, like on any car stereo.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column {
                    ProgressBar(np)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        RoundButton(Icons.Filled.SkipPrevious, 64.dp, MediaRepo::previous, bg = Color.Transparent)
                        Spacer(Modifier.width(28.dp))
                        RoundButton(
                            if (np?.isPlaying == true) Icons.Filled.Pause else Icons.Filled.PlayArrow, 80.dp,
                            MediaRepo::playPause, bg = C.Accent, tint = C.Bg,
                        )
                        Spacer(Modifier.width(28.dp))
                        RoundButton(Icons.Filled.SkipNext, 64.dp, MediaRepo::next, bg = Color.Transparent)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumArt(art: android.graphics.Bitmap?, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(C.CardHi), contentAlignment = Alignment.Center) {
        AnimatedContent(art, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) }, label = "art") { bmp ->
            if (bmp != null) Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.MusicNote, null, tint = C.AccentDim, modifier = Modifier.fillMaxSize(0.4f))
            }
        }
    }
}

@Composable
private fun TrackInfo(np: NowPlaying?) {
    if (np == null || np.title.isBlank()) {
        Text(stringResource(R.string.media_nothing), color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.media_hint), color = C.TextDim, fontSize = 15.sp)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.MusicNote, null, tint = C.Accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(np.appName, color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(8.dp))
    AnimatedContent(np.title, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) }, label = "title") { t ->
        Text(t, color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 30.sp)
    }
    Spacer(Modifier.height(4.dp))
    Text(np.artist.ifBlank { stringResource(R.string.media_unknown_artist) }, color = C.TextDim, fontSize = 18.sp,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ProgressBar(np: NowPlaying?) {
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(np) {
        while (true) {
            pos = np?.currentPosition() ?: 0L
            if (np?.isPlaying != true) break
            delay(500)
        }
    }
    val dur = np?.durationMs ?: 0L
    val frac = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val animFrac by animateFloatAsState(frac, tween(500), label = "progress")
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(C.Stroke)) {
            Box(Modifier.fillMaxWidth(animFrac).fillMaxHeight().clip(CircleShape).background(C.Accent))
        }
        if (dur > 0) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(fmtMs(pos), color = C.TextFaint, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(fmtMs(dur), color = C.TextFaint, fontSize = 12.sp)
            }
        }
    }
}

private fun fmtMs(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(Locale.US, s / 3600, (s % 3600) / 60, s % 60)
    else "%d:%02d".format(Locale.US, s / 60, s % 60)
}

// ---------------------------------------------------------------- navigation

@Composable
private fun NavCard(modifier: Modifier, onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    val hasWaze = remember { Launchers.isInstalled(ctx, Launchers.WAZE) }
    val fuelQ = stringResource(R.string.q_fuel)
    val foodQ = stringResource(R.string.q_food)

    fun goTo(addr: String) {
        if (addr.isBlank()) { Launchers.toast(ctx, R.string.nav_set_address); onOpenSettings() }
        else Launchers.navigate(ctx, addr)
    }

    DeckCard(modifier, padding = 16.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).height(52.dp).pressable { Launchers.mapsSearch(ctx) }
                        .clip(RoundedCornerShape(16.dp)).background(C.Bg).border(1.dp, C.Stroke, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, null, tint = C.Accent, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.nav_search), color = C.TextDim, fontSize = 18.sp)
                }
                Spacer(Modifier.width(10.dp))
                RoundButton(Icons.Filled.Map, 52.dp, { Launchers.openMaps(ctx) }, bg = C.AccentDim,
                    shape = RoundedCornerShape(16.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(Icons.Filled.Home, stringResource(R.string.nav_go_home)) { goTo(AppSettings.homeAddress) }
                QuickTile(Icons.Filled.Work, stringResource(R.string.nav_go_work)) { goTo(AppSettings.workAddress) }
                QuickTile(Icons.Filled.LocalGasStation, stringResource(R.string.nav_fuel)) { Launchers.searchNearby(ctx, fuelQ) }
                if (hasWaze) QuickTile(Icons.Filled.Navigation, stringResource(R.string.nav_waze)) { Launchers.openWaze(ctx) }
                else QuickTile(Icons.Filled.Restaurant, stringResource(R.string.nav_food)) { Launchers.searchNearby(ctx, foodQ) }
            }
        }
    }
}

@Composable
private fun RowScope.QuickTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).pressable(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(C.CardHi)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = C.Accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = C.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- speed

@Composable
private fun SpeedCard(modifier: Modifier) {
    val speed by LocationRepo.speedKmh.collectAsState()
    val limit = AppSettings.speedLimit
    val v = speed ?: 0f
    val anim by animateFloatAsState(v, tween(800), label = "speed")
    val over = speed != null && v > limit
    val color by animateColorAsState(if (over) C.Danger else C.Accent, tween(400), label = "speedColor")

    DeckCard(modifier, padding = 14.dp) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = 10.dp.toPx()
            val d = minOf(size.width, size.height * 1.15f) - stroke
            val tl = Offset((size.width - d) / 2, (size.height - d * 0.87f) / 2 + stroke / 2)
            val arcSize = Size(d, d)
            drawArc(C.Stroke, 150f, 240f, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            val sweep = 240f * (anim / 200f).coerceIn(0f, 1f)
            if (sweep > 0.5f) drawArc(color, 150f, sweep, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (speed == null) "--" else Math.round(anim).toString(), color = if (over) C.Danger else C.Text,
                fontSize = 44.sp, fontWeight = FontWeight.Light, lineHeight = 44.sp)
            Text(stringResource(R.string.speed_unit), color = C.TextDim, fontSize = 13.sp)
        }
        Text(
            if (speed == null) stringResource(R.string.speed_no_gps) else stringResource(R.string.speed_limit_fmt, limit.toString()),
            color = C.TextFaint, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

// ---------------------------------------------------------------- prayer

@Composable
fun prayerName(p: Prayer) = stringResource(
    when (p) {
        Prayer.FAJR -> R.string.fajr; Prayer.SUNRISE -> R.string.sunrise; Prayer.DHUHR -> R.string.dhuhr
        Prayer.ASR -> R.string.asr; Prayer.MAGHRIB -> R.string.maghrib; Prayer.ISHA -> R.string.isha
    }
)

@Composable
private fun PrayerCard(modifier: Modifier, now: LocalDateTime) {
    val lat = AppSettings.lastLat
    val lng = AppSettings.lastLng
    val minute = now.withSecond(0).withNano(0)
    val (prayer, at) = remember(minute, lat, lng) { PrayerTimes.next(now, lat, lng) }
    val loc = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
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
                Icon(Icons.Filled.Mosque, null, tint = C.Good, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.prayer_title), color = C.TextDim, fontSize = 13.sp, maxLines = 1)
            }
            Column {
                Text(prayerName(prayer), color = C.Text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Text(formatTime(at, AppSettings.use24h, loc).let { (t, a) -> if (a != null) "$t $a" else t },
                    color = C.TextDim, fontSize = 18.sp)
            }
            Text(stringResource(R.string.prayer_in_fmt, countdown), color = C.Good, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }

    if (showAll) {
        val all = remember(now.toLocalDate(), lat, lng) { PrayerTimes.forDate(now.toLocalDate(), lat, lng) }
        AlertDialog(
            onDismissRequest = { showAll = false },
            confirmButton = { TextButton({ showAll = false }) { Text("OK") } },
            containerColor = C.CardHi,
            title = { Text(now.toLocalDate().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", loc))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    all.forEach { (p, t) ->
                        Row(Modifier.width(260.dp)) {
                            Text(prayerName(p), color = if (p == prayer) C.Good else C.Text, fontSize = 20.sp,
                                fontWeight = if (p == prayer) FontWeight.Bold else FontWeight.Normal)
                            Spacer(Modifier.weight(1f))
                            Text(formatTime(t, AppSettings.use24h, loc).let { (a, b) -> if (b != null) "$a $b" else a },
                                color = C.TextDim, fontSize = 20.sp)
                        }
                    }
                }
            },
        )
    }
}
