package com.carmedia.player.ui.theme

import com.carmedia.player.data.settings.ThemeMode

/**
 * P05-04 (CAR-10): which palette to use. AUTO is dark when the system says night (many head
 * units switch night mode with the headlights) or outside daytime hours — offline, no location,
 * so no sunrise/sunset calculation.
 */
object ThemeRules {
    const val DAY_START_HOUR = 6
    const val DAY_END_HOUR = 18

    fun isLight(mode: ThemeMode, systemNight: Boolean, hour: Int): Boolean = when (mode) {
        ThemeMode.DARK -> false
        ThemeMode.LIGHT -> true
        ThemeMode.AUTO -> !systemNight && hour in DAY_START_HOUR until DAY_END_HOUR
    }
}
