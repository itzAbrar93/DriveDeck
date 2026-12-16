package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.Weather
import com.drivedeck.app.data.WeatherRepo
import com.drivedeck.app.ui.Sulley

/** Current weather chip. Shows nothing until real data has been fetched (offline-safe). */
@Composable
fun WeatherWidget(modifier: Modifier = Modifier) {
    if (!AppSettings.showWeather) return
    val w by WeatherRepo.weather.collectAsState()
    val weather = w ?: return
    val c = Sulley.colors
    val (icon, label) = weatherInfo(weather)
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(20.dp)).background(c.card).border(1.dp, c.stroke, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.warn, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Text("${Math.round(weather.tempC)}°", color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(stringResource(label), color = c.textDim, fontSize = 13.sp, maxLines = 1)
            Text("↑${Math.round(weather.maxC)}°  ↓${Math.round(weather.minC)}°", color = c.textFaint, fontSize = 12.sp)
        }
    }
}

fun weatherInfo(w: Weather): Pair<ImageVector, Int> = when (w.code) {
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
