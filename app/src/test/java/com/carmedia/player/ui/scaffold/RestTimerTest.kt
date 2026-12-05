package com.carmedia.player.ui.scaffold

import com.carmedia.player.ui.scaffold.RestTimer.Companion.BREAK_MS
import com.carmedia.player.ui.scaffold.RestTimer.Companion.HOUR_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** P05-05 (A6): rest reminder timing. */
class RestTimerTest {
    @Test fun remindsOncePerInterval() {
        val t = RestTimer()
        t.onStart(0)
        assertNull(t.due(2 * HOUR_MS - 1, 2))
        assertEquals(2, t.due(2 * HOUR_MS, 2))
        t.acknowledge(2 * HOUR_MS, 2)
        assertNull(t.due(3 * HOUR_MS, 2))
        assertEquals(4, t.due(4 * HOUR_MS + 5, 2))
    }

    @Test fun offWhenIntervalZero() {
        val t = RestTimer()
        t.onStart(0)
        assertNull(t.due(10 * HOUR_MS, 0))
    }

    @Test fun shortStopDoesNotReset() {
        val t = RestTimer()
        t.onStart(0)
        t.onStop(HOUR_MS)
        assertNull(t.due(HOUR_MS + 1, 1)) // not on screen: no reminder
        t.onStart(HOUR_MS + BREAK_MS - 1)
        assertEquals(1, t.due(HOUR_MS + BREAK_MS, 1))
    }

    @Test fun longBreakResets() {
        val t = RestTimer()
        t.onStart(0)
        t.onStop(90 * 60_000L)
        t.onStart(90 * 60_000L + BREAK_MS)
        assertNull(t.due(90 * 60_000L + BREAK_MS + 30 * 60_000L, 1))
        assertEquals(1, t.due(90 * 60_000L + BREAK_MS + HOUR_MS, 1))
    }

    @Test fun unacknowledgedReminderStaysDue() {
        val t = RestTimer()
        t.onStart(0)
        assertEquals(1, t.due(HOUR_MS, 1))
        assertEquals(1, t.due(HOUR_MS + 60_000L, 1))
    }
}
