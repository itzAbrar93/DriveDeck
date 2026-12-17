package com.drivedeck.app.data

import android.content.pm.ApplicationInfo

/** The Apps page filters. Every app falls in exactly one. */
enum class AppCategory { DRIVING, MEDIA, CALLS, DAILY }

object AppCategories {
    private val media = listOf("music", "radio", ".fm", "podcast", "spotify", "anghami", "deezer", "tidal", "soundcloud",
        "youtube", "video", "player", "audio", "media", "quran.audio", "btmusic")
    private val calls = listOf("dialer", "contacts", "phone", "telecom", "incallui", "messag", "mms", "sms", "whatsapp",
        "telegram", "signal", "viber", "skype", "zoom", ".bt")
    private val driving = listOf("maps", "waze", "navi", "gps", "dashcam", "dvr", "obd", "torque", "parking", "tpms",
        "fuel", "carplay", "androidauto", "car.", ".car", "avm", "camera360")

    /**
     * From the app's own Android category (API 26+) first, then its package name.
     * Weather, prayer, Quran, news, tools and anything unknown are Daily.
     */
    fun of(pkg: String, androidCategory: Int = ApplicationInfo.CATEGORY_UNDEFINED): AppCategory {
        when (androidCategory) {
            ApplicationInfo.CATEGORY_MAPS -> return AppCategory.DRIVING
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.MEDIA
            ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.CALLS
        }
        val p = pkg.lowercase()
        return when {
            media.any { it in p } -> AppCategory.MEDIA
            calls.any { it in p } -> AppCategory.CALLS
            driving.any { it in p } -> AppCategory.DRIVING
            else -> AppCategory.DAILY
        }
    }
}
