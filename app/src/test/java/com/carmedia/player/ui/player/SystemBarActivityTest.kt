package com.carmedia.player.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemBarActivityTest {
    @Test
    fun onlyVolumeAndBrightnessSettingsCount() {
        assertTrue(isBarSetting("volume_music_speaker"))
        assertTrue(isBarSetting("screen_brightness"))
        assertTrue(isBarSetting("Car_Mute"))
        assertFalse(isBarSetting("next_alarm_formatted"))
        assertFalse(isBarSetting(null))
    }
}
