package com.drivedeck.app

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.ui.DockPosition
import com.drivedeck.app.ui.ThemeId
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppSettingsTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val prefs get() = ctx.getSharedPreferences(AppSettings.PREFS, Context.MODE_PRIVATE)

    @Before fun clear() { prefs.edit().clear().commit() }

    @Test fun migratesV1SettingsUnchanged() {
        // Exactly what DriveDeck 1.0.0 wrote.
        prefs.edit().putString("home", "King Fahd Rd, Riyadh").putString("work", "24.7,46.6").putBoolean("24h", true)
            .putBoolean("speedAlert", false).putInt("speedLimit", 100).putFloat("lat", 21.5f).putFloat("lng", 39.2f).commit()
        AppSettings.init(ctx)
        assertEquals("King Fahd Rd, Riyadh", AppSettings.homeAddress)
        assertEquals("24.7,46.6", AppSettings.workAddress)
        assertTrue(AppSettings.use24h)
        assertFalse(AppSettings.speedAlertOn)
        assertEquals(100, AppSettings.speedLimit)
        assertEquals(21.5, AppSettings.lastLat, 0.001)
        assertEquals(AppSettings.SCHEMA, prefs.getInt("schema", 0))
        // Legacy keys are still there, untouched.
        assertEquals("King Fahd Rd, Riyadh", prefs.getString("home", null))
        // New installs/upgrades get the defaults: Signature by day, Midnight at night, theme accent.
        assertEquals(ThemeId.SIGNATURE, AppSettings.theme)
        assertEquals(ThemeId.MIDNIGHT, AppSettings.nightTheme)
        assertNull(AppSettings.accent)
        assertTrue(AppSettings.showClock && AppSettings.showGoogle && AppSettings.showVisualizer && AppSettings.showDock)
    }

    @Test fun themeAndStudioChoicesPersist() {
        AppSettings.init(ctx)
        AppSettings.updateTheme(ThemeId.COCKPIT)
        AppSettings.updateNightTheme(ThemeId.MIDNIGHT)
        AppSettings.updateAccent(null)
        AppSettings.updateDockPosition(DockPosition.LEFT)
        AppSettings.updateShowWeather(false)
        AppSettings.init(ctx) // reload from disk
        assertEquals(ThemeId.COCKPIT, AppSettings.theme)
        assertNull("null accent = theme default must survive a reload", AppSettings.accent)
        assertEquals(DockPosition.LEFT, AppSettings.dockPosition)
        assertFalse(AppSettings.showWeather)
    }

    @Test fun unknownStoredEnumFallsBackToDefault() {
        prefs.edit().putString("theme", "SOMETHING_REMOVED").commit()
        AppSettings.init(ctx)
        assertEquals(AppSettings.Defaults.theme, AppSettings.theme)
    }

    @Test fun resetStudioKeepsLegacySettings() {
        AppSettings.init(ctx)
        AppSettings.updateHome("Home")
        AppSettings.updateTheme(ThemeId.MUSIC)
        AppSettings.toggleDock("a/.A")
        AppSettings.resetStudio()
        assertEquals("Home", AppSettings.homeAddress)
        assertEquals(AppSettings.Defaults.theme, AppSettings.theme)
        assertTrue(AppSettings.dockApps.isEmpty())
    }

    @Test fun dockFavouritesAreCappedAndOrdered() {
        AppSettings.init(ctx)
        repeat(AppSettings.MAX_DOCK_APPS) { assertTrue(AppSettings.toggleDock("p$it/.A")) }
        assertFalse("dock is full", AppSettings.toggleDock("extra/.A"))
        AppSettings.moveDockApp("p1/.A", -1)
        assertEquals("p1/.A", AppSettings.dockApps.first())
        assertTrue(AppSettings.toggleDock("p1/.A")) // remove
        assertFalse(AppSettings.isDocked("p1/.A"))
    }
}
