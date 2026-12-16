package com.drivedeck.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.drivedeck.app.R
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.ui.widgets.AppDock
import com.drivedeck.app.ui.widgets.DockTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

enum class Screen { HOME, APPS, STUDIO, SETTINGS, DIAGNOSTICS }

fun Screen.dockTarget(): DockTarget? = when (this) {
    Screen.HOME -> DockTarget.HOME
    Screen.APPS -> DockTarget.APPS
    Screen.STUDIO -> DockTarget.STUDIO
    Screen.SETTINGS, Screen.DIAGNOSTICS -> DockTarget.SETTINGS
}

/**
 * Background + content + dock, with the dock at the bottom or on the physical
 * left/right edge (independent of language direction).
 */
@Composable
fun LauncherFrame(
    screen: Screen,
    now: LocalDateTime,
    theme: ThemeId,
    actions: DashboardActions,
    onNavigate: (DockTarget) -> Unit,
    onControls: () -> Unit,
    content: @Composable () -> Unit,
) {
    val dir = LocalLayoutDirection.current
    Box(Modifier.fillMaxSize()) {
        AppBackground(theme)
        val body: @Composable (Modifier) -> Unit = { m ->
            Box(m) { if (screen == Screen.HOME) Dashboard(theme, now, actions) else content() }
        }
        val dock: @Composable (Boolean) -> Unit = { vertical ->
            AppDock(vertical, screen.dockTarget(), showMiniPlayer = screen != Screen.HOME, onNavigate = onNavigate, onControls = onControls)
        }
        val pad = Modifier.fillMaxSize().padding(14.dp)
        when {
            !AppSettings.showDock -> body(pad)
            AppSettings.dockPosition == DockPosition.BOTTOM -> Column(pad) {
                body(Modifier.fillMaxWidth().weight(1f))
                Spacer(Modifier.height(14.dp))
                dock(false)
                if (screen == Screen.HOME && (theme == ThemeId.SIGNATURE || theme == ThemeId.MIDNIGHT) && !isCompactHeight()) Tagline()
            }
            else -> CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(pad) {
                    val left = AppSettings.dockPosition == DockPosition.LEFT
                    if (left) { dock(true); Spacer(Modifier.width(12.dp)) }
                    CompositionLocalProvider(LocalLayoutDirection provides dir) { body(Modifier.weight(1f).fillMaxHeight()) }
                    if (!left) { Spacer(Modifier.width(12.dp)); dock(true) }
                }
            }
        }
    }
}

private fun BackgroundStyle.resolve(theme: ThemeId) = if (this != BackgroundStyle.THEME) this else when (theme) {
    ThemeId.SIGNATURE, ThemeId.MUSIC -> BackgroundStyle.GLOW
    ThemeId.COCKPIT -> BackgroundStyle.METALLIC
    ThemeId.MINIMAL, ThemeId.MIDNIGHT -> BackgroundStyle.SOLID
}

@Composable
fun AppBackground(theme: ThemeId) {
    val c = Sulley.colors
    when (AppSettings.background.resolve(theme)) {
        BackgroundStyle.SOLID, BackgroundStyle.THEME -> Box(Modifier.fillMaxSize().background(c.bg))
        BackgroundStyle.METALLIC -> Box(Modifier.fillMaxSize().background(c.bg).background(
            Brush.verticalGradient(0f to c.metallic.copy(alpha = 0.32f), 0.45f to c.bg, 1f to c.bg)))
        BackgroundStyle.GLOW -> Canvas(Modifier.fillMaxSize().background(c.bg)) {
            drawRect(Brush.radialGradient(listOf(c.metallic.copy(alpha = 0.28f), c.bg.copy(alpha = 0f)),
                center = Offset(size.width * 0.12f, size.height * 0.05f), radius = size.width * 0.6f))
            drawRect(Brush.radialGradient(listOf(c.accent2.copy(alpha = 0.08f), c.bg.copy(alpha = 0f)),
                center = Offset(size.width * 0.95f, size.height * 1.0f), radius = size.width * 0.5f))
            waves(c)
        }
        BackgroundStyle.IMAGE -> {
            val ctx = LocalContext.current
            val uri = AppSettings.backgroundUri
            val img by produceState<ImageBitmap?>(null, uri) { value = uri?.let { decodeBackground(ctx, it) } }
            Box(Modifier.fillMaxSize().background(c.bg)) {
                img?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.62f)))
            }
        }
    }
}

/** Two soft light trails sweeping behind the cards, cyan into purple. */
private fun DrawScope.waves(c: SulleyColors) {
    val w = size.width; val h = size.height
    fun trail(y0: Float, y1: Float, y2: Float, y3: Float) = Path().apply {
        moveTo(0f, h * y0); cubicTo(w * 0.3f, h * y1, w * 0.62f, h * y2, w, h * y3)
    }
    val fill = trail(0.60f, 0.52f, 0.74f, 0.54f).apply { lineTo(w, h); lineTo(0f, h); close() }
    drawPath(fill, Brush.verticalGradient(listOf(c.metallic.copy(alpha = 0.10f), c.bg.copy(alpha = 0f)), startY = h * 0.5f, endY = h * 0.95f))
    val line = Brush.horizontalGradient(listOf(c.accent.copy(alpha = 0.03f), c.accent.copy(alpha = 0.22f), c.accent2.copy(alpha = 0.22f), c.accent2.copy(alpha = 0.03f)))
    drawPath(trail(0.60f, 0.52f, 0.74f, 0.54f), line, style = Stroke(2.dp.toPx()))
    drawPath(trail(0.64f, 0.58f, 0.78f, 0.60f), line, alpha = 0.5f, style = Stroke(1.dp.toPx()))
}

/** "Made for the drive." between two fading lines. */
@Composable
private fun Tagline() {
    val c = Sulley.colors
    Row(Modifier.fillMaxWidth().height(34.dp).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center) {
        Box(Modifier.width(200.dp).height(1.dp).background(Brush.horizontalGradient(listOf(c.bg.copy(alpha = 0f), c.accent.copy(alpha = 0.6f)))))
        Text(stringResource(R.string.tagline), color = c.accent2.lighten(), fontSize = 17.sp, fontStyle = FontStyle.Italic,
            modifier = Modifier.padding(horizontal = 22.dp))
        Box(Modifier.width(200.dp).height(1.dp).background(Brush.horizontalGradient(listOf(c.accent2.copy(alpha = 0.6f), c.bg.copy(alpha = 0f)))))
    }
}

private fun androidx.compose.ui.graphics.Color.lighten() = copy(red = red + (1 - red) * 0.35f, green = green + (1 - green) * 0.35f, blue = blue + (1 - blue) * 0.35f)

/** Downsampled to screen size so a large photo cannot blow up memory. */
private suspend fun decodeBackground(ctx: Context, uri: String): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        val u = Uri.parse(uri)
        val dm = ctx.resources.displayMetrics
        val target = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(800)
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, b) }
        var s = 1
        while (maxOf(b.outWidth, b.outHeight) / (s * 2) >= target) s *= 2
        ctx.contentResolver.openInputStream(u)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
        }?.asImageBitmap()
    } catch (_: Exception) { null }
}
