package com.drivedeck.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
                Spacer(Modifier.height(12.dp))
                dock(false)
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
            drawRect(Brush.radialGradient(listOf(c.metallic.copy(alpha = 0.55f), c.bg.copy(alpha = 0f)),
                center = Offset(size.width * 0.12f, size.height * 0.05f), radius = size.width * 0.6f))
            drawRect(Brush.radialGradient(listOf(c.accent2.copy(alpha = 0.16f), c.bg.copy(alpha = 0f)),
                center = Offset(size.width * 0.95f, size.height * 1.0f), radius = size.width * 0.5f))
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
