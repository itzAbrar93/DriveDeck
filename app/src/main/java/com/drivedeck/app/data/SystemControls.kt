package com.drivedeck.app.data

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings

/** Media volume and screen brightness, using whatever the head unit permits. */
object SystemControls {
    private fun am(ctx: Context) = ctx.getSystemService(AudioManager::class.java)

    fun volume(ctx: Context): Pair<Int, Int> {
        val a = am(ctx)
        return a.getStreamVolume(AudioManager.STREAM_MUSIC) to a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }

    fun setVolume(ctx: Context, v: Int) = try {
        am(ctx).setStreamVolume(AudioManager.STREAM_MUSIC, v, 0); true
    } catch (_: SecurityException) { false }

    /** System-wide brightness needs the "modify system settings" special permission. */
    fun canWriteSystem(ctx: Context) = Settings.System.canWrite(ctx)

    /** 0..1 */
    fun brightness(activity: Activity): Float {
        val w = activity.window.attributes.screenBrightness
        if (w >= 0f) return w
        return try {
            Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        } catch (_: Exception) { 0.5f }
    }

    /**
     * Sets system brightness when allowed; otherwise only this app's window
     * (other apps keep the head unit's own brightness).
     */
    fun setBrightness(activity: Activity, value: Float) {
        val v = value.coerceIn(0.02f, 1f)
        if (canWriteSystem(activity)) {
            try {
                Settings.System.putInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (v * 255).toInt())
                activity.window.attributes = activity.window.attributes.apply { screenBrightness = -1f }
                return
            } catch (_: Exception) { /* fall through to window brightness */ }
        }
        activity.window.attributes = activity.window.attributes.apply { screenBrightness = v }
    }
}
