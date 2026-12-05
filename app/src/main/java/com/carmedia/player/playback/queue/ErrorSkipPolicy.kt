package com.carmedia.player.playback.queue

/**
 * PB-12 / T09: skip unplayable items, but never loop forever when everything fails.
 * After as many consecutive failures as there are queue entries, every entry has been tried
 * once in this run and playback stops with an error.
 */
class ErrorSkipPolicy {
    var consecutiveFailures: Int = 0
        private set

    /** An item reached the ready state: the failure run is over. */
    fun onSuccess() {
        consecutiveFailures = 0
    }

    /** A user action (play, next, new snapshot…) starts a fresh run. */
    fun reset() {
        consecutiveFailures = 0
    }

    /** Returns true if the next item should be tried, false if playback must stop. */
    fun onError(queueSize: Int): Boolean {
        consecutiveFailures++
        return consecutiveFailures < queueSize
    }
}
