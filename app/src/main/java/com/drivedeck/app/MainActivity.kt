package com.drivedeck.app

import android.Manifest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.Launchers
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.data.MediaRepo
import com.drivedeck.app.data.WeatherRepo
import com.drivedeck.app.ui.AppsScreen
import com.drivedeck.app.ui.C
import com.drivedeck.app.ui.DriveDeckTheme
import com.drivedeck.app.ui.HomeScreen
import com.drivedeck.app.ui.SettingsScreen
import com.drivedeck.app.ui.pressable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

enum class Screen { HOME, APPS, SETTINGS }

class MainActivity : AppCompatActivity() {

    private var screen by mutableStateOf(Screen.HOME)

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { if (LocationRepo.hasPermission(this)) LocationRepo.start(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
        savedInstanceState?.getString("screen")?.let { screen = Screen.valueOf(it) }

        if (!LocationRepo.hasPermission(this)) requestLocation()

        startSpeedAlerts()
        lifecycleScope.launch {
            while (true) {
                WeatherRepo.refresh(AppSettings.lastLat, AppSettings.lastLng)
                delay(5 * 60_000)
            }
        }

        setContent { DriveDeckTheme { Root() } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("screen", screen.name)
    }

    override fun onResume() {
        super.onResume()
        MediaRepo.refresh(this)
        LocationRepo.start(this)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // Pressing the HOME key while we are the launcher returns to the dashboard.
        screen = Screen.HOME
    }

    private fun requestLocation() = locationPermission.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    )

    /** Beeps once when crossing the speed limit, then every 15 s while still over. */
    private fun startSpeedAlerts() {
        val tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 90) } catch (_: Exception) { null }
        lifecycleScope.launch {
            var lastBeep = 0L
            var over = false
            LocationRepo.speedKmh.collect { s ->
                val limit = AppSettings.speedLimit
                if (s == null || !AppSettings.speedAlertOn) { over = false; return@collect }
                val now = System.currentTimeMillis()
                if (s > limit) {
                    if (!over || now - lastBeep > 15_000) {
                        tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
                        lastBeep = now
                    }
                    over = true
                } else if (s < limit - 3) over = false
            }
        }
    }

    @Composable
    private fun Root() {
        val ctx = LocalContext.current
        val now by produceState(LocalDateTime.now()) {
            while (true) {
                value = LocalDateTime.now()
                delay(1000L - System.currentTimeMillis() % 1000L)
            }
        }
        BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }
        // Weather follows the car once we have a real position.
        LaunchedEffect(AppSettings.lastLat, AppSettings.lastLng) {
            WeatherRepo.refresh(AppSettings.lastLat, AppSettings.lastLng, force = true)
        }

        Row(
            Modifier.fillMaxSize().background(C.Bg).windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp)
        ) {
            Dock(
                current = screen,
                onSelect = { screen = it },
                onMaps = { Launchers.openMaps(ctx) },
                onPhone = { Launchers.openDialer(ctx) },
                onBluetooth = { Launchers.openBluetooth(ctx) },
            )
            Spacer(Modifier.width(14.dp))
            AnimatedContent(
                screen,
                transitionSpec = { (fadeIn(tween(250)) + scaleIn(tween(250), initialScale = 0.97f)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "screen",
            ) { s ->
                when (s) {
                    Screen.HOME -> HomeScreen(now, onOpenSettings = { screen = Screen.SETTINGS })
                    Screen.APPS -> AppsScreen()
                    Screen.SETTINGS -> SettingsScreen(onRequestLocation = ::requestLocation)
                }
            }
        }
    }
}

@Composable
private fun Dock(
    current: Screen,
    onSelect: (Screen) -> Unit,
    onMaps: () -> Unit,
    onPhone: () -> Unit,
    onBluetooth: () -> Unit,
) {
    Column(
        Modifier.width(84.dp).fillMaxHeight().clip(RoundedCornerShape(26.dp)).background(C.Card).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        DockItem(Icons.Filled.Home, stringResource(R.string.nav_home), current == Screen.HOME) { onSelect(Screen.HOME) }
        DockItem(Icons.Filled.Map, stringResource(R.string.nav_maps), false, onMaps)
        DockItem(Icons.Filled.Phone, stringResource(R.string.nav_phone), false, onPhone)
        DockItem(Icons.Filled.Bluetooth, stringResource(R.string.nav_bluetooth), false, onBluetooth)
        DockItem(Icons.Filled.Apps, stringResource(R.string.nav_apps), current == Screen.APPS) { onSelect(Screen.APPS) }
        DockItem(Icons.Filled.Settings, stringResource(R.string.nav_settings), current == Screen.SETTINGS) { onSelect(Screen.SETTINGS) }
    }
}

@Composable
private fun DockItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.pressable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(54.dp, 40.dp).clip(RoundedCornerShape(14.dp))
                .background(if (selected) C.Accent.copy(alpha = 0.18f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, tint = if (selected) C.Accent else C.TextDim, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(label, color = if (selected) C.Accent else C.TextFaint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
