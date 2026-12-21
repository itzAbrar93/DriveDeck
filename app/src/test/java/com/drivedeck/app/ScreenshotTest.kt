package com.drivedeck.app

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.drivedeck.app.data.*
import com.drivedeck.app.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import kotlin.math.sin

/**
 * Renders the complete launcher (background, dashboard, dock) for every theme.
 * Uses SAMPLE data so layouts can be reviewed; the app itself never invents data.
 */
private const val L = "w1024dp-h600dp-land-mdpi"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private val now = LocalDateTime.of(2026, 12, 16, 1, 44)

    private fun gradient(a: Int, b: Int, size: Int = 160) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), a, b, Shader.TileMode.CLAMP) })
    }

    @Before fun sampleData() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(AppSettings.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        // Madinah, local time: the scene in the design.
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Riyadh"))
        AppSettings.init(ctx)
        AppSettings.updateLocation(24.4672, 39.6111)
        PlaceRepo._city.value = "Madinah"
        AppsQuery.text = ""
        ThemeState.sunDown = false
        MediaRepo._hasAccess.value = true
        MediaRepo._nowPlaying.value = NowPlaying(
            "Blinding Lights", "The Weeknd", "After Hours", gradient(0xFF9868CF.toInt(), 0xFF56C7ED.toInt(), 300), true,
            95_000, SystemClock.elapsedRealtime(), 1f, 200_000, "Bluetooth Audio", "com.android.bluetooth",
            MediaCaps(playPause = true, next = true, previous = true, seek = true), true,
        )
        WeatherRepo._weather.value = Weather(18.0, 0, 24.0, 12.0, false)
        LocationRepo._speedKmh.value = 0f
        BluetoothRepo._status.value = BtStatus(supported = true, enabled = true, device = "Abrar's iPhone", permission = true)
        VisualizerRepo._levels.value = FloatArray(VisualizerRepo.BANDS) { i -> (0.25f + 0.7f * kotlin.math.abs(sin(i * 0.55f))) * (1f - i / 40f) }
        val samples = listOf(
            Triple("Google Maps", "com.google.android.apps.maps", AppCategory.DRIVING) to 0xFF34A853,
            Triple("Spotify", "com.spotify.music", AppCategory.MEDIA) to 0xFF1DB954,
            Triple("Phone", "com.android.dialer", AppCategory.CALLS) to 0xFF8FA98A,
            Triple("WhatsApp", "com.whatsapp", AppCategory.CALLS) to 0xFF25D366,
            Triple("Quran", "com.quran.labs.androidquran", AppCategory.DAILY) to 0xFF3A4A35,
            Triple("FM Radio", "com.android.fmradio", AppCategory.MEDIA) to 0xFF5A2E20,
            Triple("Dashcam", "com.example.dashcam", AppCategory.DRIVING) to 0xFF2E2822,
            Triple("YouTube Music", "com.google.android.apps.youtube.music", AppCategory.MEDIA) to 0xFFE0643C,
            Triple("Messages", "com.google.android.apps.messaging", AppCategory.CALLS) to 0xFF56C7ED,
        )
        AppsRepo._apps.value = samples.map { (t, col) ->
            AppEntry(t.first, ComponentName(t.second, "${t.second}.Main"), gradient(col.toInt(), col.toInt(), 96).asImageBitmap(), t.third)
        }
        NetworkRepo._kind.value = NetKind.WIFI
    }

    /** Four sample favourites pinned to the dock. */
    private fun favourites() = listOf("com.spotify.music", "com.whatsapp").forEach { AppSettings.toggleDock("$it/$it.Main") }

    private fun shot(name: String, theme: ThemeId, screen: Screen = Screen.HOME, before: () -> Unit = {},
                     body: @androidx.compose.runtime.Composable () -> Unit = {}) {
        AppSettings.updateTheme(theme)
        AppSettings.updateAutoNight(false)
        rule.setContent {
            SulleyTheme {
                LauncherFrame(screen, now, theme, DashboardActions({}, {}), onNavigate = {}, onControls = {}) { body() }
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        before()
        rule.mainClock.advanceTimeBy(1000)
        rule.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    @Config(qualifiers = L) @Test fun signature_en() = shot("signature_en", ThemeId.SIGNATURE)
    @Config(qualifiers = "ar-$L") @Test fun signature_ar() = shot("signature_ar", ThemeId.SIGNATURE)
    @Config(qualifiers = L) @Test fun minimal_en() = shot("minimal_en", ThemeId.MINIMAL)
    @Config(qualifiers = "ar-$L") @Test fun minimal_ar() = shot("minimal_ar", ThemeId.MINIMAL)
    @Config(qualifiers = L) @Test fun music_en() = shot("music_en", ThemeId.MUSIC)
    @Config(qualifiers = "ar-$L") @Test fun music_ar() = shot("music_ar", ThemeId.MUSIC)
    @Config(qualifiers = L) @Test fun cockpit_en() = shot("cockpit_en", ThemeId.COCKPIT)
    @Config(qualifiers = "ar-$L") @Test fun cockpit_ar() = shot("cockpit_ar", ThemeId.COCKPIT)
    @Config(qualifiers = L) @Test fun midnight_en() = shot("midnight_en", ThemeId.MIDNIGHT)
    @Config(qualifiers = "ar-$L") @Test fun midnight_ar() = shot("midnight_ar", ThemeId.MIDNIGHT)

    @Config(qualifiers = L) @Test fun sunlight_en() = shot("sunlight_en", ThemeId.SUNLIGHT)
    @Config(qualifiers = "ar-$L") @Test fun sunlight_ar() = shot("sunlight_ar", ThemeId.SUNLIGHT)
    @Config(qualifiers = "w853dp-h480dp-land-hdpi") @Test fun sunlight_1280x720() = shot("sunlight_1280x720_en", ThemeId.SUNLIGHT)
    @Config(qualifiers = L) @Test fun sunlight_apps() = shot("sunlight_apps_en", ThemeId.SUNLIGHT, Screen.APPS) { AppsScreen(now) }
    @Config(qualifiers = "w853dp-h480dp-land-hdpi") @Test fun signature_1280x720() = shot("signature_1280x720_en", ThemeId.SIGNATURE)
    @Config(qualifiers = "w853dp-h480dp-land-hdpi") @Test fun midnight_1280x720() = shot("midnight_1280x720_en", ThemeId.MIDNIGHT)
    @Config(qualifiers = "w853dp-h480dp-land-hdpi") @Test fun cockpit_1280x720() = shot("cockpit_1280x720_en", ThemeId.COCKPIT)

    @Config(qualifiers = "w1280dp-h720dp-land-mdpi") @Test fun signature_1280_design() = shot("signature_design_1280x720_en", ThemeId.SIGNATURE)
    @Config(qualifiers = "w1280dp-h720dp-land-mdpi") @Test fun apps_1280_design() =
        shot("apps_design_1280x720_en", ThemeId.SIGNATURE, Screen.APPS) { AppsScreen(now) }
    @Config(qualifiers = L) @Test fun apps_en() = shot("apps_en", ThemeId.SIGNATURE, Screen.APPS) { AppsScreen(now) }
    @Config(qualifiers = "ar-$L") @Test fun apps_ar() = shot("apps_ar", ThemeId.SIGNATURE, Screen.APPS) { AppsScreen(now) }
    @Config(qualifiers = L) @Test fun apps_media_filter() {
        // The category filter really filters: tap "Media".
        shot("apps_media_filter_en", ThemeId.SIGNATURE, Screen.APPS, before = { rule.onAllNodesWithText("Media").onFirst().performClick() }) { AppsScreen(now) }
    }
    @Config(qualifiers = L) @Test fun favourites_en() { favourites(); shot("signature_favourites_en", ThemeId.SIGNATURE) }
    @Config(qualifiers = L) @Test fun no_artwork_en() {
        // A player without artwork and the visualizer off: the tile shows the plain glyph.
        MediaRepo._nowPlaying.value = MediaRepo._nowPlaying.value!!.copy(art = null)
        VisualizerRepo._levels.value = null
        LocationRepo._speedKmh.value = 0f
        shot("signature_no_artwork_en", ThemeId.SIGNATURE)
    }
    @Config(qualifiers = L) @Test fun nothing_playing_en() {
        MediaRepo._nowPlaying.value = null
        shot("signature_nothing_playing_en", ThemeId.SIGNATURE)
    }

    @Config(qualifiers = L) @Test fun dock_left() {
        favourites()
        AppSettings.updateDockPosition(DockPosition.LEFT)
        shot("signature_dock_left_en", ThemeId.SIGNATURE)
    }

    private fun parked() { LocationRepo._speedKmh.value = 0f }

    @Config(qualifiers = L) @Test fun studio_locked_while_driving() =
        shot("studio_locked_while_driving_en", ThemeId.SIGNATURE, Screen.STUDIO) { StudioScreen(now) {} }
    @Config(qualifiers = L) @Test fun studio_en() { parked(); shot("studio_en", ThemeId.SIGNATURE, Screen.STUDIO) { StudioScreen(now) {} } }
    @Config(qualifiers = "ar-$L") @Test fun studio_ar() { parked(); shot("studio_ar", ThemeId.MIDNIGHT, Screen.STUDIO) { StudioScreen(now) {} } }
    @Config(qualifiers = L) @Test fun settings_en() { parked(); shot("settings_en", ThemeId.SIGNATURE, Screen.SETTINGS) {
        SettingsScreen(SettingsActions({}, {}, {}, {}, {}))
    } }
    @Config(qualifiers = L) @Test fun diagnostics_en() = shot("diagnostics_en", ThemeId.SIGNATURE, Screen.DIAGNOSTICS) { DiagnosticsScreen() }
}
