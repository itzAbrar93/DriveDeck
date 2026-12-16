package com.drivedeck.app.data

import android.content.ComponentName
import android.service.notification.NotificationListenerService

/**
 * Exists so the user can grant "notification access", which Android requires
 * before an app may read other apps' media sessions. Notifications are not read.
 */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaRepo.refresh(applicationContext)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // Access revoked or the system unbound us: drop sessions, then ask to be rebound.
        MediaRepo.refresh(applicationContext)
        try { requestRebind(ComponentName(this, MediaListenerService::class.java)) } catch (_: Exception) {}
    }
}
