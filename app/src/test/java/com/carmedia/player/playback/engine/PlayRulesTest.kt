package com.carmedia.player.playback.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayCountRuleTest {
    @Test fun countsAfter30sContinuous() {
        val r = PlayCountRule(30_000)
        r.start(0)
        assertFalse(r.shouldRecord(29_999, finished = false))
        assertTrue(r.shouldRecord(30_000, finished = false))
        assertFalse("only once per play", r.shouldRecord(60_000, finished = false))
    }

    @Test fun seekAheadRestartsTheCount() {
        val r = PlayCountRule(30_000)
        r.start(0)
        r.onSeek(120_000) // dragged ahead after 5s
        assertFalse(r.shouldRecord(125_000, finished = false))
        assertTrue(r.shouldRecord(150_000, finished = false))
    }

    @Test fun doubleTapSeekBackAlsoRestarts() {
        val r = PlayCountRule(30_000)
        r.start(0)
        r.onSeek(15_000) // at 25s, back 10s
        assertFalse(r.shouldRecord(40_000, finished = false))
        assertTrue(r.shouldRecord(45_000, finished = false))
    }

    @Test fun restoredPositionCountsFromThere() {
        val r = PlayCountRule(30_000)
        r.start(200_000)
        assertFalse(r.shouldRecord(200_000, finished = false))
        assertTrue(r.shouldRecord(230_000, finished = false))
    }

    @Test fun shortItemCountsWhenFinished() {
        val r = PlayCountRule(30_000)
        r.start(0)
        assertTrue(r.shouldRecord(12_000, finished = true))
    }

    @Test fun newPlayCountsAgain() {
        val r = PlayCountRule(30_000)
        r.start(0)
        assertTrue(r.shouldRecord(30_000, finished = false))
        r.start(0)
        assertFalse(r.recorded)
        assertTrue(r.shouldRecord(31_000, finished = false))
    }
}

class AutoPauseRuleTest {
    @Test fun userIntentAlwaysSaved() {
        val r = AutoPauseRule(30_000)
        assertTrue(r.savedIntent(resumeIntent = true, nowUptime = 0))
        assertFalse(r.savedIntent(resumeIntent = false, nowUptime = 0))
    }

    @Test fun keyPauseKeepsPlayingForGraceThenPaused() {
        val r = AutoPauseRule(30_000)
        r.onAutoPause(1_000)
        assertTrue(r.savedIntent(resumeIntent = false, nowUptime = 1_000))
        assertTrue(r.savedIntent(resumeIntent = false, nowUptime = 30_999))
        assertFalse(r.savedIntent(resumeIntent = false, nowUptime = 31_000))
    }

    @Test fun uiPauseClears() {
        val r = AutoPauseRule(30_000)
        r.onAutoPause(1_000)
        r.clear()
        assertFalse(r.savedIntent(resumeIntent = false, nowUptime = 1_000))
        assertFalse(r.resumeAfterSleep(1_000))
    }

    @Test fun resumesAfterSleepRightAfterAutoPause() {
        val r = AutoPauseRule(30_000)
        r.onAutoPause(100_000)
        assertTrue("sleep 5s after the pause", r.resumeAfterSleep(105_000))
        assertTrue("paused during the sleep", r.resumeAfterSleep(99_000))
        assertFalse("pause long before the sleep", r.resumeAfterSleep(200_000))
    }

    @Test fun noAutoPauseNoResume() {
        assertFalse(AutoPauseRule(30_000).resumeAfterSleep(0))
    }
}
