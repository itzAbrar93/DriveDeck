package com.drivedeck.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

enum class Prayer { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA }

/**
 * Prayer times using the Umm al-Qura method (Fajr 18.5°, Isha 90 min after
 * Maghrib, 120 min in Ramadan; Asr standard). Based on the praytimes.org algorithm.
 */
object PrayerTimes {

    fun forDate(date: LocalDate, lat: Double, lng: Double, zone: ZoneId = ZoneId.systemDefault()): Map<Prayer, LocalDateTime> {
        val tz = zone.rules.getOffset(date.atStartOfDay()).totalSeconds / 3600.0
        val jd = julian(date.year, date.monthValue, date.dayOfMonth) - lng / (15 * 24.0)

        fun sunPos(j: Double): Pair<Double, Double> { // (declination, equation of time)
            val d = j - 2451545.0
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
            val e = 23.439 - 0.00000036 * d
            val ra = darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0
            val eqt = q / 15.0 - fixHour(ra)
            val decl = darcsin(dsin(e) * dsin(l))
            return decl to eqt
        }
        fun midDay(t: Double) = fixHour(12 - sunPos(jd + t).second)
        fun sunAngleTime(angle: Double, t: Double, ccw: Boolean = false): Double {
            val decl = sunPos(jd + t).first
            val noon = midDay(t)
            val p = darccos((-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))) / 15.0
            return noon + if (ccw) -p else p
        }
        fun asrTime(factor: Double, t: Double): Double {
            val decl = sunPos(jd + t).first
            val angle = -darccot(factor + dtan(abs(lat - decl)))
            return sunAngleTime(angle, t)
        }

        var t = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0)
        repeat(2) {
            val f = t.map { it / 24.0 }
            t = doubleArrayOf(
                sunAngleTime(18.5, f[0], ccw = true),
                sunAngleTime(0.833, f[1], ccw = true),
                midDay(f[2]),
                asrTime(1.0, f[3]),
                sunAngleTime(0.833, f[4]),
            )
        }
        val adj = t.map { it + tz - lng / 15.0 }
        val ramadan = try { HijrahDate.from(date).get(ChronoField.MONTH_OF_YEAR) == 9 } catch (_: Exception) { false }
        val isha = adj[4] + (if (ramadan) 120 else 90) / 60.0

        fun toDt(h: Double): LocalDateTime {
            val mins = Math.round(fixHour(h) * 60).toInt() % (24 * 60)
            return date.atTime(LocalTime.of(mins / 60, mins % 60))
        }
        return linkedMapOf(
            Prayer.FAJR to toDt(adj[0]),
            Prayer.SUNRISE to toDt(adj[1]),
            Prayer.DHUHR to toDt(adj[2]),
            Prayer.ASR to toDt(adj[3]),
            Prayer.MAGHRIB to toDt(adj[4]),
            Prayer.ISHA to toDt(isha),
        )
    }

    /** Next of the five daily prayers (sunrise excluded) after [now]. */
    fun next(now: LocalDateTime, lat: Double, lng: Double): Pair<Prayer, LocalDateTime> {
        val today = forDate(now.toLocalDate(), lat, lng)
        today.entries.firstOrNull { it.key != Prayer.SUNRISE && it.value.isAfter(now) }?.let { return it.key to it.value }
        val fajr = forDate(now.toLocalDate().plusDays(1), lat, lng)[Prayer.FAJR]!!
        return Prayer.FAJR to fajr
    }

    private fun julian(y0: Int, m0: Int, d: Int): Double {
        var y = y0; var m = m0
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }
    private fun rad(d: Double) = d * Math.PI / 180
    private fun deg(r: Double) = r * 180 / Math.PI
    private fun dsin(d: Double) = sin(rad(d))
    private fun dcos(d: Double) = cos(rad(d))
    private fun dtan(d: Double) = tan(rad(d))
    private fun darcsin(x: Double) = deg(asin(x))
    private fun darccos(x: Double) = deg(acos(x.coerceIn(-1.0, 1.0)))
    private fun darctan2(y: Double, x: Double) = deg(atan2(y, x))
    private fun darccot(x: Double) = deg(atan(1 / x))
    private fun fix(a: Double, b: Double): Double { val r = a - b * floor(a / b); return if (r < 0) r + b else r }
    private fun fixAngle(a: Double) = fix(a, 360.0)
    private fun fixHour(a: Double) = fix(a, 24.0)
}
