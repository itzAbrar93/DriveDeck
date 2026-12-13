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

/** GPS speed + position. Speed is null when there is no fresh GPS fix. */
object LocationRepo {
    internal val _speedKmh = MutableStateFlow<Float?>(null)
    val speedKmh: StateFlow<Float?> = _speedKmh
    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location

    private var lm: LocationManager? = null
    private var lastGpsFix = 0L
    private var lastSaved: Location? = null

    private val listener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            if (loc.provider == LocationManager.GPS_PROVIDER) {
                lastGpsFix = SystemClock.elapsedRealtime()
                _speedKmh.value = if (loc.hasSpeed()) (loc.speed * 3.6f).coerceAtLeast(0f) else 0f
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
                if (SystemClock.elapsedRealtime() - lastGpsFix > 5000) _speedKmh.value = null
                h.postDelayed(this, 2000)
            }
        })
    }

    fun stop() {
        lm?.removeUpdates(listener)
        lm = null
    }
}
