package com.drivedeck.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class Weather(val tempC: Double, val code: Int, val maxC: Double, val minC: Double, val isDay: Boolean)

/** Free, key-less weather from open-meteo.com. */
object WeatherRepo {
    internal val _weather = MutableStateFlow<Weather?>(null)
    val weather: StateFlow<Weather?> = _weather
    private var lastFetch = 0L

    suspend fun refresh(lat: Double, lng: Double, force: Boolean = false) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && _weather.value != null && now - lastFetch < 30 * 60_000) return@withContext
        try {
            val url = URL(String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto&forecast_days=1", lat, lng))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 10_000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val j = JSONObject(body)
            val cur = j.getJSONObject("current")
            val daily = j.getJSONObject("daily")
            _weather.value = Weather(
                tempC = cur.getDouble("temperature_2m"),
                code = cur.getInt("weather_code"),
                maxC = daily.getJSONArray("temperature_2m_max").getDouble(0),
                minC = daily.getJSONArray("temperature_2m_min").getDouble(0),
                isDay = cur.optInt("is_day", 1) == 1,
            )
            lastFetch = now
        } catch (_: Exception) { /* offline: keep last value */ }
    }
}
