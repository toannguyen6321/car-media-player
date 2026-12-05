package com.carmedia.player.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartClassifierTest {

    @Test fun firstRun_whenNothingSaved() {
        assertEquals(StartKind.FIRST_RUN, StartClassifier.classify(null, 5, null, 1_000))
    }

    @Test fun reboot_whenBootCountChanged() {
        assertEquals(StartKind.AFTER_REBOOT, StartClassifier.classify(5, 6, 900_000, 1_000_000))
    }

    @Test fun processRestart_whenSameBootCount() {
        assertEquals(StartKind.PROCESS_RESTART, StartClassifier.classify(5, 5, 900_000, 1_000_000))
    }

    @Test fun fallsBackToUptime_whenBootCountUnavailable() {
        assertEquals(StartKind.AFTER_REBOOT, StartClassifier.classify(-1, -1, 900_000, 20_000))
        assertEquals(StartKind.PROCESS_RESTART, StartClassifier.classify(-1, -1, 900_000, 950_000))
    }

    @Test fun sleepGap_onlyWhenWellBeyondInterval() {
        assertNull(StartClassifier.sleepGap(0, 5_000, 5_000))
        assertNull(StartClassifier.sleepGap(0, 14_000, 5_000))
        assertEquals(60_000L, StartClassifier.sleepGap(0, 60_000, 5_000))
    }
}
