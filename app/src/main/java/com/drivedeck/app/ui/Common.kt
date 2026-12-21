package com.drivedeck.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R
import com.drivedeck.app.data.AppEntry
import com.drivedeck.app.data.LocationRepo

/** Speed above which customisation is locked. */
const val PARKED_MAX_KMH = 8f

@Composable
fun isMoving(): Boolean {
    val s by LocationRepo.speedKmh.collectAsState()
    return (s ?: 0f) > PARKED_MAX_KMH
}

@Composable
fun ParkedOnlyNotice(modifier: Modifier = Modifier) {
    val c = Sulley.colors
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.Lock, null, tint = c.accent, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.locked_title), color = c.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.locked_body), color = c.textDim, fontSize = 17.sp, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 460.dp))
    }
}

/** App list dialog; single choice (with an optional "none" row) or multiple. */
@Composable
fun AppPickerDialog(
    title: String,
    apps: List<AppEntry>,
    isSelected: (AppEntry) -> Boolean,
    onToggle: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
    noneLabel: String? = null,
    noneSelected: Boolean = false,
    onNone: (() -> Unit)? = null,
) {
    val c = Sulley.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.ok)) } },
        containerColor = c.cardHi,
        title = { Text(title, color = c.text) },
        text = {
            LazyColumn(Modifier.heightIn(max = 380.dp).widthIn(min = 380.dp)) {
                if (noneLabel != null && onNone != null) item {
                    PickerRow(null, noneLabel, noneSelected, onNone)
                }
                items(apps, key = { it.component.flattenToString() }) { a ->
                    PickerRow(a, a.label, isSelected(a)) { onToggle(a) }
                }
            }
        },
    )
}

@Composable
private fun PickerRow(app: AppEntry?, label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Sulley.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = TouchTarget).pressable(onClick = onClick).clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.accent.copy(alpha = 0.12f) else c.cardHi).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app != null) Image(app.icon, null, Modifier.size(36.dp)) else Spacer(Modifier.size(36.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = c.text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
            tint = if (selected) c.accent else c.textFaint)
    }
}

fun themeName(id: ThemeId) = when (id) {
    ThemeId.SIGNATURE -> R.string.theme_signature
    ThemeId.MINIMAL -> R.string.theme_minimal
    ThemeId.MUSIC -> R.string.theme_music
    ThemeId.COCKPIT -> R.string.theme_cockpit
    ThemeId.MIDNIGHT -> R.string.theme_midnight
    ThemeId.SUNLIGHT -> R.string.theme_sunlight
}

fun themeDesc(id: ThemeId) = when (id) {
    ThemeId.SIGNATURE -> R.string.theme_signature_d
    ThemeId.MINIMAL -> R.string.theme_minimal_d
    ThemeId.MUSIC -> R.string.theme_music_d
    ThemeId.COCKPIT -> R.string.theme_cockpit_d
    ThemeId.MIDNIGHT -> R.string.theme_midnight_d
    ThemeId.SUNLIGHT -> R.string.theme_sunlight_d
}
