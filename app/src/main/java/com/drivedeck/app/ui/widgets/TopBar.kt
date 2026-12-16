package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.DashboardActions
import com.drivedeck.app.ui.Fonts
import com.drivedeck.app.ui.Sulley
import com.drivedeck.app.ui.TouchTarget
import com.drivedeck.app.ui.isCompactHeight
import com.drivedeck.app.ui.pressable
import java.time.LocalDateTime

/** "sulley." in a cyan gradient, the full stop in the accent colour. Arabic shows "شلبي.". */
@Composable
fun SulleyWordmark(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val c = Sulley.colors
    val fs = (size.value * 0.82f).sp
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            stringResource(R.string.wordmark),
            style = if (c.gradients) TextStyle(brush = Brush.linearGradient(listOf(c.accent, c.text)), fontFamily = Fonts.Ui,
                fontWeight = FontWeight.Bold, fontSize = fs, letterSpacing = (-1).sp)
            else TextStyle(color = c.accent, fontFamily = Fonts.Ui, fontWeight = FontWeight.Bold, fontSize = fs, letterSpacing = (-1).sp),
            maxLines = 1,
        )
        Text(".", color = c.accent, fontFamily = Fonts.Ui, fontWeight = FontWeight.Bold, fontSize = fs)
    }
}

/** Wordmark · Google search · Bluetooth, network, quick controls and time. */
@Composable
fun TopBar(now: LocalDateTime, actions: DashboardActions, modifier: Modifier = Modifier) {
    val compact = isCompactHeight()
    Row(modifier.fillMaxWidth().height(if (compact) 52.dp else 64.dp), verticalAlignment = Alignment.CenterVertically) {
        SulleyWordmark(size = if (compact) 36.dp else 44.dp)
        Box(Modifier.weight(1f).padding(horizontal = if (compact) 16.dp else 28.dp), contentAlignment = Alignment.Center) {
            if (AppSettings.showGoogle) GoogleWidget(Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                height = if (compact) 48.dp else 58.dp, showMaps = false)
        }
        StatusCluster(now, actions)
    }
}

/** Bluetooth and network as the system reports them, quick controls, and the time. */
@Composable
fun StatusCluster(now: LocalDateTime, actions: DashboardActions, showTime: Boolean = true) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val bt by BluetoothRepo.status.collectAsState()
    val net by NetworkRepo.kind.collectAsState()
    Row(verticalAlignment = Alignment.CenterVertically) {
        val (btIcon, btTint) = when {
            !bt.supported || (bt.permission && !bt.enabled) -> Icons.Filled.BluetoothDisabled to c.textFaint
            bt.device != null -> Icons.Filled.BluetoothConnected to c.accent
            bt.permission -> Icons.Filled.Bluetooth to c.accent
            else -> Icons.Filled.Bluetooth to c.warn
        }
        StatusIcon(btIcon, btTint, bt.device ?: stringResource(R.string.nav_bluetooth)) {
            if (!bt.permission) actions.requestBluetooth() else Launchers.openBluetooth(ctx)
        }
        val (netIcon, netLabel) = when (net) {
            NetKind.WIFI -> Icons.Filled.Wifi to R.string.net_wifi
            NetKind.CELLULAR -> Icons.Filled.SignalCellularAlt to R.string.net_cell
            NetKind.OTHER -> Icons.Filled.Language to R.string.net_status
            NetKind.NONE -> Icons.Filled.WifiOff to R.string.net_none
        }
        StatusIcon(netIcon, if (net == NetKind.NONE) c.textFaint else c.text, stringResource(netLabel)) { Launchers.openWifi(ctx) }
        StatusIcon(Icons.Filled.Tune, c.text, stringResource(R.string.nav_controls), actions.openControls)
        if (showTime) {
            Spacer(Modifier.width(10.dp))
            Text(formatTimeOneLine(now, AppSettings.use24h, currentLocale()), color = c.text,
                fontSize = if (isCompactHeight()) 21.sp else 26.sp,
                fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, label: String, onClick: () -> Unit) {
    Box(Modifier.size(TouchTarget).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(30.dp))
    }
}
