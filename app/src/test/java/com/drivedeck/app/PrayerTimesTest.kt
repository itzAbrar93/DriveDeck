package com.drivedeck.app

import com.drivedeck.app.data.Prayer
import com.drivedeck.app.data.PrayerTimes
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class PrayerTimesTest {
    private fun near(expected: String, actual: LocalTime, toleranceMin: Long = 3) {
        val diff = Duration.between(LocalTime.parse(expected), actual).abs().toMinutes()
        assertTrue("expected ~$expected got $actual", diff <= toleranceMin)
    }

    /** Riyadh, 13 Dec 2026: approximate published times, within a few minutes. */
    @Test fun riyadh() {
        val t = PrayerTimes.forDate(LocalDate.of(2026, 12, 13), 24.7136, 46.6753, ZoneId.of("Asia/Riyadh"))
        t.forEach { (k, v) -> println("$k ${v.toLocalTime()}") }
        near("05:04", t[Prayer.FAJR]!!.toLocalTime(), 6)
        near("06:25", t[Prayer.SUNRISE]!!.toLocalTime(), 6)
        near("11:50", t[Prayer.DHUHR]!!.toLocalTime(), 4)
        near("14:50", t[Prayer.ASR]!!.toLocalTime(), 6)
        near("17:12", t[Prayer.MAGHRIB]!!.toLocalTime(), 6)
        near("18:42", t[Prayer.ISHA]!!.toLocalTime(), 6)
    }
}
