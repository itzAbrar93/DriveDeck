package com.drivedeck.app.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.drivedeck.app.BuildConfig
import com.drivedeck.app.R
import com.drivedeck.app.data.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class SettingsActions(
    val requestLocation: () -> Unit,
    val requestBluetooth: () -> Unit,
    val requestVisualizer: () -> Unit,
    val openDiagnostics: () -> Unit,
    val openStudio: () -> Unit,
)

@Composable
fun SettingsScreen(actions: SettingsActions) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val moving = isMoving()
    val lang = LocalConfiguration.current.locales[0]?.language ?: "en"
    val mediaAccess by MediaRepo.hasAccess.collectAsState()
    val bt by BluetoothRepo.status.collectAsState()
    val loc by LocationRepo.location.collectAsState()
    val locGranted = loc != null || LocationRepo.hasPermission(ctx)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Section(stringResource(R.string.studio_title)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.studio_desc), color = c.textDim, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Chip(Icons.Filled.Palette, stringResource(R.string.set_open), actions.openStudio)
                }
            }
        }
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
                Spacer(Modifier.height(8.dp))
                SwitchRow(stringResource(R.string.set_24h), AppSettings.use24h, onChange = AppSettings::updateUse24h)
            }
        }
        item {
            Section(stringResource(R.string.set_places)) {
                if (moving) Text(stringResource(R.string.locked_title), color = c.warn, fontSize = 15.sp)
                AddressField(stringResource(R.string.set_home_addr), AppSettings.homeAddress, !moving, AppSettings::updateHome)
                Spacer(Modifier.height(10.dp))
                AddressField(stringResource(R.string.set_work_addr), AppSettings.workAddress, !moving, AppSettings::updateWork)
            }
        }
        item { MusicSection(actions) }
        item {
            Section(stringResource(R.string.set_speed_alert)) {
                SwitchRow(stringResource(R.string.set_speed_alert_on), AppSettings.speedAlertOn, onChange = AppSettings::updateSpeedAlert)
                Text(stringResource(R.string.set_speed_limit_fmt, AppSettings.speedLimit.toString()), color = c.text, fontSize = 16.sp,
                    modifier = Modifier.padding(top = 8.dp))
                Slider(
                    value = AppSettings.speedLimit.toFloat(),
                    onValueChange = { AppSettings.updateSpeedLimit((it / 10f).roundToInt() * 10) },
                    valueRange = 40f..180f, steps = 13, enabled = !moving,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.stroke),
                )
            }
        }
        item {
            Section(stringResource(R.string.set_permissions)) {
                PermRow(stringResource(R.string.set_perm_media), mediaAccess) { Launchers.openNotificationAccess(ctx) }
                PermRow(stringResource(R.string.set_perm_location), locGranted) {
                    if (LocationRepo.hasPermission(ctx)) Launchers.openAppDetails(ctx) else actions.requestLocation()
                }
                PermRow(stringResource(R.string.perm_bt), bt.permission) { actions.requestBluetooth() }
                PermRow(stringResource(R.string.perm_visualizer), VisualizerRepo.hasPermission(ctx)) { actions.requestVisualizer() }
                PermRow(stringResource(R.string.perm_brightness), SystemControls.canWriteSystem(ctx)) { Launchers.openWriteSettings(ctx) }
                PermRow(stringResource(R.string.set_default_home), null) { Launchers.openHomeSettings(ctx) }
            }
        }
        item { UpdatesSection() }
        item { AboutSection() }
    }
}

@Composable
private fun MusicSection(actions: SettingsActions) {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val apps by AppsRepo.apps.collectAsState()
    val sessions by MediaRepo.sessions.collectAsState()
    var pickSource by remember { mutableStateOf(false) }
    var pickBt by remember { mutableStateOf(false) }
    fun labelOf(pkg: String?) = pkg?.let { p -> apps.firstOrNull { it.component.packageName == p }?.label ?: p }

    Section(stringResource(R.string.music_section)) {
        ValueRow(stringResource(R.string.media_source), labelOf(AppSettings.mediaSource) ?: stringResource(R.string.source_auto)) { pickSource = true }
        ValueRow(stringResource(R.string.bt_app), labelOf(AppSettings.btAppPackage) ?: stringResource(R.string.not_set)) { pickBt = true }
        ValueRow(stringResource(R.string.diagnostics), "") { actions.openDiagnostics() }
    }
    if (pickSource) {
        // Apps with a live session first, then every installed app.
        val sessionPkgs = sessions.map { it.packageName }.toSet()
        val list = apps.distinctBy { it.component.packageName }.sortedByDescending { it.component.packageName in sessionPkgs }
        AppPickerDialog(
            title = stringResource(R.string.media_source), apps = list,
            isSelected = { it.component.packageName == AppSettings.mediaSource },
            onToggle = { AppSettings.updateMediaSource(it.component.packageName); MediaRepo.reselect(); pickSource = false },
            onDismiss = { pickSource = false },
            noneLabel = stringResource(R.string.source_auto), noneSelected = AppSettings.mediaSource == null,
            onNone = { AppSettings.updateMediaSource(null); MediaRepo.reselect(); pickSource = false },
        )
    }
    if (pickBt) {
        val list = apps.distinctBy { it.component.packageName }
            .sortedByDescending { MediaPolicy.isBluetoothPlayer(it.component.packageName) }
        AppPickerDialog(
            title = stringResource(R.string.bt_app), apps = list,
            isSelected = { it.component.packageName == AppSettings.btAppPackage },
            onToggle = { AppSettings.updateBtApp(it.component.packageName); MediaRepo.reselect(); pickBt = false },
            onDismiss = { pickBt = false },
            noneLabel = stringResource(R.string.not_set), noneSelected = AppSettings.btAppPackage == null,
            onNone = { AppSettings.updateBtApp(null); pickBt = false },
        )
    }
}

@Composable
private fun UpdatesSection() {
    val ctx = LocalContext.current
    val c = Sulley.colors
    val scope = rememberCoroutineScope()
    val state by UpdateRepo.state.collectAsState()
    var confirm by remember { mutableStateOf<ReleaseInfo?>(null) }
    val installed = BuildConfig.VERSION_NAME
    val check = { scope.launch { UpdateRepo.check(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE) }; Unit }

    Section(stringResource(R.string.updates)) {
        SwitchRow(stringResource(R.string.update_auto), AppSettings.updateCheck, onChange = AppSettings::updateUpdateCheck)
        Text(stringResource(R.string.update_installed_fmt, "$installed (${BuildConfig.VERSION_CODE})"), color = c.textDim, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        when (val s = state) {
            UpdateState.Idle -> Chip(Icons.Filled.Refresh, stringResource(R.string.update_now), check)
            UpdateState.Checking -> Text(stringResource(R.string.update_checking), color = c.textDim)
            UpdateState.UpToDate -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.update_uptodate), color = c.good, modifier = Modifier.weight(1f))
                Chip(Icons.Filled.Refresh, stringResource(R.string.update_now), check)
            }
            is UpdateState.Available -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.update_available_fmt, "${s.release.versionName} (${s.release.build})"), color = c.accent,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Chip(Icons.Filled.Download, stringResource(R.string.update_download), { confirm = s.release })
            }
            is UpdateState.Downloading -> LinearProgressIndicator(progress = { s.progress }, color = c.accent, trackColor = c.stroke,
                modifier = Modifier.fillMaxWidth())
            is UpdateState.Downloaded -> Chip(Icons.Filled.InstallMobile, stringResource(R.string.update_install),
                { UpdateRepo.install(ctx, s.file) })
            is UpdateState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(when (s.reason) {
                    UpdateState.Reason.OFFLINE -> R.string.update_err_offline
                    UpdateState.Reason.NOT_REACHABLE -> R.string.update_err_unreachable
                    UpdateState.Reason.NO_APK -> R.string.update_err_noapk
                    UpdateState.Reason.DOWNLOAD -> R.string.update_err_download
                }), color = c.warn, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Chip(Icons.Filled.Refresh, stringResource(R.string.update_now), check)
            }
        }
    }
    confirm?.let { r ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = c.cardHi,
            title = { Text(stringResource(R.string.update_download), color = c.text) },
            text = { Text(stringResource(R.string.update_confirm_fmt, r.versionName, "%.1f MB".format(r.sizeBytes / 1_048_576.0)), color = c.textDim) },
            confirmButton = { TextButton({ confirm = null; scope.launch { UpdateRepo.download(ctx, r) } }) { Text(stringResource(R.string.update_download)) } },
            dismissButton = { TextButton({ confirm = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

@Composable
private fun AboutSection() {
    val c = Sulley.colors
    Section(stringResource(R.string.set_about)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SulleyMark(44.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(stringResource(R.string.app_name), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.tagline), color = c.accent, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.developer), color = c.textDim, fontSize = 15.sp)
        Text(stringResource(R.string.set_version_fmt, "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"), color = c.textDim, fontSize = 15.sp)
        Text(stringResource(R.string.fonts_licence), color = c.textFaint, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    val c = Sulley.colors
    Row(Modifier.fillMaxWidth().heightIn(min = TouchTarget).pressable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.text, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text(value, color = c.textDim, fontSize = 15.sp, maxLines = 1)
        Icon(Icons.Filled.ChevronRight, null, tint = c.textFaint)
    }
}

@Composable
private fun AddressField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    val c = Sulley.colors
    OutlinedTextField(
        value, onChange, label = { Text(label) }, placeholder = { Text(stringResource(R.string.set_addr_hint)) },
        singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.stroke, focusedLabelColor = c.accent, cursorColor = c.accent,
            focusedTextColor = c.text, unfocusedTextColor = c.text, unfocusedLabelColor = c.textDim,
        ),
    )
}

/** granted = null means "action only" (no status). */
@Composable
private fun PermRow(label: String, granted: Boolean?, onClick: () -> Unit) {
    val c = Sulley.colors
    Row(Modifier.fillMaxWidth().heightIn(min = TouchTarget), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.text, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (granted == true) {
            Icon(Icons.Filled.CheckCircle, null, tint = c.good, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.set_granted), color = c.good, fontSize = 15.sp)
        } else Segment(stringResource(if (granted == null) R.string.set_open else R.string.set_grant), false, onClick = onClick)
    }
}
