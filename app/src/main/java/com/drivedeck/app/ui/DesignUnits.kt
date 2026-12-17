package com.drivedeck.app.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The Sulley design is drawn on a 1280×720 frame. One design pixel = [LocalUnit] dp,
 * chosen so the frame fits the screen: on a 1280×720 head unit the app matches the
 * design pixel for pixel; on 1024×600 everything scales by the same factor.
 */
val LocalUnit = staticCompositionLocalOf { 1f }

/** Design pixels → dp. */
val Int.u: Dp @Composable @ReadOnlyComposable get() = (this * LocalUnit.current).dp
val Float.u: Dp @Composable @ReadOnlyComposable get() = (this * LocalUnit.current).dp

/** Design pixels → sp, ignoring the system font scale so the layout cannot overflow. */
val Int.us: TextUnit @Composable @ReadOnlyComposable get() =
    (this * LocalUnit.current / LocalDensity.current.fontScale).sp
val Float.us: TextUnit @Composable @ReadOnlyComposable get() =
    (this * LocalUnit.current / LocalDensity.current.fontScale).sp

@Composable
fun ProvideDesignScale(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val unit = minOf(maxWidth.value / 1280f, maxHeight.value / 720f).coerceIn(0.5f, 2f)
        // Material's default text style carries a fixed line height (24sp); scale it with
        // the frame too, or rows grow taller than the design on smaller screens.
        val base = LocalTextStyle.current
        val fontScale = LocalDensity.current.fontScale
        val style = if (base.lineHeight.isSp)
            base.copy(lineHeight = (base.lineHeight.value * unit / fontScale).sp) else base
        CompositionLocalProvider(LocalUnit provides unit, LocalTextStyle provides style) { content() }
    }
}
