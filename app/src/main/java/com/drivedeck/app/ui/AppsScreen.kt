package com.drivedeck.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.AppsRepo
import androidx.compose.material.icons.filled.PushPin
import com.drivedeck.app.data.Launchers

@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val moving = isMoving()
    val apps by AppsRepo.apps.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { AppsRepo.load(ctx) }
    val shown = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(30.dp)).background(c.card)
                .border(1.dp, c.stroke, RoundedCornerShape(30.dp)).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = c.accent)
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                query, { query = it }, singleLine = true, enabled = !moving,
                textStyle = TextStyle(color = c.text, fontSize = 18.sp, fontFamily = Fonts.Ui),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text(stringResource(R.string.apps_search), color = c.textFaint, fontSize = 18.sp)
                    inner()
                },
            )
        }
        Spacer(Modifier.height(14.dp))
        LazyVerticalGrid(
            GridCells.Adaptive(118.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shown, key = { it.component.flattenToString() }) { app ->
                val key = app.component.flattenToString()
                val docked = AppSettings.isDocked(key)
                androidx.compose.foundation.layout.Box {
                    Column(
                        Modifier.pressable(onLongClick = {
                            when {
                                docked -> { AppSettings.toggleDock(key); Launchers.toast(ctx, R.string.dock_removed) }
                                AppSettings.toggleDock(key) -> Launchers.toast(ctx, R.string.dock_added)
                                else -> Launchers.toast(ctx, R.string.dock_full)
                            }
                        }) { Launchers.openApp(ctx, app.component) }.clip(RoundedCornerShape(22.dp))
                            .background(c.card).padding(vertical = 16.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(app.icon, null, Modifier.size(60.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(app.label, color = c.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    if (docked) Icon(Icons.Filled.PushPin, null, tint = c.accent,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(18.dp))
                }
            }
        }
    }
}
