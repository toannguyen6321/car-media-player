package com.carmedia.player.ui.scaffold

/**
 * P05-05 (A6): "time to rest" after N hours of continuous use. There is no speed signal (D2),
 * so "driving" = the app being on screen. A break is the app off screen (ACC off, screen off,
 * another app) for at least [BREAK_MS]; it restarts the count. All times are
 * `SystemClock.elapsedRealtime()` so device sleep counts as a break.
 */
class RestTimer(private val breakMs: Long = BREAK_MS) {
    private var since: Long? = null
    private var stoppedAt: Long? = null
    private var reminded = 0

    fun onStart(now: Long) {
        val stop = stoppedAt
        if (since == null || (stop != null && now - stop >= breakMs)) {
            since = now
            reminded = 0
        }
        stoppedAt = null
    }

    fun onStop(now: Long) {
        if (stoppedAt == null) stoppedAt = now
    }

    /** Hours driven if a reminder is due now (once per full interval), else null. */
    fun due(now: Long, intervalHours: Int): Int? {
        val start = since ?: return null
        if (intervalHours <= 0 || stoppedAt != null) return null
        val hours = ((now - start) / HOUR_MS).toInt()
        val step = hours / intervalHours
        return if (step > reminded) hours else null
    }

    /** The user saw the reminder for this interval. */
    fun acknowledge(now: Long, intervalHours: Int) {
        val start = since ?: return
        if (intervalHours > 0) reminded = (((now - start) / HOUR_MS) / intervalHours).toInt()
    }

    companion object {
        const val HOUR_MS = 3_600_000L
        const val BREAK_MS = 15 * 60_000L
    }
}
