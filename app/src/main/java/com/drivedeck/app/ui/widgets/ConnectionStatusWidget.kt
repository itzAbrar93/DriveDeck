package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.BluetoothRepo
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.ui.Sulley
import com.drivedeck.app.ui.pressable

/** Bluetooth state as reported by the system. Tap: settings, or the permission prompt. */
@Composable
fun ConnectionStatusWidget(onRequestPermission: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val ctx = LocalContext.current
    val s by BluetoothRepo.status.collectAsState()
    val c = Sulley.colors
    val (icon, tint, label) = when {
        !s.supported -> Triple(Icons.Filled.BluetoothDisabled, c.textFaint, stringResource(R.string.bt_unavailable))
        !s.permission -> Triple(Icons.Filled.Bluetooth, c.warn, stringResource(R.string.bt_allow))
        !s.enabled -> Triple(Icons.Filled.BluetoothDisabled, c.textFaint, stringResource(R.string.bt_off))
        s.device != null -> Triple(Icons.Filled.BluetoothConnected, c.accent, s.device!!)
        else -> Triple(Icons.Filled.Bluetooth, c.textDim, stringResource(R.string.bt_on))
    }
    Row(
        modifier.height(56.dp).pressable { if (!s.permission) onRequestPermission() else Launchers.openBluetooth(ctx) }
            .clip(RoundedCornerShape(20.dp)).background(c.card).border(1.dp, c.stroke, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        if (!compact) {
            Spacer(Modifier.width(8.dp))
            Text(label, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 170.dp))
        }
    }
}
