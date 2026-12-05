package com.carmedia.player.diagnostics

/** How the current process came to life compared with the previous run. Pure logic, unit-tested. */
enum class StartKind { FIRST_RUN, AFTER_REBOOT, PROCESS_RESTART }

object StartClassifier {

    /**
     * @param prevBootCount boot count saved by the previous process, or null if never saved.
     * @param curBootCount `Settings.Global.BOOT_COUNT` now, or -1 if the OEM does not provide it.
     * @param prevElapsed `SystemClock.elapsedRealtime()` at the previous heartbeat.
     * @param curElapsed `SystemClock.elapsedRealtime()` now.
     */
    fun classify(prevBootCount: Int?, curBootCount: Int, prevElapsed: Long?, curElapsed: Long): StartKind {
        if (prevBootCount == null && prevElapsed == null) return StartKind.FIRST_RUN
        if (prevBootCount != null && prevBootCount >= 0 && curBootCount >= 0) {
            return if (prevBootCount != curBootCount) StartKind.AFTER_REBOOT else StartKind.PROCESS_RESTART
        }
        // Fallback: elapsedRealtime restarts from 0 on reboot.
        return if (prevElapsed != null && curElapsed < prevElapsed) StartKind.AFTER_REBOOT else StartKind.PROCESS_RESTART
    }

    /**
     * While the process stays alive, a heartbeat gap much longer than the interval means the
     * device slept (ACC off without killing the app). Returns the gap in ms, or null if normal.
     */
    fun sleepGap(prevWallMs: Long, nowWallMs: Long, intervalMs: Long, toleranceMs: Long = 10_000): Long? {
        val gap = nowWallMs - prevWallMs
        return if (gap > intervalMs + toleranceMs) gap else null
    }
}
