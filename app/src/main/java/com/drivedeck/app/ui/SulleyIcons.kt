package com.drivedeck.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The design's own line icons, built from its SVG paths (24×24 grid, 2px strokes).
 * Black strokes/fills; `Icon(tint = …)` colours them.
 */
object SulleyIcons {
    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0z"

    private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float = 0f) = if (r == 0f) "M$x,${y}h${w}v${h}h${-w}z" else
        "M${x + r},${y}h${w - 2 * r}a$r,$r 0 0 1 $r,${r}v${h - 2 * r}a$r,$r 0 0 1 ${-r},${r}h${-(w - 2 * r)}a$r,$r 0 0 1 ${-r},${-r}v${-(h - 2 * r)}a$r,$r 0 0 1 $r,${-r}z"

    private fun icon(name: String, vararg strokes: String, fills: List<String> = emptyList(), width: Float = 2f, size: Float = 24f) =
        ImageVector.Builder(name, 24.dp, 24.dp, size, size).apply {
            strokes.forEach {
                addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
            fills.forEach { addPath(addPathNodes(it), fill = SolidColor(Color.Black)) }
        }.build()

    val Search = icon("search", circle(11f, 11f, 7f), "M20 20l-3.5-3.5")
    val Mic = icon("mic", rect(9f, 3f, 6f, 11f, 3f), "M5 11a7 7 0 0 0 14 0M12 18v3")
    val Bluetooth = icon("bt", "M7 7l10 10-5 4V3l5 4L7 17")
    val Wifi = icon("wifi", "M2 9a15 15 0 0 1 20 0M5.5 12.5a10 10 0 0 1 13 0M9 16a5 5 0 0 1 6 0", fills = listOf(circle(12f, 19.5f, 1f)))
    val WifiOff = icon("wifiOff", "M2 9a15 15 0 0 1 20 0M5.5 12.5a10 10 0 0 1 13 0M9 16a5 5 0 0 1 6 0M3 3l18 18")
    val Cellular = icon("cell", "M5 20v-3M10 20v-7M15 20v-11M20 20V5")
    val More = icon("more", fills = listOf(circle(5f, 12f, 2f), circle(12f, 12f, 2f), circle(19f, 12f, 2f)))
    val Shuffle = icon("shuffle", "M16 3h5v5M4 20L21 3M21 16v5h-5M15 15l6 6M4 4l5 5")
    val Repeat = icon("repeat", "M17 2l4 4-4 4M3 11V9a3 3 0 0 1 3-3h15M7 22l-4-4 4-4M21 13v2a3 3 0 0 1-3 3H3")
    val Previous = icon("prev", fills = listOf("M6 5h2.5v14H6zM20 5v14L9.5 12z"))
    val Next = icon("next", fills = listOf("M15.5 5H18v14h-2.5zM4 5v14l10.5-7z"))
    val Play = icon("play", fills = listOf("M7 4l13 8-13 8z"))
    val Pause = icon("pause", fills = listOf(rect(5f, 4f, 5f, 16f, 1.5f), rect(14f, 4f, 5f, 16f, 1.5f)))
    val Chevron = icon("chevron", "M9 5l7 7-7 7", width = 2.4f)
    val Home = icon("home", "M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z")
    val Apps = icon("apps", rect(4f, 4f, 6f, 6f, 1.5f), rect(14f, 4f, 6f, 6f, 1.5f), rect(4f, 14f, 6f, 6f, 1.5f), rect(14f, 14f, 6f, 6f, 1.5f))
    val Maps = icon("maps", "M12 21s-7-6.2-7-12a7 7 0 0 1 14 0c0 5.8-7 12-7 12z", circle(12f, 9f, 2.5f))
    val Music = icon("music", "M9 18V5l11-2v13", circle(6f, 18f, 3f), circle(17f, 16f, 3f))
    val Phone = icon("phone", "M5 3h4l2 5-2.5 1.5a11 11 0 0 0 6 6L16 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 5a2 2 0 0 1 2-2z")
    val Settings = icon("settings", "M4 7h10M18 7h2M4 17h4M12 17h8", circle(16f, 7f, 2.5f), circle(10f, 17f, 2.5f))
    val Navigation = icon("nav", "M12 2l8 20-8-5-8 5z", width = 2.2f)
    val Mosque = icon("mosque", "M5 22V11a7 7 0 0 1 14 0v11M9 22v-6a3 3 0 0 1 6 0v6M12 4V2", width = 2.2f)
    val Fuel = icon("fuel", "M4 21V5a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v16M3 21h12M4 10h10M14 8l4 3v7a1.5 1.5 0 0 0 3 0v-9l-3-3", width = 2.2f)
    val Moon = icon("moon", "M30 8a14 14 0 1 0 10 22A12 12 0 0 1 30 8z", "M38 9v6M35 12h6", width = 2.6f, size = 48f)
    val Sun = icon("sun", circle(24f, 24f, 9f), "M24 4v5M24 39v5M4 24h5M39 24h5M9.9 9.9l3.5 3.5M34.6 34.6l3.5 3.5M9.9 38.1l3.5-3.5M34.6 13.4l3.5-3.5",
        width = 2.6f, size = 48f)
    val Cloud = icon("cloud", "M14 36h20a8 8 0 0 0 0-16 11 11 0 0 0-21-2A9 9 0 0 0 14 36z", width = 2.6f, size = 48f)
    val Rain = icon("rain", "M14 30h20a8 8 0 0 0 0-16 11 11 0 0 0-21-2A9 9 0 0 0 14 30z", "M17 36l-2 5M25 36l-2 5M33 36l-2 5", width = 2.6f, size = 48f)
    val Storm = icon("storm", "M14 30h20a8 8 0 0 0 0-16 11 11 0 0 0-21-2A9 9 0 0 0 14 30z", "M25 32l-4 7h6l-4 7", width = 2.6f, size = 48f)
    val Fog = icon("fog", "M8 18h32M6 26h36M10 34h28", width = 2.6f, size = 48f)
    val Snow = icon("snow", "M24 6v36M8.4 15l31.2 18M8.4 33l31.2-18", width = 2.6f, size = 48f)
}
