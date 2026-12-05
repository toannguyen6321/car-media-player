package com.carmedia.player

import android.app.Application
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.diagnostics.BootTracker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class CarMediaApp : Application() {

    @Inject lateinit var bootTracker: BootTracker

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        AppLog.i(TAG, "Process start, version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        bootTracker.start()
    }

    private companion object {
        const val TAG = "App"
    }
}
