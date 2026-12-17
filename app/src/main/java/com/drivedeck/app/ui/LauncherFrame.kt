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
 * The Sulley shell, drawn on the design's 1280×720 grid: top bar, the page, the dock and
 * the footer. The dock sits at the bottom, or on the physical left/right edge.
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
        ProvideDesignScale {
            val body: @Composable (Modifier) -> Unit = { m ->
                Box(m) { if (screen == Screen.HOME) Dashboard(theme, now, actions) else content() }
            }
            Column(Modifier.fillMaxSize().padding(start = 24.u, end = 24.u, top = 24.u, bottom = 18.u),
                verticalArrangement = Arrangement.spacedBy(18.u)) {
                TopBar(now, actions, appsSearch = screen == Screen.APPS)
                when {
                    !AppSettings.showDock -> body(Modifier.fillMaxWidth().weight(1f))
                    AppSettings.dockPosition == DockPosition.BOTTOM -> {
                        body(Modifier.fillMaxWidth().weight(1f))
                        Dock(screen.dockTarget(), vertical = false, onNavigate = onNavigate)
                    }
                    else -> CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(18.u)) {
                            val left = AppSettings.dockPosition == DockPosition.LEFT
                            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                                if (left) Dock(screen.dockTarget(), vertical = true, onNavigate = onNavigate)
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides dir) { body(Modifier.weight(1f).fillMaxHeight()) }
                            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                                if (!left) Dock(screen.dockTarget(), vertical = true, onNavigate = onNavigate)
                            }
                        }
                    }
                }
                Footer()
            }
        }
    }
}

/** Flat colour (the design has no gradients), or the user's own picture under a dark veil. */
@Composable
fun AppBackground(@Suppress("UNUSED_PARAMETER") theme: ThemeId) {
    val c = Sulley.colors
    if (AppSettings.background != BackgroundStyle.IMAGE) {
        Box(Modifier.fillMaxSize().background(c.bg))
        return
    }
    val ctx = LocalContext.current
    val uri = AppSettings.backgroundUri
    val img by produceState<ImageBitmap?>(null, uri) { value = uri?.let { decodeBackground(ctx, it) } }
    Box(Modifier.fillMaxSize().background(c.bg)) {
        img?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.72f)))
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
