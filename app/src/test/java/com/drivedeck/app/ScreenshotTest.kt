package com.drivedeck.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.data.MediaRepo
import com.drivedeck.app.data.NowPlaying
import com.drivedeck.app.data.Weather
import com.drivedeck.app.data.WeatherRepo
import com.drivedeck.app.ui.C
import com.drivedeck.app.ui.DriveDeckTheme
import com.drivedeck.app.ui.HomeScreen
import com.drivedeck.app.ui.SettingsScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 13, 16, 42, 10)

    @Before fun fakeData() {
        AppSettings.init(ApplicationProvider.getApplicationContext())
        val art = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).also {
            Canvas(it).drawPaint(Paint().apply {
                shader = LinearGradient(0f, 0f, 300f, 300f, 0xFF7C3AED.toInt(), 0xFF06B6D4.toInt(), Shader.TileMode.CLAMP)
            })
        }
        MediaRepo._hasAccess.value = true
        MediaRepo._nowPlaying.value = NowPlaying("Blinding Lights", "The Weeknd", art, true, 95_000,
            SystemClock.elapsedRealtime(), 1f, 200_000, "Bluetooth Audio", "com.android.bluetooth")
        WeatherRepo._weather.value = Weather(24.0, 1, 27.0, 14.0, true)
        LocationRepo._speedKmh.value = 87f
    }

    private fun shot(name: String, settings: Boolean = false) {
        rule.setContent {
            DriveDeckTheme {
                Box(Modifier.fillMaxSize().background(C.Bg).padding(14.dp)) {
                    if (settings) SettingsScreen {} else HomeScreen(now) {}
                }
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    @Config(qualifiers = "w1024dp-h600dp-land-mdpi") @Test fun home_1024x600_en() = shot("home_1024x600_en")
    @Config(qualifiers = "ar-w1024dp-h600dp-land-mdpi") @Test fun home_1024x600_ar() = shot("home_1024x600_ar")
    @Config(qualifiers = "w853dp-h480dp-land-hdpi") @Test fun home_1280x720_en() = shot("home_1280x720_en")
    @Config(qualifiers = "w1024dp-h600dp-land-mdpi") @Test fun settings_en() = shot("settings_en", true)
}
