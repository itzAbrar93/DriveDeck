package com.drivedeck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.*

/**
 * What the head unit exposes: notification access, Bluetooth adapter state and every
 * active media session with its advertised controls. Track titles are not shown.
 */
@Composable
fun DiagnosticsScreen() {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val access by MediaRepo.hasAccess.collectAsState()
    val bt by BluetoothRepo.status.collectAsState()
    val sessions by MediaRepo.sessions.collectAsState()
    val viz by VisualizerRepo.supported.collectAsState()
    val yes = stringResource(R.string.yes); val no = stringResource(R.string.no)

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Section(stringResource(R.string.diagnostics)) {
                KV(stringResource(R.string.diag_access), if (access) yes else no)
                KV(stringResource(R.string.diag_adapter), when {
                    !bt.supported -> stringResource(R.string.bt_unavailable)
                    !bt.permission -> stringResource(R.string.bt_allow)
                    bt.enabled -> stringResource(R.string.bt_on_state) else -> stringResource(R.string.bt_off)
                })
                KV(stringResource(R.string.diag_device), if (bt.device != null) yes else no)
                KV(stringResource(R.string.w_visualizer), when (viz) { true -> yes; false -> stringResource(R.string.visualizer_unsupported); null -> "—" })
                KV(stringResource(R.string.bt_app), AppSettings.btAppPackage ?: stringResource(R.string.not_set))
                Spacer(Modifier.height(10.dp))
                Chip(Icons.Filled.Refresh, stringResource(R.string.diag_refresh), {
                    MediaRepo.refresh(ctx); BluetoothRepo.refresh(ctx)
                })
                Text(stringResource(R.string.diag_note), color = c.textFaint, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item { SectionLabel(stringResource(R.string.diag_sessions)) }
        if (sessions.isEmpty()) item { Text(stringResource(R.string.diag_none), color = c.textDim, fontSize = 16.sp) }
        items(sessions, key = { it.packageName + it.state }) { s ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (s.selected) c.cardHi else c.card).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.appName, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (s.selected) Text(stringResource(R.string.diag_selected), color = c.accent, fontSize = 14.sp)
                }
                Text(s.packageName, color = c.textFaint, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(6.dp))
                KV(stringResource(R.string.diag_state), s.state)
                KV(stringResource(R.string.diag_bt_player), if (s.isBluetooth) yes else no)
                KV(stringResource(R.string.diag_metadata), if (s.hasMetadata) yes else no)
                val caps = s.caps
                KV(stringResource(R.string.diag_controls), if (caps == null) "—" else listOfNotNull(
                    stringResource(R.string.cap_play).takeIf { caps.playPause },
                    stringResource(R.string.cap_prev).takeIf { caps.previous },
                    stringResource(R.string.cap_next).takeIf { caps.next },
                    stringResource(R.string.cap_seek).takeIf { caps.seek },
                ).joinToString(" · ").ifEmpty { "—" })
            }
        }
    }
}

@Composable
private fun KV(k: String, v: String) {
    val c = Sulley.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, color = c.textDim, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(v, color = c.text, fontSize = 15.sp)
    }
}
