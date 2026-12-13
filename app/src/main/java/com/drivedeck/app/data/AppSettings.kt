package com.drivedeck.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Simple persisted settings, observable from Compose. */
object AppSettings {
    private lateinit var sp: SharedPreferences

    var homeAddress by mutableStateOf("")
        private set
    var workAddress by mutableStateOf("")
        private set
    var use24h by mutableStateOf(false)
        private set
    var speedAlertOn by mutableStateOf(true)
        private set
    var speedLimit by mutableStateOf(120)
        private set
    var lastLat by mutableStateOf(24.7136)   // Riyadh fallback
        private set
    var lastLng by mutableStateOf(46.6753)
        private set

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("drivedeck", Context.MODE_PRIVATE)
        homeAddress = sp.getString("home", "") ?: ""
        workAddress = sp.getString("work", "") ?: ""
        use24h = sp.getBoolean("24h", false)
        speedAlertOn = sp.getBoolean("speedAlert", true)
        speedLimit = sp.getInt("speedLimit", 120)
        lastLat = sp.getFloat("lat", lastLat.toFloat()).toDouble()
        lastLng = sp.getFloat("lng", lastLng.toFloat()).toDouble()
    }

    fun updateHome(v: String) { homeAddress = v; sp.edit().putString("home", v).apply() }
    fun updateWork(v: String) { workAddress = v; sp.edit().putString("work", v).apply() }
    fun updateUse24h(v: Boolean) { use24h = v; sp.edit().putBoolean("24h", v).apply() }
    fun updateSpeedAlert(v: Boolean) { speedAlertOn = v; sp.edit().putBoolean("speedAlert", v).apply() }
    fun updateSpeedLimit(v: Int) { speedLimit = v; sp.edit().putInt("speedLimit", v).apply() }
    fun updateLocation(lat: Double, lng: Double) {
        lastLat = lat; lastLng = lng
        sp.edit().putFloat("lat", lat.toFloat()).putFloat("lng", lng.toFloat()).apply()
    }
}
