package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.Image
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
 * Google search pill + voice search (+ optional Maps button). The leading icon is the
 * installed Google app's own icon; without the app it is a plain search glyph and the
 * search falls back to the browser. When Google is hidden in Sulley Studio the pill
 * becomes a Google Maps destination search.
 */
@Composable
fun GoogleWidget(modifier: Modifier = Modifier, height: Dp = 60.dp, showMaps: Boolean = true) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val google = AppSettings.showGoogle
    val shape = RoundedCornerShape(height / 2)
    val googleIcon = rememberAppIcon(Launchers.GOOGLE)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(height).pressable { if (google) Launchers.googleSearch(ctx) else Launchers.mapsSearch(ctx) }
                .clip(shape).background(c.glassBrush).border(1.dp, c.edgeBrush, shape).padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (google && googleIcon != null) Image(googleIcon, null, Modifier.size(32.dp))
            else Icon(Icons.Filled.Search, null, tint = c.accent, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(16.dp))
            Text(stringResource(if (google) R.string.google_search_hint else R.string.nav_search), color = c.textDim, fontSize = 20.sp,
                maxLines = 1, modifier = Modifier.weight(1f))
            if (google) RoundButton(Icons.Filled.Mic, height - 8.dp, { Launchers.voiceSearch(ctx) }, bg = c.card.copy(alpha = 0f),
                tint = c.text, contentDescription = stringResource(R.string.voice_search))
        }
        if (showMaps) {
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Filled.Map, height, { Launchers.openMaps(ctx) }, bg = c.metallic, tint = c.text,
                shape = RoundedCornerShape(20.dp), contentDescription = stringResource(R.string.nav_maps))
        }
    }
}
