package com.drivedeck.app

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.drivedeck.app.data.Launchers
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
class LaunchersTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun navigateTargetsGoogleMaps() {
        Launchers.navigate(app, "King Fahd Rd")
        val i = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action)
        assertEquals("google.navigation:q=King%20Fahd%20Rd", i.dataString)
        assertEquals(Launchers.MAPS, i.`package`)
    }

    @Test fun openAppUsesExactComponent() {
        val cn = ComponentName("com.example", "com.example.Main")
        Launchers.openApp(app, cn)
        assertEquals(cn, shadowOf(app).nextStartedActivity.component)
    }

    @Test fun missingAppsAreHandledGracefully() {
        shadowOf(app).checkActivities(true) // nothing installed: every start throws
        Launchers.openMaps(app)
        Launchers.navigate(app, "x")
        Launchers.googleSearch(app)
        Launchers.voiceSearch(app)
        Launchers.openWaze(app)
        assertTrue(ShadowToast.shownToastCount() >= 3)
        assertEquals(app.getString(R.string.voice_missing), ShadowToast.getTextOfLatestToast())
    }
}
