package com.drivedeck.app.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.drivedeck.app.BuildConfig
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.data.MediaRepo
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(onRequestLocation: () -> Unit) {
    val ctx = LocalContext.current
    val lang = LocalConfiguration.current.locales[0]?.language ?: "en"
    val mediaAccess by MediaRepo.hasAccess.collectAsState()
    val loc by LocationRepo.location.collectAsState()
    val locGranted = loc != null || LocationRepo.hasPermission(ctx)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {

        item {
            Section(stringResource(R.string.set_language)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Segment(stringResource(R.string.english), lang != "ar") {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                    }
                    Segment(stringResource(R.string.arabic), lang == "ar") {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
                    }
                }
            }
        }

        item {
            Section(stringResource(R.string.set_display)) {
                SwitchRow(stringResource(R.string.set_24h), AppSettings.use24h, AppSettings::updateUse24h)
            }
        }

        item {
            Section(stringResource(R.string.set_places)) {
                AddressField(stringResource(R.string.set_home_addr), AppSettings.homeAddress, AppSettings::updateHome)
                Spacer(Modifier.height(10.dp))
                AddressField(stringResource(R.string.set_work_addr), AppSettings.workAddress, AppSettings::updateWork)
            }
        }

        item {
            Section(stringResource(R.string.set_speed_alert)) {
                SwitchRow(stringResource(R.string.set_speed_alert_on), AppSettings.speedAlertOn, AppSettings::updateSpeedAlert)
                Text(stringResource(R.string.set_speed_limit_fmt, AppSettings.speedLimit.toString()), color = C.Text, fontSize = 16.sp,
                    modifier = Modifier.padding(top = 8.dp))
                Slider(
                    value = AppSettings.speedLimit.toFloat(),
                    onValueChange = { AppSettings.updateSpeedLimit((it / 10f).roundToInt() * 10) },
                    valueRange = 40f..180f, steps = 13,
                    colors = SliderDefaults.colors(thumbColor = C.Accent, activeTrackColor = C.Accent, inactiveTrackColor = C.Stroke),
                )
            }
        }

        item {
            Section(stringResource(R.string.set_permissions)) {
                PermRow(stringResource(R.string.set_perm_media), mediaAccess) { Launchers.openNotificationAccess(ctx) }
                PermRow(stringResource(R.string.set_perm_location), locGranted) {
                    if (LocationRepo.hasPermission(ctx)) Launchers.openAppDetails(ctx) else onRequestLocation()
                }
                PermRow(stringResource(R.string.set_default_home), null) { Launchers.openHomeSettings(ctx) }
            }
        }

        item {
            Section(stringResource(R.string.set_about)) {
                Text("DriveDeck · " + stringResource(R.string.set_version_fmt, BuildConfig.VERSION_NAME), color = C.TextDim, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(C.Card).border(1.dp, C.Stroke, CardShape).padding(20.dp)
    ) {
        SectionLabel(title)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun Segment(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.pressable(onClick = onClick).clip(shape)
            .background(if (selected) C.Accent else C.CardHi)
            .padding(horizontal = 28.dp, vertical = 12.dp),
    ) {
        Text(label, color = if (selected) C.Bg else C.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().pressable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.Text, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.Accent, checkedThumbColor = C.Bg))
    }
}

@Composable
private fun AddressField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, placeholder = { Text(stringResource(R.string.set_addr_hint)) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = C.Accent, unfocusedBorderColor = C.Stroke, focusedLabelColor = C.Accent,
            cursorColor = C.Accent,
        ),
    )
}

/** granted = null means "action only" (no status). */
@Composable
private fun PermRow(label: String, granted: Boolean?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.Text, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (granted == true) {
            Icon(Icons.Filled.CheckCircle, null, tint = C.Good, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.set_granted), color = C.Good, fontSize = 15.sp)
        } else {
            Segment(stringResource(if (granted == null) R.string.set_open else R.string.set_grant), false, onClick)
        }
    }
}
