package com.drivedeck.app.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.border
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.drivedeck.app.R
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.*
import kotlinx.coroutines.delay
import java.util.Locale

enum class MusicLayout { FULL, COMPACT, HERO }

/**
 * Persistent music player for whatever MediaSession is active (Bluetooth first).
 * Shows only what the player reports: no invented titles, no fake waveform.
 */
@Composable
fun MusicWidget(modifier: Modifier, layout: MusicLayout = MusicLayout.FULL) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val np by MediaRepo.nowPlaying.collectAsState()
    val access by MediaRepo.hasAccess.collectAsState()
    val art = np?.art
    val artImage = remember(art) { art?.asImageBitmap() }
    val hero = layout == MusicLayout.HERO
    val openPlayer = {
        val pkg = np?.packageName ?: AppSettings.btAppPackage
        if (pkg != null) Launchers.openPackage(ctx, pkg) else Launchers.openBluetooth(ctx)
    }

    DeckCard(modifier, padding = 0.dp) {
        // Artwork as a dim backdrop (themes with gradients only).
        if (c.gradients) {
            AnimatedContent(artImage, transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(600)) }, label = "bg") { img ->
                if (img != null) Image(img, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.2f))
                else Box(Modifier.fillMaxSize())
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, c.card.copy(alpha = 0.94f)))))
        }
        Column(Modifier.fillMaxSize().padding(if (hero) 28.dp else 20.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AlbumArt(artImage, np?.packageName, Modifier.fillMaxHeight(if (hero) 1f else 0.92f)
                    .aspectRatio(1f, matchHeightConstraintsFirst = true).pressable(onClick = openPlayer))
                Spacer(Modifier.width(if (hero) 32.dp else 20.dp))
                Column(Modifier.weight(1f)) {
                    if (!access) {
                        Text(stringResource(R.string.media_need_access), color = c.text, fontSize = 18.sp)
                        Spacer(Modifier.height(14.dp))
                        Chip(Icons.Filled.MusicNote, stringResource(R.string.media_allow), { Launchers.openNotificationAccess(ctx) })
                    } else TrackInfo(np, layout, openPlayer)
                    if (hero) {
                        Spacer(Modifier.height(20.dp))
                        AudioVisualizer(Modifier.fillMaxWidth().height(72.dp))
                    }
                }
            }
            if (!hero) AudioVisualizer(Modifier.fillMaxWidth().height(28.dp).padding(top = 6.dp))
            Spacer(Modifier.height(10.dp))
            // Transport controls read left-to-right in every language, like any car stereo.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column {
                    ProgressBar(np)
                    Spacer(Modifier.height(if (layout == MusicLayout.COMPACT) 6.dp else 12.dp))
                    Controls(np, when (layout) { MusicLayout.COMPACT -> 64.dp; MusicLayout.FULL -> 80.dp; MusicLayout.HERO -> 104.dp })
                }
            }
        }
    }
}

@Composable
fun rememberAppIcon(pkg: String?): ImageBitmap? {
    val ctx = LocalContext.current
    return remember(pkg) {
        pkg?.let { runCatching { ctx.packageManager.getApplicationIcon(it).toBitmap(144, 144).asImageBitmap() }.getOrNull() }
    }
}

/** Album art → player's app icon → note glyph. */
@Composable
private fun AlbumArt(img: ImageBitmap?, pkg: String?, modifier: Modifier) {
    val c = Sulley.colors
    val appIcon = rememberAppIcon(pkg)
    Box(modifier.clip(RoundedCornerShape(22.dp)).background(c.cardHi), contentAlignment = Alignment.Center) {
        AnimatedContent(img, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) }, label = "art") { i ->
            when {
                i != null -> Image(i, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                appIcon != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Image(appIcon, null, Modifier.fillMaxSize(0.42f))
                }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.MusicNote, null, tint = c.metallic, modifier = Modifier.fillMaxSize(0.4f))
                }
            }
        }
    }
}

@Composable
private fun TrackInfo(np: NowPlaying?, layout: MusicLayout, openPlayer: () -> Unit) {
    val c = Sulley.colors
    val hero = layout == MusicLayout.HERO
    if (np == null || !np.hasTrack) {
        Text(stringResource(R.string.media_nothing), color = c.text, fontSize = if (hero) 34.sp else 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.media_hint), color = c.textDim, fontSize = 15.sp)
        Spacer(Modifier.height(14.dp))
        Chip(Icons.Filled.Bluetooth, stringResource(R.string.media_open_player), openPlayer)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (np.isBluetooth) Icons.Filled.Bluetooth else Icons.Filled.MusicNote, null, tint = c.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(np.appName, color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(8.dp))
    val titleSize = when (layout) { MusicLayout.COMPACT -> 22.sp; MusicLayout.FULL -> 26.sp; MusicLayout.HERO -> 40.sp }
    AnimatedContent(np.title ?: "", transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) }, label = "title") { t ->
        Text(t, color = c.text, fontSize = titleSize, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            lineHeight = titleSize * 1.15f)
    }
    Spacer(Modifier.height(4.dp))
    val sub = listOfNotNull(np.artist, np.album.takeIf { hero }).joinToString(" · ")
    if (sub.isNotEmpty()) Text(sub, color = c.textDim, fontSize = if (hero) 22.sp else 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ProgressBar(np: NowPlaying?) {
    val c = Sulley.colors
    if (np == null || !np.hasProgress) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.stroke))
        return
    }
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(np) {
        while (true) {
            pos = np.currentPosition()
            if (!np.isPlaying) break
            delay(500)
        }
    }
    val dur = np.durationMs
    val frac by animateFloatAsState((pos.toFloat() / dur).coerceIn(0f, 1f), tween(500), label = "progress")
    val seekable = np.caps.seek
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(if (seekable) 28.dp else 12.dp)
                .then(if (seekable) Modifier.pointerInput(np) {
                    detectTapGestures { o -> MediaRepo.seekTo((o.x / size.width * dur).toLong()) }
                } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.stroke)) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(CircleShape).background(c.accentBrush))
            }
            if (seekable) BoxWithConstraints(Modifier.fillMaxWidth()) {
                Box(Modifier.offset(x = (maxWidth - 20.dp) * frac).size(20.dp).clip(CircleShape).background(c.accent)
                    .align(Alignment.CenterStart))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(fmtMs(pos), color = c.textDim, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Text(fmtMs(dur), color = c.textDim, fontSize = 14.sp)
        }
    }
}

@Composable
private fun Controls(np: NowPlaying?, main: Dp, gap: Dp = main * 0.4f, side: Float = 0.78f) {
    val c = Sulley.colors
    val caps = np?.caps ?: MediaCaps.KEYS_ONLY
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Icons.Filled.SkipPrevious, main * side, MediaRepo::previous, bg = Color.Transparent, enabled = caps.previous,
            contentDescription = "Previous")
        Spacer(Modifier.width(gap))
        RoundButton(if (np?.isPlaying == true) Icons.Filled.Pause else Icons.Filled.PlayArrow, main, MediaRepo::playPause,
            brush = c.accentBrush, tint = c.onAccent, enabled = caps.playPause, contentDescription = "Play/Pause")
        Spacer(Modifier.width(gap))
        RoundButton(Icons.Filled.SkipNext, main * side, MediaRepo::next, bg = Color.Transparent, enabled = caps.next,
            contentDescription = "Next")
    }
}

/** Real FFT bars from VisualizerRepo; renders nothing when no real data is available. */
@Composable
fun AudioVisualizer(modifier: Modifier, mirrored: Boolean = false) {
    if (!AppSettings.showVisualizer) return
    val c = Sulley.colors
    val levels by VisualizerRepo.levels.collectAsState()
    AnimatedVisibility(levels != null, enter = fadeIn(), exit = fadeOut()) {
        val all = levels ?: return@AnimatedVisibility
        // The small art tile shows every other band so the bars stay readable.
        val l = if (mirrored) all.filterIndexed { i, _ -> i % 2 == 0 } else all.toList()
        val brush = c.accentBrush
        Canvas(modifier) {
            val n = l.size
            val gap = (if (mirrored) 3 else 4).dp.toPx()
            val w = (size.width - gap * (n - 1)) / n
            for (i in 0 until n) {
                val h = (size.height * (0.06f + 0.94f * l[i]))
                val top = if (mirrored) (size.height - h) / 2 else size.height - h
                drawRoundRect(brush, topLeft = Offset(i * (w + gap), top), size = Size(w, h),
                    cornerRadius = CornerRadius(w / 2, w / 2), alpha = 0.85f)
            }
        }
    }
}

fun fmtMs(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(Locale.US, s / 3600, (s % 3600) / 60, s % 60)
    else "%d:%02d".format(Locale.US, s / 60, s % 60)
}

