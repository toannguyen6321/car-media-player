package com.carmedia.player.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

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
    /** Screen background gradient (top → bottom) over [background]; null = plain colour. */
    val backgroundGradient: List<Color>? = null,
    /*
     * Fills of the layers between the screen background and the text (docs/10 "surfaces"), alpha
     * included. Only fills are translucent, never text, icons or artwork. Menus, dialogs and the
     * keyboard keep the opaque surface / surfaceHigh.
     */
    /** Anything lying directly on the screen background: song cards/rows, rail, header groups. */
    val item: Color = surface.copy(alpha = SurfaceDefaults.ITEM_PLAIN),
    /** Content panels (Settings, Library…). */
    val panel: Color = surface,
    /** Mini player bar. */
    val bar: Color = surface,
    /** Plain buttons, tabs, table headers. */
    val control: Color = surfaceHigh,
)

/**
 * Default opacity of each layer. On a colour theme the item layer is transparent and the others
 * are solid; on an image theme the image shows at full strength and the layers carry the text
 * (user decision 2026-12-29: no veil over the whole image).
 */
object SurfaceDefaults {
    const val ITEM_PLAIN = 0f
    const val ITEM_ON_IMAGE = 0.80f
    const val PANEL_ON_IMAGE = 0.85f
    const val BAR_ON_IMAGE = 0.88f
    const val CONTROL_ON_IMAGE = 0.90f
}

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
 * Images of the current theme (files in the app's theme folder, or assets of a bundled theme). [background] is drawn
 * behind the song list and the management screens at [backgroundOpacity] over the background
 * colour; text on it stays readable thanks to the item / panel fills of [CarPalette].
 */
@Immutable
data class ThemeImages(
    /** Coil model: a [java.io.File] (imported theme) or a `file:///android_asset/` URI (bundled theme). */
    val hero: Any? = null,
    val background: Any? = null,
    val backgroundOpacity: Float = DEFAULT_BACKGROUND_OPACITY,
) {
    companion object {
        const val DEFAULT_BACKGROUND_OPACITY = 1f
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

    // Layer fills, possibly translucent (see CarPalette.item…control).
    val Item: Color get() = palette.item
    val Panel: Color get() = palette.panel
    val Bar: Color get() = palette.bar
    val Control: Color get() = palette.control
    /** Search boxes: the background colour, as see-through as the other controls. */
    val Field: Color get() = palette.background.copy(alpha = palette.control.alpha)

    /** Video is always on black (PB-20 letterbox), whatever the theme. */
    val VideoBackground = Color.Black
}
