package com.drivedeck.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.*
import com.drivedeck.app.ui.widgets.DockTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : AppCompatActivity() {

    private var screen by mutableStateOf(Screen.HOME)
    private var controlsOpen by mutableStateOf(false)
    private var tone: ToneGenerator? = null

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        LocationRepo.start(this)
        BluetoothRepo.refresh(this)
        startVisualizerIfWanted()
    }

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) {}
            AppSettings.updateBackground(BackgroundStyle.IMAGE, uri.toString())
        }
    }

    /** Reload the drawer/dock when apps are installed or removed. */
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) { lifecycleScope.launch { AppsRepo.load(ctx) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
        savedInstanceState?.getString("screen")?.let { runCatching { screen = Screen.valueOf(it) } }

        askFirstLaunchPermissions()
        tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 90) } catch (_: Exception) { null }
        startSpeedAlerts()
        ContextCompat.registerReceiver(this, packageReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addDataScheme("package")
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        lifecycleScope.launch { AppsRepo.load(this@MainActivity) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    WeatherRepo.refresh(AppSettings.lastLat, AppSettings.lastLng)
                    delay(5 * 60_000)
                }
            }
        }
        if (AppSettings.updateCheck) lifecycleScope.launch {
            UpdateRepo.check(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
        }

        setContent {
            SulleyTheme {
                // Sunlight runs this window at full brightness; leaving it hands control back.
                val sunlight = ThemeState.activeTheme() == ThemeId.SUNLIGHT
                androidx.compose.runtime.LaunchedEffect(sunlight) { applySunBrightness(sunlight) }
                Root()
            }
        }
    }

    private var sunBrightness = false

    private fun applySunBrightness(on: Boolean) {
        if (on == sunBrightness) return
        sunBrightness = on
        window.attributes = window.attributes.apply { screenBrightness = if (on) 1f else -1f }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("screen", screen.name)
    }

    override fun onStart() {
        super.onStart()
        LocationRepo.start(this)
        BluetoothRepo.start(this)
        NetworkRepo.start(this)
        startVisualizerIfWanted()
    }

    override fun onResume() {
        super.onResume()
        MediaRepo.refresh(this)
        BluetoothRepo.refresh(this)
    }

    override fun onStop() {
        super.onStop()
        // Not visible: release GPS and the audio visualizer.
        LocationRepo.stop()
        VisualizerRepo.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        tone?.release(); tone = null
        try { unregisterReceiver(packageReceiver) } catch (_: Exception) {}
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // HOME key while Sulley is the launcher: back to the dashboard.
        screen = Screen.HOME
        controlsOpen = false
    }

    private fun askFirstLaunchPermissions() {
        val prefs = getSharedPreferences(AppSettings.PREFS, MODE_PRIVATE)
        if (prefs.getBoolean("permsAsked", false)) return
        prefs.edit().putBoolean("permsAsked", true).apply()
        val wanted = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION); add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (AppSettings.showVisualizer) add(Manifest.permission.RECORD_AUDIO)
        }
        permissions.launch(wanted.toTypedArray())
    }

    private fun requestLocation() = permissions.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))

    private fun requestBluetooth() {
        if (Build.VERSION.SDK_INT >= 31 && !BluetoothRepo.hasPermission(this))
            permissions.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
        else Launchers.openBluetooth(this)
    }

    private fun requestVisualizer() = permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO))

    private fun startVisualizerIfWanted() {
        if (AppSettings.showVisualizer && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) VisualizerRepo.start(this)
        else VisualizerRepo.stop()
    }

    /** Beeps once when crossing the limit, then every 15 s while still over. Only while visible. */
    private fun startSpeedAlerts() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var lastBeep = 0L
                var over = false
                LocationRepo.speedKmh.collect { s ->
                    val limit = AppSettings.speedLimit
                    if (s == null || !AppSettings.speedAlertOn) { over = false; return@collect }
                    val now = System.currentTimeMillis()
                    if (s > limit) {
                        if (!over || now - lastBeep > 15_000) { tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 400); lastBeep = now }
                        over = true
                    } else if (s < limit - 3) over = false
                }
            }
        }
    }

    private fun navigate(t: DockTarget) {
        screen = when (t) {
            DockTarget.HOME -> Screen.HOME
            DockTarget.APPS -> Screen.APPS
            DockTarget.STUDIO -> Screen.STUDIO
            DockTarget.SETTINGS -> Screen.SETTINGS
        }
    }

    @Composable
    private fun Root() {
        // Minute-aligned ticker: nothing on screen shows seconds.
        val now by produceState(LocalDateTime.now().withSecond(0).withNano(0)) {
            while (true) {
                delay(60_000L - System.currentTimeMillis() % 60_000L)
                value = LocalDateTime.now().withSecond(0).withNano(0)
            }
        }
        LaunchedEffect(now, AppSettings.lastLat, AppSettings.lastLng) {
            ThemeState.sunDown = DayNight.isNight(now, AppSettings.lastLat, AppSettings.lastLng)
        }
        val ctx = LocalContext.current
        val locale = LocalConfiguration.current.locales[0]
        LaunchedEffect(AppSettings.lastLat, AppSettings.lastLng) {
            WeatherRepo.refresh(AppSettings.lastLat, AppSettings.lastLng, force = true)
        }
        LaunchedEffect(AppSettings.lastLat, AppSettings.lastLng, locale) {
            PlaceRepo.refresh(ctx, AppSettings.lastLat, AppSettings.lastLng, locale)
        }
        LaunchedEffect(AppSettings.showVisualizer) { startVisualizerIfWanted() }
        BackHandler(enabled = controlsOpen || screen != Screen.HOME) {
            when {
                controlsOpen -> controlsOpen = false
                screen == Screen.DIAGNOSTICS -> screen = Screen.SETTINGS
                else -> screen = Screen.HOME
            }
        }

        val theme = ThemeState.activeTheme()
        val dash = DashboardActions(openSettings = { screen = Screen.SETTINGS }, requestBluetooth = ::requestBluetooth,
            openControls = { controlsOpen = true }, openStudio = { screen = Screen.STUDIO })
        Box(Modifier.fillMaxSize()) {
            LauncherFrame(screen, now, theme, dash, onNavigate = ::navigate, onControls = { controlsOpen = true }) {
                AnimatedContent(
                    screen,
                    transitionSpec = { (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.98f)) togetherWith fadeOut(tween(120)) },
                    label = "screen",
                ) { s ->
                    when (s) {
                        Screen.HOME -> Box(Modifier.fillMaxSize())
                        Screen.APPS -> AppsScreen(now)
                        Screen.STUDIO -> StudioScreen(now, onPickBackgroundImage = { pickImage.launch(arrayOf("image/*")) })
                        Screen.SETTINGS -> SettingsScreen(SettingsActions(
                            requestLocation = ::requestLocation, requestBluetooth = ::requestBluetooth,
                            requestVisualizer = ::requestVisualizer, openDiagnostics = { screen = Screen.DIAGNOSTICS },
                            openStudio = { screen = Screen.STUDIO },
                        ))
                        Screen.DIAGNOSTICS -> DiagnosticsScreen()
                    }
                }
            }
            AnimatedVisibility(controlsOpen, enter = fadeIn(), exit = fadeOut()) {
                QuickControls(onDismiss = { controlsOpen = false })
            }
        }
    }
}
