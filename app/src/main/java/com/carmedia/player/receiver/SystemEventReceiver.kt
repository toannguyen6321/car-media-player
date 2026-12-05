package com.carmedia.player.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.carmedia.player.diagnostics.DiagnosticEvents

/**
 * Phase 00: only records boot/shutdown broadcasts for the device report (P00-09).
 * Auto-start on boot is AR-07 (P1, opt-in, default off) and is not implemented here.
 */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DiagnosticEvents.power("System broadcast ${intent.action}")
    }
}
