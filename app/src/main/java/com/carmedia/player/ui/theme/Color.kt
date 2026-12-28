package com.carmedia.player.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.io.File

/** Gradient (from → to) of one Home shortcut tile. */
@Immutable
data class TileColors(val from: Color, val to: Color)

/** The six Home shortcut tiles, in screen order (theme keys in docs/10-THEME-FORMAT.md). */
@Immutable
data class HomeTiles(
    val allMedia: TileColors,
    val video: TileColors,
    val audio: TileColors,
    val favorites: TileColors,
    val playlists: TileColors,
    val stats: TileColors,
)

/**
 * One set of UI colours. Dark is docs/02; Light is the P05-04 (CAR-10) day palette; imported
 * themes (2026-12-28, docs/10) override any of these, the rest stays the built-in value.
 */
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
    /** Text/icons on a Primary (selected) background. */
    val onPrimary: Color = Color.White,
    val folder: Color = Color(0xFFF1C14E),
    val videoFile: Color = Color(0xFFB18CFF),
    val homeTiles: HomeTiles = DefaultHomeTiles,
    /** Home hero background (top → bottom) when the theme has no hero image. */
    val heroGradient: List<Color> = DefaultHeroGradient,
    /** Decorative hills + road on the hero (far, near, road). */
    val heroHills: List<Color> = DefaultHeroHills,
)

val DefaultHomeTiles = HomeTiles(
    allMedia = TileColors(Color(0xFF3B5FD9), Color(0xFF2A3F94)),
    video = TileColors(Color(0xFFD9475F), Color(0xFF8E2A44)),
    audio = TileColors(Color(0xFF2FA35A), Color(0xFF1C6B3D)),
    favorites = TileColors(Color(0xFFE08A2B), Color(0xFF9C5513)),
    playlists = TileColors(Color(0xFF8E4BD9), Color(0xFF5B2A99)),
    stats = TileColors(Color(0xFF2A9FB0), Color(0xFF176675)),
)
val DefaultHeroGradient = listOf(Color(0xFF1D2A5C), Color(0xFF6B3A7A), Color(0xFFD9774A))
val DefaultHeroHills = listOf(Color(0xFF3A2A55), Color(0xFF241B38), Color(0xFF15131F))

/** Hills over a theme's own hero gradient: translucent black, so they suit any colour. */
val NeutralHeroHills = listOf(Color(0x59000000), Color(0x8C000000), Color(0xB3000000))

/**
 * Images of the current theme (absolute files in the app's theme folder). [background] is drawn
 * behind the song list and the management screens under a layer of the background colour at
 * [backgroundDim] opacity, so text stays readable.
 */
@Immutable
data class ThemeImages(val hero: File? = null, val background: File? = null, val backgroundDim: Float = DEFAULT_BACKGROUND_DIM) {
    companion object {
        const val DEFAULT_BACKGROUND_DIM = 0.6f
        val None = ThemeImages()
    }
}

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
    var images: ThemeImages by mutableStateOf(ThemeImages.None)
        internal set
    /** Dark/Light/Auto resolved to light — differs from [isLight] when a theme has one variant. */
    var lightMode: Boolean by mutableStateOf(false)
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

    /** Text/icons on a Primary (selected) background: white in the built-in themes. */
    val OnPrimary: Color get() = palette.onPrimary
    val Folder: Color get() = palette.folder
    val VideoFile: Color get() = palette.videoFile

    /** Video is always on black (PB-20 letterbox), whatever the theme. */
    val VideoBackground = Color.Black
}
