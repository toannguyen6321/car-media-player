package com.carmedia.player.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val device: String,
    val board: String,
    val hardware: String,
    val androidRelease: String,
    val sdkInt: Int,
    val securityPatch: String,
    val firmware: String,
    val fingerprint: String,
    val abis: List<String>,
    val totalRamMb: Long,
    val availRamMb: Long,
    val lowRamDevice: Boolean,
    val heapLimitMb: Int,
    val largeHeapLimitMb: Int,
    val displayPx: String,
    val densityDpi: Int,
    val displayDp: String,
    val refreshRate: Float,
)

object DeviceInfoCollector {

    fun collect(context: Context): DeviceInfo {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val real = DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getRealMetrics(real)
        val density = real.density.takeIf { it > 0f } ?: 1f

        return DeviceInfo(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            device = Build.DEVICE,
            board = Build.BOARD,
            hardware = Build.HARDWARE,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH,
            firmware = Build.DISPLAY,
            fingerprint = Build.FINGERPRINT,
            abis = Build.SUPPORTED_ABIS.toList(),
            totalRamMb = mem.totalMem / MB,
            availRamMb = mem.availMem / MB,
            lowRamDevice = am.isLowRamDevice,
            heapLimitMb = am.memoryClass,
            largeHeapLimitMb = am.largeMemoryClass,
            displayPx = "${real.widthPixels}×${real.heightPixels}",
            densityDpi = real.densityDpi,
            displayDp = "${(real.widthPixels / density).toInt()}×${(real.heightPixels / density).toInt()} dp",
            refreshRate = display?.refreshRate ?: 0f,
        )
    }

    private const val MB = 1024L * 1024L
}
