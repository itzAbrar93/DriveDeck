package com.drivedeck.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Trip so far, built only from real GPS fixes. */
data class Trip(val distanceM: Double, val movingMs: Long, val startedAtMs: Long) {
    val avgKmh: Double? get() = if (movingMs < 30_000) null else distanceM / 1000.0 / (movingMs / 3_600_000.0)
}

/** GPS speed + position. Speed is null when there is no fresh GPS fix. */
object LocationRepo {
    private val _trip = MutableStateFlow(Trip(0.0, 0, System.currentTimeMillis()))
    val trip: StateFlow<Trip> = _trip
    private var lastTripFix: Location? = null

    fun resetTrip() { _trip.value = Trip(0.0, 0, System.currentTimeMillis()); lastTripFix = null }

    /** Adds a GPS segment when both fixes are accurate and the car is actually moving. */
    internal fun accumulate(prev: Location?, loc: Location) {
        if (prev == null || !loc.hasAccuracy() || loc.accuracy > 30f) return
        val dt = (loc.elapsedRealtimeNanos - prev.elapsedRealtimeNanos) / 1_000_000
        if (dt <= 0 || dt > 10_000) return
        val d = prev.distanceTo(loc)
        val kmh = if (loc.hasSpeed()) loc.speed * 3.6f else d / (dt / 1000f) * 3.6f
        if (kmh < 3f || d < 1f) return
        val t = _trip.value
        _trip.value = t.copy(distanceM = t.distanceM + d, movingMs = t.movingMs + dt)
    }

    internal val _speedKmh = MutableStateFlow<Float?>(null)
    val speedKmh: StateFlow<Float?> = _speedKmh
    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location

    private var lm: LocationManager? = null
    private var lastGpsFix = 0L
    private var lastSaved: Location? = null

    private val listener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            if (loc.provider == LocationManager.GPS_PROVIDER && isFresh(loc)) {
                lastGpsFix = SystemClock.elapsedRealtime()
                // No speed in the fix means "unknown", not zero.
                _speedKmh.value = if (loc.hasSpeed()) (loc.speed * 3.6f).coerceAtLeast(0f) else null
                accumulate(lastTripFix, loc)
                lastTripFix = loc
            }
            _location.value = loc
            val prev = lastSaved
            if (prev == null || prev.distanceTo(loc) > 2000f) {
                lastSaved = loc
                AppSettings.updateLocation(loc.latitude, loc.longitude)
            }
        }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) _speedKmh.value = null
        }
    }

    /** Cached fixes (e.g. getLastKnownLocation at start-up) must not show as current speed. */
    private fun isFresh(loc: Location) =
        (SystemClock.elapsedRealtimeNanos() - loc.elapsedRealtimeNanos) / 1_000_000 < STALE_MS

    const val STALE_MS = 5_000L

    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(ctx: Context) {
        if (!hasPermission(ctx) || lm != null) return
        val m = ctx.getSystemService(LocationManager::class.java) ?: return
        lm = m
        val providers = m.allProviders
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            if (p in providers) {
                try {
                    m.getLastKnownLocation(p)?.let { if (_location.value == null) listener.onLocationChanged(it) }
                    m.requestLocationUpdates(p, if (p == LocationManager.GPS_PROVIDER) 1000L else 60_000L, 0f, listener, Looper.getMainLooper())
                } catch (_: Exception) {}
            }
        }
        // Clear stale speed if GPS goes quiet (tunnels, parking garages).
        val h = android.os.Handler(Looper.getMainLooper())
        h.post(object : Runnable {
            override fun run() {
                if (lm == null) return
                if (SystemClock.elapsedRealtime() - lastGpsFix > STALE_MS) _speedKmh.value = null
                h.postDelayed(this, 2000)
            }
        })
    }

    /** Called from onStop: GPS is released while the launcher is not visible. */
    fun stop() {
        try { lm?.removeUpdates(listener) } catch (_: Exception) {}
        lm = null
        _speedKmh.value = null
    }
}
