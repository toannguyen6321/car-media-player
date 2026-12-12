package com.carmedia.player.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatDurationTest {
    @Test fun underAnHourIsMinutesSeconds() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("04:24", formatDuration(264_000))
        assertEquals("59:59", formatDuration(3_599_999))
    }

    @Test fun anHourOrMoreShowsHours() {
        assertEquals("01:00:00", formatDuration(3_600_000))
        assertEquals("01:23:45", formatDuration(5_025_000))
        assertEquals("12:05:09", formatDuration(43_509_000))
    }

    @Test fun forcedHoursForPositionInLongFile() {
        assertEquals("00:45:12", formatDuration(2_712_000, withHours = true))
        assertEquals("00:00:00", formatDuration(-5, withHours = true))
    }
}
