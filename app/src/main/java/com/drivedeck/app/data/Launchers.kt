package com.drivedeck.app.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import com.drivedeck.app.R

/** Intents to other apps: Google Maps, Waze, Bluetooth, phone, settings. */
object Launchers {
    const val MAPS = "com.google.android.apps.maps"
    const val WAZE = "com.waze"

    fun isInstalled(ctx: Context, pkg: String) =
        try { ctx.packageManager.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }

    private fun start(ctx: Context, intent: Intent): Boolean = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

    fun openMaps(ctx: Context) {
        val i = ctx.packageManager.getLaunchIntentForPackage(MAPS)
        if (i == null || !start(ctx, i)) toast(ctx, R.string.maps_missing)
    }

    /** Turn-by-turn navigation in Google Maps to an address or "lat,lng". */
    fun navigate(ctx: Context, destination: String) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(destination)))
        if (!start(ctx, Intent(i).setPackage(MAPS)) && !start(ctx, i)) toast(ctx, R.string.maps_missing)
    }

    /** Search nearby (e.g. "gas station") in Google Maps. */
    fun searchNearby(ctx: Context, query: String) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query)))
        if (!start(ctx, Intent(i).setPackage(MAPS)) && !start(ctx, i)) toast(ctx, R.string.maps_missing)
    }

    /** Open Google Maps with its search box focused. */
    fun mapsSearch(ctx: Context) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/")).setPackage(MAPS)
        if (!start(ctx, i)) openMaps(ctx)
    }

    fun openWaze(ctx: Context) {
        ctx.packageManager.getLaunchIntentForPackage(WAZE)?.let { start(ctx, it) }
    }

    fun openApp(ctx: Context, cn: ComponentName) {
        start(ctx, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(cn)
            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
    }

    fun openPackage(ctx: Context, pkg: String) {
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { start(ctx, it) }
    }

    fun openBluetooth(ctx: Context) {
        if (!start(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) start(ctx, Intent(Settings.ACTION_SETTINGS))
    }

    fun openDialer(ctx: Context) {
        if (!start(ctx, Intent(Intent.ACTION_DIAL))) openBluetooth(ctx)
    }

    fun openNotificationAccess(ctx: Context) {
        if (!start(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) openAppDetails(ctx)
    }

    fun openAppDetails(ctx: Context) {
        start(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
    }

    fun openHomeSettings(ctx: Context) {
        if (!start(ctx, Intent(Settings.ACTION_HOME_SETTINGS))) start(ctx, Intent(Settings.ACTION_SETTINGS))
    }

    fun toast(ctx: Context, res: Int) = Toast.makeText(ctx, res, Toast.LENGTH_SHORT).show()
}
