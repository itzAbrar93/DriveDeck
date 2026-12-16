package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.ui.DeckCard
import com.drivedeck.app.ui.Sulley
import com.drivedeck.app.ui.pressable

/** Google search on top, then Home / Work / Fuel / Waze-or-Food shortcuts into Google Maps. */
@Composable
fun NavigationWidget(modifier: Modifier, onOpenSettings: () -> Unit, withSearch: Boolean = true) {
    val ctx = LocalContext.current
    val hasWaze = remember { Launchers.isInstalled(ctx, Launchers.WAZE) }
    val fuelQ = stringResource(R.string.q_fuel)
    val foodQ = stringResource(R.string.q_food)
    fun goTo(addr: String) {
        if (addr.isBlank()) { Launchers.toast(ctx, R.string.nav_set_address); onOpenSettings() } else Launchers.navigate(ctx, addr)
    }
    DeckCard(modifier, padding = 14.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            if (withSearch) GoogleWidget(Modifier.fillMaxWidth(), height = 56.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(Icons.Filled.Home, stringResource(R.string.nav_go_home)) { goTo(AppSettings.homeAddress) }
                QuickTile(Icons.Filled.Work, stringResource(R.string.nav_go_work)) { goTo(AppSettings.workAddress) }
                QuickTile(Icons.Filled.LocalGasStation, stringResource(R.string.nav_fuel)) { Launchers.searchNearby(ctx, fuelQ) }
                if (hasWaze) QuickTile(Icons.Filled.Navigation, stringResource(R.string.nav_waze)) { Launchers.openWaze(ctx) }
                else QuickTile(Icons.Filled.Restaurant, stringResource(R.string.nav_food)) { Launchers.searchNearby(ctx, foodQ) }
            }
        }
    }
}

@Composable
private fun RowScope.QuickTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = Sulley.colors
    Column(
        Modifier.weight(1f).heightIn(min = 64.dp).pressable(onClick = onClick).clip(RoundedCornerShape(18.dp)).background(c.cardHi)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = c.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
