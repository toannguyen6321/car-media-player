package com.carmedia.player.diagnostics

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Phase 00 spike (P00-09): learns how this head unit behaves on ACC off/on.
 * - On process start: was the device rebooted, or was only our process killed?
 * - While alive: heartbeat every 5s; a long gap means the device slept and woke up.
 * - Screen on/off and app foreground/background transitions.
 * Results go to [DiagnosticEvents] and the log file for the device report.
 */
@Singleton
class BootTracker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs = context.getSharedPreferences("boot_tracker", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start() {
        val curBoot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        val curElapsed = SystemClock.elapsedRealtime()
        val prevBoot = if (prefs.contains(K_BOOT)) prefs.getInt(K_BOOT, -1) else null
        val prevElapsed = if (prefs.contains(K_ELAPSED)) prefs.getLong(K_ELAPSED, 0) else null
        val prevWall = if (prefs.contains(K_WALL)) prefs.getLong(K_WALL, 0) else null

        val kind = StartClassifier.classify(prevBoot, curBoot, prevElapsed, curElapsed)
        val downFor = prevWall?.let { (System.currentTimeMillis() - it) / 1000 }
        DiagnosticEvents.power(
            "Process start: $kind (bootCount=$curBoot, uptime=${curElapsed / 1000}s" +
                (downFor?.let { ", last heartbeat ${it}s ago" } ?: "") + ")",
        )

        registerScreenEvents()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = DiagnosticEvents.power("App foreground")
            override fun onStop(owner: LifecycleOwner) = DiagnosticEvents.power("App background")
        })

        scope.launch {
            var lastWall = System.currentTimeMillis()
            while (true) {
                val now = System.currentTimeMillis()
                StartClassifier.sleepGap(lastWall, now, HEARTBEAT_MS)?.let {
                    DiagnosticEvents.power("Heartbeat gap ${it / 1000}s while process alive → device slept / woke")
                }
                lastWall = now
                prefs.edit()
                    .putInt(K_BOOT, curBoot)
                    .putLong(K_ELAPSED, SystemClock.elapsedRealtime())
                    .putLong(K_WALL, now)
                    .apply()
                delay(HEARTBEAT_MS)
            }
        }
    }

    private fun registerScreenEvents() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                DiagnosticEvents.power("Broadcast ${intent.action?.substringAfterLast('.')}")
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private companion object {
        const val HEARTBEAT_MS = 5_000L
        const val K_BOOT = "boot_count"
        const val K_ELAPSED = "elapsed"
        const val K_WALL = "wall"
    }
}
