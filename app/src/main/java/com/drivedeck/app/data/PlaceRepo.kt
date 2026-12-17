package com.drivedeck.app.data

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.util.Locale

/** City name for the weather card, from the system Geocoder. Stays null when the device can't tell. */
object PlaceRepo {
    internal val _city = MutableStateFlow<String?>(null)
    val city: StateFlow<String?> = _city

    suspend fun refresh(ctx: Context, lat: Double, lng: Double, locale: Locale) = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext
        val name = runCatching {
            @Suppress("DEPRECATION")
            Geocoder(ctx, locale).getFromLocation(lat, lng, 1)?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        }.getOrNull()
        if (name != null) _city.value = name
    }
}
