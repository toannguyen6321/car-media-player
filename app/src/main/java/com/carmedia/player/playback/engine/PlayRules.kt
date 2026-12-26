package com.carmedia.player.playback.engine

/**
 * When the current play of an item counts as a play (P04-04, stats screen). Car test 2026-12-26
 * (user decision): only 30s of CONTINUOUS playback counts. Measured on the media position from
 * where this play started; a seek (drag, double-tap ±10s) restarts the 30s from the new position,
 * so jumping ahead never counts. A pause does not reset it (no part of the song was skipped).
 * A short item that plays to its end counts too.
 */
class PlayCountRule(private val minMs: Long = 30_000L) {
    private var fromMs = 0L
    var recorded = false
        private set

    /** A new play starts (item loaded, restored at a position, or repeat-one restart). */
    fun start(positionMs: Long) {
        fromMs = positionMs.coerceAtLeast(0)
        recorded = false
    }

    fun onSeek(positionMs: Long) {
        if (!recorded) fromMs = positionMs.coerceAtLeast(0)
    }

    /** True once per play, the moment it should be written to play_history. */
    fun shouldRecord(positionMs: Long, finished: Boolean): Boolean {
        if (recorded) return false
        if (!finished && positionMs - fromMs < minMs) return false
        recorded = true
        return true
    }
}

/**
 * Car test 2026-12-26: turning the car off while playing must resume on the next start, but the
 * head unit may pause us itself first — with a media key / its own controller (looks like the
 * user's pause), by taking audio focus, or by going to sleep instead of really losing power.
 *
 * A pause that did NOT come from our own UI ("auto pause": media key, another app's controller,
 * focus loss, noisy) still counts as "it was playing" for [graceMs] (uptime): the saved state keeps
 * play_when_ready = true for that long, and a sleep / screen-off that starts within it resumes on
 * wake. A pause from our UI (or the notification) clears it at once. Times are uptime millis, so a
 * deep sleep does not use up the grace.
 */
class AutoPauseRule(private val graceMs: Long = 30_000L) {
    /** Uptime of the last auto pause while it was playing, or -1. */
    var pausedAt = -1L
        private set

    fun onAutoPause(nowUptime: Long) {
        pausedAt = nowUptime
    }

    fun clear() {
        pausedAt = -1L
    }

    /** The saved "it was playing" flag: the user's intent, or an auto pause still in its grace. */
    fun savedIntent(resumeIntent: Boolean, nowUptime: Long): Boolean =
        resumeIntent || (pausedAt >= 0 && nowUptime - pausedAt < graceMs)

    /**
     * After a sleep / screen-off that started at [sleptAtUptime]: resume if it was auto-paused
     * shortly before (or during) the sleep. An older auto pause (e.g. the radio took over an hour
     * ago) does not resume just because the screen went off and on.
     */
    fun resumeAfterSleep(sleptAtUptime: Long): Boolean =
        pausedAt >= 0 && pausedAt >= sleptAtUptime - graceMs
}
