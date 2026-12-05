package com.carmedia.player.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** One set of UI colours. Dark is docs/02; Light is the P05-04 (CAR-10) day palette. */
@Immutable
data class CarPalette(
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val border: Color,
    val primary: Color,
    val active: Color,
    val text: Color,
    val textSecondary: Color,
    val favorite: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
)

val DarkPalette = CarPalette(
    isLight = false,
    background = Color(0xFF10141C),
    surface = Color(0xFF1B2330),
    surfaceHigh = Color(0xFF232D3D),
    border = Color(0xFF2E3A4D),
    primary = Color(0xFF397FF0),
    active = Color(0xFF6EB6FF),
    text = Color(0xFFF3F6FC),
    textSecondary = Color(0xFF98A5B8),
    favorite = Color(0xFFF16C83),
    success = Color(0xFF4FC08D),
    warning = Color(0xFFF1B46C),
    error = Color(0xFFF26D6D),
)

/** Daylight: light surfaces, darker accents so text/icons keep ≥4.5:1 contrast in sun. */
val LightPalette = CarPalette(
    isLight = true,
    background = Color(0xFFEEF2F8),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFE3E9F2),
    border = Color(0xFFCBD4E1),
    primary = Color(0xFF2F6FE0),
    active = Color(0xFF1A5BC8),
    text = Color(0xFF121826),
    textSecondary = Color(0xFF556070),
    favorite = Color(0xFFD9405A),
    success = Color(0xFF23845A),
    warning = Color(0xFFA86400),
    error = Color(0xFFC93A3A),
)

/**
 * Colours used by every screen. Backed by snapshot state so switching Dark/Light/Auto
 * recomposes the whole UI without touching the ~300 call sites. Set it only from
 * [CarMediaTheme] (outside composition, see there).
 */
object CarColors {
    var palette: CarPalette by mutableStateOf(DarkPalette)
        internal set

    val isLight: Boolean get() = palette.isLight
    val Background: Color get() = palette.background
    val Surface: Color get() = palette.surface
    val SurfaceHigh: Color get() = palette.surfaceHigh
    val Border: Color get() = palette.border
    val Primary: Color get() = palette.primary
    val Active: Color get() = palette.active
    val Text: Color get() = palette.text
    val TextSecondary: Color get() = palette.textSecondary
    val Favorite: Color get() = palette.favorite
    val Success: Color get() = palette.success
    val Warning: Color get() = palette.warning
    val Error: Color get() = palette.error

    /** Text/icons on a Primary (selected) background: white in both themes. */
    val OnPrimary: Color = Color.White

    /** Video is always on black (PB-20 letterbox), whatever the theme. */
    val VideoBackground = Color.Black
}
