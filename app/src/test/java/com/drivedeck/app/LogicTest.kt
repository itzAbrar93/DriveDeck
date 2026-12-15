package com.drivedeck.app

import android.location.Location
import com.drivedeck.app.data.DayNight
import com.drivedeck.app.data.LocationRepo
import com.drivedeck.app.data.UpdateRepo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

class UpdateRepoTest {
    @Test fun parsesReleaseTags() {
        assertEquals("1.0.0" to 5, UpdateRepo.parseTag("v1.0.0-build5"))
        assertEquals("1.1.0" to 1012, UpdateRepo.parseTag("v1.1.0-build1012"))
        assertEquals("2.0" to 0, UpdateRepo.parseTag("2.0"))
    }

    @Test fun comparesVersions() {
        assertTrue(UpdateRepo.compare("1.1.0", 1012, "1.1.0", 110) > 0)
        assertTrue(UpdateRepo.compare("1.0.0", 5, "1.1.0", 110) < 0)
        assertEquals(0, UpdateRepo.compare("1.1", 7, "1.1.0", 7))
        assertTrue(UpdateRepo.compare("1.10.0", 1, "1.9.9", 999) > 0)
    }
}

@RunWith(RobolectricTestRunner::class)
class TripAndDayNightTest {
    private fun fix(lat: Double, ms: Long, acc: Float = 5f, speed: Float? = null) = Location("gps").apply {
        latitude = lat; longitude = 46.7; accuracy = acc; elapsedRealtimeNanos = ms * 1_000_000
        speed?.let { this.speed = it }
    }

    @Test fun tripCountsOnlyAccurateMovement() {
        LocationRepo.resetTrip()
        val a = fix(24.7000, 0)
        val b = fix(24.7001, 1_000, speed = 11f)        // ~11 m in 1 s
        LocationRepo.accumulate(a, b)
        val d = LocationRepo.trip.value.distanceM
        assertTrue("moved ~11 m, got $d", d in 9.0..13.0)
        LocationRepo.accumulate(b, fix(24.7002, 2_000, acc = 80f, speed = 11f)) // poor fix ignored
        LocationRepo.accumulate(b, fix(24.7001, 3_000, speed = 0f))            // standing still ignored
        assertEquals(d, LocationRepo.trip.value.distanceM, 0.001)
    }

    @Test fun nightFollowsSunsetInRiyadh() {
        assertTrue(DayNight.isNight(LocalDateTime.of(2026, 12, 13, 21, 0), 24.71, 46.68))
        assertFalse(DayNight.isNight(LocalDateTime.of(2026, 12, 13, 12, 0), 24.71, 46.68))
    }
}
