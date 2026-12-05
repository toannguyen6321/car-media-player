package com.carmedia.player.playback.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** PB-12 / T09: skipping failed items is bounded. */
class ErrorSkipPolicyTest {

    @Test
    fun allItemsFailingStopsAfterOneRound() {
        val policy = ErrorSkipPolicy()
        val queue = PlaybackQueue().apply { replace(listOf(1, 2, 3), 0); repeatMode = RepeatMode.ALL }
        var attempts = 1 // first item started
        while (policy.onError(queue.size)) {
            queue.skipToNext()
            attempts++
            check(attempts < 100) { "looped" }
        }
        assertEquals(3, attempts)
    }

    @Test
    fun singleItemFailureStopsImmediately() {
        assertFalse(ErrorSkipPolicy().onError(1))
    }

    @Test
    fun successResetsTheRun() {
        val p = ErrorSkipPolicy()
        assertTrue(p.onError(2))
        p.onSuccess()
        assertTrue(p.onError(2))
        assertFalse(p.onError(2))
        p.reset()
        assertEquals(0, p.consecutiveFailures)
    }
}
