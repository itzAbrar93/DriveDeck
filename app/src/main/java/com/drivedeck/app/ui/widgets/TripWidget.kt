package com.drivedeck.app.ui.widgets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.ui.DeckCard
import com.drivedeck.app.ui.Fonts
import com.drivedeck.app.ui.Sulley
import com.drivedeck.app.ui.pressable
import java.util.Locale

/** Distance, moving time and average speed since the trip was reset (long-press resets). */
@Composable
fun TripWidget(modifier: Modifier) {
    val c = Sulley.colors
    val t by LocationRepo.trip.collectAsState()
    val mins = t.movingMs / 60_000
    DeckCard(modifier.pressable(onLongClick = LocationRepo::resetTrip) {}, padding = 16.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Route, null, tint = c.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.trip_title), color = c.textDim, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(String.format(Locale.US, "%.1f", t.distanceM / 1000), color = c.text, fontFamily = Fonts.Ui,
                    fontWeight = FontWeight.SemiBold, fontSize = 38.sp, lineHeight = 38.sp)
                Text(" " + stringResource(R.string.km), color = c.textDim, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
            }
            Text(
                "${mins / 60}:${String.format(Locale.US, "%02d", mins % 60)}  ·  " +
                    (t.avgKmh?.let { "${Math.round(it)} " + stringResource(R.string.speed_unit) } ?: "--"),
                color = c.textFaint, fontSize = 14.sp,
            )
        }
    }
}
