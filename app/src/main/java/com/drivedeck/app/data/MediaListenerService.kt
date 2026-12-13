package com.drivedeck.app.data

import android.service.notification.NotificationListenerService

/**
 * Exists only so the user can grant "notification access", which Android
 * requires before an app may read other apps' media sessions.
 */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaRepo.refresh(applicationContext)
    }
}
