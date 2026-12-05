package com.carmedia.player.ui.theme

import com.carmedia.player.data.settings.ThemeMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** P05-04 (CAR-10): Dark / Light / Auto. */
class ThemeRulesTest {
    @Test fun fixedModesIgnoreTimeAndSystem() {
        assertFalse(ThemeRules.isLight(ThemeMode.DARK, systemNight = false, hour = 12))
        assertTrue(ThemeRules.isLight(ThemeMode.LIGHT, systemNight = true, hour = 23))
    }

    @Test fun autoFollowsDaytimeHours() {
        assertTrue(ThemeRules.isLight(ThemeMode.AUTO, false, 6))
        assertTrue(ThemeRules.isLight(ThemeMode.AUTO, false, 17))
        assertFalse(ThemeRules.isLight(ThemeMode.AUTO, false, 18))
        assertFalse(ThemeRules.isLight(ThemeMode.AUTO, false, 5))
    }

    @Test fun autoIsDarkWhenSystemSaysNight() {
        assertFalse(ThemeRules.isLight(ThemeMode.AUTO, systemNight = true, hour = 12))
    }
}
