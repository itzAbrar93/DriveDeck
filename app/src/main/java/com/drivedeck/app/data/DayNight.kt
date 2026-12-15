package com.drivedeck.app.data

import java.time.LocalDateTime

object DayNight {
    /** Night between Maghrib (sunset) and sunrise at the car's last known position. */
    fun isNight(now: LocalDateTime, lat: Double, lng: Double): Boolean = try {
        val t = PrayerTimes.forDate(now.toLocalDate(), lat, lng)
        now.isBefore(t[Prayer.SUNRISE]) || !now.isBefore(t[Prayer.MAGHRIB])
    } catch (_: Exception) {
        now.hour < 6 || now.hour >= 18
    }
}
