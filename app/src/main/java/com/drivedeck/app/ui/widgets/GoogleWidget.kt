package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.ui.RoundButton
import com.drivedeck.app.ui.Sulley
import com.drivedeck.app.ui.pressable

/**
 * Google search bar + voice search (+ optional Maps button). When Google is hidden
 * in Sulley Studio the bar becomes a Google Maps destination search.
 */
@Composable
fun GoogleWidget(modifier: Modifier = Modifier, height: Dp = 60.dp, showMaps: Boolean = true) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val google = AppSettings.showGoogle
    val shape = RoundedCornerShape(height / 2)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(height).pressable { if (google) Launchers.googleSearch(ctx) else Launchers.mapsSearch(ctx) }
                .clip(shape).background(c.card).border(1.dp, c.stroke, shape).padding(start = 20.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = c.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Text(stringResource(if (google) R.string.google_search else R.string.nav_search), color = c.textDim, fontSize = 19.sp,
                maxLines = 1, modifier = Modifier.weight(1f))
            if (google) RoundButton(Icons.Filled.Mic, height - 12.dp, { Launchers.voiceSearch(ctx) }, bg = c.cardHi, tint = c.accent,
                contentDescription = stringResource(R.string.voice_search))
        }
        if (showMaps) {
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Filled.Map, height, { Launchers.openMaps(ctx) }, bg = c.metallic, tint = c.text,
                shape = RoundedCornerShape(20.dp), contentDescription = stringResource(R.string.nav_maps))
        }
    }
}
