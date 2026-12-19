package com.carmedia.player.ui.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat

/**
 * Calls [onActivity] when the user is probably using the system bars (2026-12-19 car test).
 * Android never delivers touches on the status/navigation bar to an app, so only their effects
 * can be seen: volume or brightness changing, or a key injected by a bar button. The settings
 * observer covers head units that keep their own volume outside AudioManager.
 */
@Composable
fun SystemBarActivityEffect(onActivity: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val callback by rememberUpdatedState(onActivity)
    DisposableEffect(context, view) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = callback()
        }
        val filter = IntentFilter().apply {
            // Hidden AudioManager constants, broadcast by the system on every Android version.
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction("android.media.STREAM_MUTE_CHANGED_ACTION")
        }
        // Exported: some head units send these from their own volume app. It only restarts a timer.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                if (isBarSetting(uri?.lastPathSegment)) callback()
            }
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        context.contentResolver.registerContentObserver(Settings.Global.CONTENT_URI, true, observer)

        val keys = View.OnUnhandledKeyEventListener { _, _ ->
            callback()
            false
        }
        view.addOnUnhandledKeyEventListener(keys)
        onDispose {
            context.unregisterReceiver(receiver)
            context.contentResolver.unregisterContentObserver(observer)
            view.removeOnUnhandledKeyEventListener(keys)
        }
    }
}

/** Other settings may be written in the background and must not keep the bars up. */
internal fun isBarSetting(key: String?): Boolean =
    key != null && listOf("volume", "mute", "brightness").any { key.contains(it, ignoreCase = true) }
