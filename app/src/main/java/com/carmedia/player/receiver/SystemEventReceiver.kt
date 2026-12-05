package com.carmedia.player.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.carmedia.player.MainActivity
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.diagnostics.DiagnosticEvents
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Records boot/shutdown broadcasts for the device report (P00-09) and, P05-03 (AR-07, T25),
 * opens the app after boot when the user opted in (off by default). Whether playback then
 * resumes is decided by the normal restore (AR, A7): only with "auto play on start" on and
 * only if it was playing — never after a user pause or a permanent focus loss.
 *
 * Android 10+ blocks activity starts from the background; there the app just doesn't open
 * (recorded in the device report). Head units on Android 9 allow it.
 */
@AndroidEntryPoint
class SystemEventReceiver : BroadcastReceiver() {
    @Inject lateinit var settings: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        DiagnosticEvents.power("System broadcast ${intent.action}")
        if (intent.action !in BOOT_ACTIONS) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val autoBoot = withTimeoutOrNull(5_000) { settings.settings.first().autoBoot } ?: false
                AppLog.i(TAG, "Boot (${intent.action}), auto open = $autoBoot")
                if (autoBoot) {
                    runCatching {
                        context.startActivity(
                            Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
                        )
                    }.onFailure { AppLog.w(TAG, "Auto open after boot refused: $it") }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
        val BOOT_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )
    }
}
