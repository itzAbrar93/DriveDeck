package com.drivedeck.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object C {
    val Bg = Color(0xFF07090D)
    val Card = Color(0xFF11151D)
    val CardHi = Color(0xFF181E29)
    val Stroke = Color(0xFF222A37)
    val Accent = Color(0xFF22D3EE)
    val AccentDim = Color(0xFF0E7490)
    val Warn = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
    val Good = Color(0xFF34D399)
    val Text = Color(0xFFF1F5F9)
    val TextDim = Color(0xFF94A3B8)
    val TextFaint = Color(0xFF64748B)
    val CardGradient = Brush.verticalGradient(listOf(CardHi, Card))
}

@Composable
fun DriveDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Accent,
            onPrimary = C.Bg,
            secondary = C.Warn,
            background = C.Bg,
            onBackground = C.Text,
            surface = C.Card,
            onSurface = C.Text,
            surfaceVariant = C.CardHi,
            onSurfaceVariant = C.TextDim,
            outline = C.Stroke,
        ),
        content = content,
    )
}
