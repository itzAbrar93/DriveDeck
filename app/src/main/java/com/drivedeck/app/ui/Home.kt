package com.drivedeck.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import com.drivedeck.app.R
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.widgets.PrayerDayDialog
import com.drivedeck.app.ui.widgets.currentLocale
import com.drivedeck.app.ui.widgets.fmtMs
import com.drivedeck.app.ui.widgets.hijriDate
import com.drivedeck.app.ui.widgets.prayerName
import com.drivedeck.app.ui.widgets.weatherInfo
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Clock + weather · now playing · next prayer + speed. All values are live; nothing is made up. */
@Composable
fun HomeDashboard(now: LocalDateTime) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.u)) {
        Column(Modifier.width(300.u).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(18.u)) {
            ClockCard(now, Modifier.fillMaxWidth().weight(1f))
            if (AppSettings.showWeather) WeatherCard(Modifier.fillMaxWidth().height(120.u))
        }
        NowPlayingCard(Modifier.weight(1f).fillMaxHeight())
        if (AppSettings.showPrayer || AppSettings.showSpeed) {
            Column(Modifier.width(300.u).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(18.u)) {
                if (AppSettings.showPrayer) PrayerCard(now, Modifier.fillMaxWidth().weight(1f))
                if (AppSettings.showSpeed) SpeedCard(if (AppSettings.showPrayer) Modifier.fillMaxWidth().height(150.u)
                    else Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

// ------------------------------------------------------------------ clock

@Composable
private fun ClockCard(now: LocalDateTime, modifier: Modifier) {
    val c = Sulley.colors
    val loc = currentLocale()
    val day = now.toLocalDate()
    val time = now.format(DateTimeFormatter.ofPattern(if (AppSettings.use24h) "HH:mm" else "hh:mm", Locale.US))
    val date = remember(day, loc) { day.format(DateTimeFormatter.ofPattern("EEEE, MMM d", loc)) }
    val hijri = remember(day, loc) { hijriDate(day, loc) }
    FlatCard(modifier) {
        Column(Modifier.fillMaxSize().padding(start = 26.u, end = 26.u, top = 26.u, bottom = 22.u),
            verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                if (AppSettings.showClock) Text(time, color = c.text, fontFamily = Fonts.Num, fontWeight = FontWeight.ExtraBold,
                    fontSize = 96.us, lineHeight = 86.us, maxLines = 1, softWrap = false)
                Text(date, color = c.text, fontSize = 18.us, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 14.u))
                if (hijri.isNotEmpty()) Text(hijri, color = c.textDim, fontSize = 15.us, maxLines = 1, modifier = Modifier.padding(top = 4.u))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.u)) {
                listOf(c.accent to 1f, c.accent2 to 1f, c.olive to 1f, c.stroke to 3f).forEach { (col, w) ->
                    Box(Modifier.weight(w).height(4.u).clip(RoundedCornerShape(2.u)).background(col))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ weather

private fun weatherIcon(w: Weather): ImageVector = when (w.code) {
    0 -> if (w.isDay) SulleyIcons.Sun else SulleyIcons.Moon
    1 -> if (w.isDay) SulleyIcons.Sun else SulleyIcons.Moon
    2, 3 -> SulleyIcons.Cloud
    45, 48 -> SulleyIcons.Fog
    in 51..67, in 80..82 -> SulleyIcons.Rain
    in 71..77, 85, 86 -> SulleyIcons.Snow
    in 95..99 -> SulleyIcons.Storm
    else -> SulleyIcons.Cloud
}

/** Cream card. Temperature and condition from open-meteo, city from the device's geocoder. */
@Composable
private fun WeatherCard(modifier: Modifier) {
    val c = Sulley.colors
    val w by WeatherRepo.weather.collectAsState()
    val city by PlaceRepo.city.collectAsState()
    val ink = c.bg
    Row(
        modifier.clip(RoundedCornerShape(22.u)).background(c.text).padding(horizontal = 26.u),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.u),
    ) {
        val weather = w
        if (weather != null) Icon(weatherIcon(weather), null, tint = ink, modifier = Modifier.size(52.u))
        Column {
            Text(if (weather != null) "${Math.round(weather.tempC)}°" else "--°", color = ink, fontFamily = Fonts.Num,
                fontWeight = FontWeight.ExtraBold, fontSize = 52.us, lineHeight = 52.us, maxLines = 1)
            val label = if (weather != null) listOfNotNull(stringResource(weatherInfo(weather).second), city).joinToString(" · ")
                else stringResource(R.string.weather_none)
            Text(label, color = androidx.compose.ui.graphics.lerp(ink, c.text, 0.3f), fontSize = 15.us, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------ now playing

@Composable
private fun NowPlayingCard(modifier: Modifier) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val np by MediaRepo.nowPlaying.collectAsState()
    val access by MediaRepo.hasAccess.collectAsState()
    val art = remember(np?.art) { np?.art?.asImageBitmap() }
    val openPlayer = {
        val pkg = np?.packageName ?: AppSettings.btAppPackage
        if (pkg != null) Launchers.openPackage(ctx, pkg) else Launchers.openBluetooth(ctx)
    }
    FlatCard(modifier) {
        Column(Modifier.fillMaxSize().padding(horizontal = 28.u, vertical = 24.u), verticalArrangement = Arrangement.spacedBy(22.u)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.u).clip(CircleShape).background(if (np?.isPlaying == true) c.olive else c.textFaint))
                Spacer(Modifier.width(10.u))
                val source = if (np == null || np!!.isBluetooth) stringResource(R.string.nav_bluetooth) else np!!.appName
                Text(stringResource(R.string.now_playing_fmt, source).uppercase(currentLocale()), color = c.textDim,
                    fontSize = 15.us, fontWeight = FontWeight.SemiBold, letterSpacing = 1.8f.us, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                SourceMenu()
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.u)) {
                Box(Modifier.size(190.u).clip(RoundedCornerShape(18.u)).pressable(onClick = openPlayer)) {
                    if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else SunsetArt(Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f)) {
                    when {
                        !access -> {
                            Text(stringResource(R.string.media_need_access), color = c.text, fontSize = 22.us, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(14.u))
                            PillButton(stringResource(R.string.media_allow)) { Launchers.openNotificationAccess(ctx) }
                        }
                        np == null || !np!!.hasTrack -> {
                            Text(stringResource(R.string.media_nothing), color = c.text, fontSize = 40.us, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.8f).us, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(R.string.media_hint), color = c.textDim, fontSize = 15.us, modifier = Modifier.padding(top = 8.u))
                            Spacer(Modifier.height(14.u))
                            PillButton(stringResource(R.string.media_open_player), openPlayer)
                        }
                        else -> {
                            Text(np!!.title ?: "", color = c.text, fontSize = 40.us, lineHeight = 42.us, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.8f).us, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            np!!.artist?.let {
                                Text(it, color = c.accent, fontSize = 20.us, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.u))
                            }
                            np!!.album?.let {
                                Text(it, color = c.textDim, fontSize = 15.us, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.u))
                            }
                        }
                    }
                }
            }
            // Player controls read left-to-right in every language, like any car stereo.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Progress(np) }
            Spacer(Modifier.weight(1f))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Controls(np) }
        }
    }
}

/** The design's placeholder artwork, shown when the player sends none. */
@Composable
private fun SunsetArt(modifier: Modifier) {
    val c = Sulley.colors
    Canvas(modifier) {
        val k = size.width / 190f
        drawRect(c.accent2)
        drawCircle(c.accent, 58f * k, Offset(95f * k, 118f * k))
        drawRect(c.bg, Offset(0f, 118f * k), Size(size.width, 72f * k))
        listOf(128f to 1f, 144f to 0.7f, 160f to 0.4f).forEach { (y, a) ->
            drawRect(c.accent2, Offset(0f, y * k), Size(size.width, 6f * k), alpha = a)
        }
    }
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    val c = Sulley.colors
    Box(Modifier.height(48.u).pressable(onClick = onClick).clip(RoundedCornerShape(24.u)).border(1.u, c.text, RoundedCornerShape(24.u))
        .padding(horizontal = 22.u), contentAlignment = Alignment.Center) {
        Text(label, color = c.text, fontSize = 16.us, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Track, fill and thumb; tap to seek only when the player allows it. Hidden times when the player reports no duration. */
@Composable
private fun Progress(np: NowPlaying?) {
    val c = Sulley.colors
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(np) {
        while (np != null) {
            pos = np.currentPosition()
            if (!np.isPlaying) break
            delay(500)
        }
    }
    val has = np != null && np.hasProgress
    val dur = np?.durationMs ?: 0L
    val frac by animateFloatAsState(if (has) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f, tween(500), label = "progress")
    val seekable = has && np!!.caps.seek
    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(24.u).then(if (seekable) Modifier.pointerInput(np) {
                detectTapGestures { o -> MediaRepo.seekTo((o.x / size.width * dur).toLong()) }
            } else Modifier),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(8.u).clip(RoundedCornerShape(4.u)).background(c.stroke)) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(4.u)).background(c.accent))
            }
            if (has) Box(Modifier.offset(x = (maxWidth - 18.u) * frac).size(18.u).clip(CircleShape).background(c.text)
                .border(3.u, c.bg, CircleShape))
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.u)) {
            Text(if (has) fmtMs(pos) else "", color = c.textDim, fontFamily = Fonts.Num, fontWeight = FontWeight.SemiBold, fontSize = 18.us)
            Spacer(Modifier.weight(1f))
            Text(if (has) fmtMs(dur) else "", color = c.textDim, fontFamily = Fonts.Num, fontWeight = FontWeight.SemiBold, fontSize = 18.us)
        }
    }
}

/**
 * Shuffle · previous · play/pause · next · repeat. Each button works only when the player
 * offers that action; shuffle and repeat only where the player publishes them as custom actions.
 */
@Composable
private fun Controls(np: NowPlaying?) {
    val c = Sulley.colors
    val caps = np?.caps ?: MediaCaps.KEYS_ONLY
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(36.u, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        CtrlButton(SulleyIcons.Shuffle, "Shuffle", 52, 14, 24, c.textDim, Color.Transparent, null, caps.shuffleAction != null) {
            MediaRepo.customAction(caps.shuffleAction)
        }
        CtrlButton(SulleyIcons.Previous, "Previous", 60, 16, 24, c.text, c.bg, c.stroke, caps.previous, MediaRepo::previous)
        CtrlButton(if (np?.isPlaying == true) SulleyIcons.Pause else SulleyIcons.Play, if (np?.isPlaying == true) "Pause" else "Play",
            84, 24, 30, c.onAccent, c.accent, null, caps.playPause, MediaRepo::playPause)
        CtrlButton(SulleyIcons.Next, "Next", 60, 16, 24, c.text, c.bg, c.stroke, caps.next, MediaRepo::next)
        CtrlButton(SulleyIcons.Repeat, "Repeat", 52, 14, 24, c.textDim, Color.Transparent, null, caps.repeatAction != null) {
            MediaRepo.customAction(caps.repeatAction)
        }
    }
}

@Composable
private fun CtrlButton(
    icon: ImageVector, label: String, size: Int, radius: Int, iconSize: Int, tint: Color, fill: Color, edge: Color?,
    enabled: Boolean, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(radius.u)
    Box(
        Modifier.size(size.u).alpha(if (enabled) 1f else 0.35f).pressable(enabled = enabled, onClick = onClick).clip(shape).background(fill)
            .then(if (edge != null) Modifier.border(1.u, edge, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(iconSize.u)) }
}

/** ⋯ menu: choose the music source (automatic, or one of the active players). */
@Composable
private fun SourceMenu() {
    val c = Sulley.colors
    val sessions by MediaRepo.sessions.collectAsState()
    var open by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.size(44.u).pressable { open = true }, contentAlignment = Alignment.Center) {
            Icon(SulleyIcons.More, stringResource(R.string.media_source), tint = c.text, modifier = Modifier.size(22.u))
        }
        DropdownMenu(open, { open = false }, containerColor = c.cardHi) {
            val choose = { pkg: String? -> AppSettings.updateMediaSource(pkg); MediaRepo.reselect(); open = false }
            DropdownMenuItem(text = { Text(stringResource(R.string.source_auto), color = if (AppSettings.mediaSource == null) c.accent else c.text,
                fontSize = 18.us) }, onClick = { choose(null) }, modifier = Modifier.heightIn(min = 56.u))
            sessions.forEach { s ->
                DropdownMenuItem(text = { Text(s.appName, color = if (AppSettings.mediaSource == s.packageName) c.accent else c.text,
                    fontSize = 18.us) }, onClick = { choose(s.packageName) }, modifier = Modifier.heightIn(min = 56.u))
            }
        }
    }
}

// ------------------------------------------------------------------ prayer

private val arabicPrayer = mapOf(
    Prayer.FAJR to "الفجر", Prayer.SUNRISE to "الشروق", Prayer.DHUHR to "الظهر",
    Prayer.ASR to "العصر", Prayer.MAGHRIB to "المغرب", Prayer.ISHA to "العشاء",
)

/** Next prayer (computed offline from the last GPS fix), its time and the countdown. Tap for the whole day. */
@Composable
private fun PrayerCard(now: LocalDateTime, modifier: Modifier) {
    val c = Sulley.colors
    val loc = currentLocale()
    val lat = AppSettings.lastLat
    val lng = AppSettings.lastLng
    val (prayer, at) = remember(now, lat, lng) { PrayerTimes.next(now, lat, lng) }
    var showAll by remember { mutableStateOf(false) }
    val left = Duration.between(now, at)
    val h = left.toHours()
    val m = left.toMinutes() % 60 + if (left.seconds % 60 > 0) 1 else 0
    val countdown = if (h > 0) "$h${stringResource(R.string.hours_short)} $m${stringResource(R.string.minutes_short)}"
        else "$m${stringResource(R.string.minutes_short)}"
    val name = prayerName(prayer).let { if (loc.language == "ar") it else "$it · ${arabicPrayer[prayer]}" }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(modifier.clip(RoundedCornerShape(22.u)).background(c.prayerBg).border(1.u, c.prayerStroke, RoundedCornerShape(22.u))
        .pressable { showAll = true }) {
        // Two arches, top corner, as in the design.
        Canvas(Modifier.align(Alignment.TopEnd).offset(x = 70.u, y = (-40).u).size(150.u, 190.u).alpha(0.35f)) {
            val k = size.width / 150f
            val st = Stroke(2f * k)
            drawArc(c.olive, 180f, 180f, false, Offset(10f * k, 15f * k), Size(130f * k, 130f * k), style = st)
            drawLine(c.olive, Offset(10f * k, 80f * k), Offset(10f * k, 190f * k), 2f * k)
            drawLine(c.olive, Offset(140f * k, 80f * k), Offset(140f * k, 190f * k), 2f * k)
            drawArc(c.olive, 180f, 180f, false, Offset(34f * k, 45f * k), Size(82f * k, 82f * k), style = st)
            drawLine(c.olive, Offset(34f * k, 86f * k), Offset(34f * k, 190f * k), 2f * k)
            drawLine(c.olive, Offset(116f * k, 86f * k), Offset(116f * k, 190f * k), 2f * k)
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 24.u, vertical = 22.u), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.next_prayer).uppercase(loc), color = c.prayerText, fontSize = 15.us,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.8f.us, maxLines = 1, modifier = Modifier.weight(1f))
                Icon(SulleyIcons.Chevron, null, tint = c.text, modifier = Modifier.size(18.u).graphicsLayer { if (rtl) scaleX = -1f })
            }
            Column {
                Text(name, color = c.text, fontSize = 22.us, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(at.format(DateTimeFormatter.ofPattern(if (AppSettings.use24h) "HH:mm" else "hh:mm", Locale.US)), color = c.text,
                    fontFamily = Fonts.Num, fontWeight = FontWeight.ExtraBold, fontSize = 72.us, lineHeight = 72.us, maxLines = 1)
                Text(stringResource(R.string.prayer_in_fmt, countdown), color = c.prayerText, fontSize = 15.us, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (showAll) PrayerDayDialog(now, prayer, onDismiss = { showAll = false })
}

// ------------------------------------------------------------------ speed

/** GPS speed with a half-dial (0–200 km/h). "--" without a fresh fix. Brick above the alert limit. */
@Composable
private fun SpeedCard(modifier: Modifier) {
    val c = Sulley.colors
    val speed by LocationRepo.speedKmh.collectAsState()
    val v = speed ?: 0f
    val anim by animateFloatAsState(v, tween(800), label = "speed")
    val over = speed != null && AppSettings.speedAlertOn && v > AppSettings.speedLimit
    val tint = if (over) c.accent2 else c.accent
    FlatCard(modifier) {
        Row(Modifier.fillMaxSize().padding(horizontal = 24.u, vertical = 18.u), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.u)) {
            Canvas(Modifier.size(96.u, 64.u)) {
                val k = size.width / 96f
                val tl = Offset(8f * k, 18f * k)
                val arc = Size(80f * k, 80f * k)
                drawArc(c.stroke, 180f, 180f, false, tl, arc, style = Stroke(8f * k))
                val frac = (anim / 200f).coerceIn(0f, 1f)
                if (frac > 0.003f) drawArc(tint, 180f, 180f * frac, false, tl, arc, style = Stroke(8f * k))
                val a = Math.toRadians(180.0 + 180.0 * frac)
                val center = Offset(48f * k, 58f * k)
                drawLine(c.text, center, Offset(center.x + (30f * k * Math.cos(a)).toFloat(), center.y + (30f * k * Math.sin(a)).toFloat()),
                    3f * k, cap = StrokeCap.Round)
                drawCircle(c.text, 5f * k, center)
            }
            Column {
                Text(if (speed == null) "--" else Math.round(anim).toString(), color = if (over) c.accent2 else c.text,
                    fontFamily = Fonts.Num, fontWeight = FontWeight.ExtraBold, fontSize = 64.us, lineHeight = 64.us, maxLines = 1)
                val state = when {
                    speed == null -> stringResource(R.string.speed_no_gps)
                    v <= PARKED_MAX_KMH -> stringResource(R.string.speed_parked)
                    else -> stringResource(R.string.speed_driving)
                }
                Text("${stringResource(R.string.speed_unit)} · $state", color = c.textDim, fontSize = 15.us,
                    fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}
