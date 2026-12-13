package com.drivedeck.app

import android.app.Application
import com.drivedeck.app.data.AppSettings
import com.drivedeck.app.data.MediaRepo

class DriveDeckApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppSettings.init(this)
        MediaRepo.init(this)
    }
}
