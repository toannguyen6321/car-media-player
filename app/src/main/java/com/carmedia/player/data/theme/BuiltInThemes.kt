package com.carmedia.player.data.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.carmedia.player.R
import com.carmedia.player.ui.theme.TileColors

/**
 * Themes shipped in the app (2026-12-29, user request). Dark and Light are the fixed built-in
 * palettes; the six others have a dark and a light variant, picked by Dark / Light / Auto (user
 * decision). They are written as [ThemeSpec]s over the built-in palettes, exactly like an imported
 * theme, so one resolver handles both; every variant passes [ThemeContrast] (BuiltInThemesTest).
 */
data class BuiltInTheme(val spec: ThemeSpec, @StringRes val name: Int)

object BuiltInThemes {
    val all: List<BuiltInTheme> by lazy {
        listOf(
            BuiltInTheme(Dark, R.string.theme_builtin_dark),
            BuiltInTheme(Light, R.string.theme_builtin_light),
            BuiltInTheme(Sunrise, R.string.theme_builtin_sunrise),
            BuiltInTheme(Sunset, R.string.theme_builtin_sunset),
            BuiltInTheme(Spring, R.string.theme_builtin_spring),
            BuiltInTheme(Summer, R.string.theme_builtin_summer),
            BuiltInTheme(Autumn, R.string.theme_builtin_autumn),
            BuiltInTheme(Winter, R.string.theme_builtin_winter),
        )
    }

    val ids: Set<String> = setOf("dark", "light", "sunrise", "sunset", "spring", "summer", "autumn", "winter")

    fun find(id: String): BuiltInTheme? = all.firstOrNull { it.spec.id == id }

    /** Imported themes may not use these ids ("default" was the id of the built-in pair in development). */
    /**
     * The id themes used before the built-ins existed; no theme file may use it. A file with a
     * built-in id is allowed: it overrides that built-in until removed (user decision 2026-12-29).
     */
    const val LEGACY_DEFAULT_ID = "default"
}

private val Dark = ThemeSpec(format = THEME_FORMAT, id = "dark", name = "Dark", nameVi = "Tối", dark = ThemeVariant())
private val Light = ThemeSpec(format = THEME_FORMAT, id = "light", name = "Light", nameVi = "Sáng", light = ThemeVariant())

private val Sunrise = ThemeSpec(
    format = THEME_FORMAT,
    id = "sunrise",
    name = "Sunrise", nameVi = "Bình minh",
    dark = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFF1A1418),
            "surface" to Color(0xFF261D24),
            "surfaceHigh" to Color(0xFF32262F),
            "border" to Color(0xFF4A3843),
            "primary" to Color(0xFFE2604E),
            "active" to Color(0xFFFFB38A),
            "text" to Color(0xFFFBF3EF),
            "textSecondary" to Color(0xFFB8A2A8),
            "favorite" to Color(0xFFFF7A9A),
            "success" to Color(0xFF6CC79A),
            "warning" to Color(0xFFF5C26B),
            "error" to Color(0xFFFF7B6E),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFFE2604E), Color(0xFF9C3A2E)),
            "video" to TileColors(Color(0xFFD9477A), Color(0xFF8E2A55)),
            "audio" to TileColors(Color(0xFFE8913A), Color(0xFFA35A1C)),
            "favorites" to TileColors(Color(0xFFC9506A), Color(0xFF7A2840)),
            "playlists" to TileColors(Color(0xFF8E5BC9), Color(0xFF5B3A8F)),
            "stats" to TileColors(Color(0xFFD9A23A), Color(0xFF8F6418)),
        ),
        heroGradient = listOf(Color(0xFF2B2A5C), Color(0xFFB8566E), Color(0xFFF2A65A)),
    ),
    light = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFFFFF4EC),
            "surface" to Color(0xFFFFFFFF),
            "surfaceHigh" to Color(0xFFFBE4D6),
            "border" to Color(0xFFEBCBB8),
            "primary" to Color(0xFFC9483A),
            "active" to Color(0xFFA83B2C),
            "text" to Color(0xFF2A1712),
            "textSecondary" to Color(0xFF6E5249),
            "favorite" to Color(0xFFC8335C),
            "success" to Color(0xFF23845A),
            "warning" to Color(0xFF9A5A00),
            "error" to Color(0xFFC0322A),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFFE2604E), Color(0xFF9C3A2E)),
            "video" to TileColors(Color(0xFFD9477A), Color(0xFF8E2A55)),
            "audio" to TileColors(Color(0xFFE8913A), Color(0xFFA35A1C)),
            "favorites" to TileColors(Color(0xFFC9506A), Color(0xFF7A2840)),
            "playlists" to TileColors(Color(0xFF8E5BC9), Color(0xFF5B3A8F)),
            "stats" to TileColors(Color(0xFFD9A23A), Color(0xFF8F6418)),
        ),
        heroGradient = listOf(Color(0xFF2B2A5C), Color(0xFFB8566E), Color(0xFFF2A65A)),
    ),
)

private val Sunset = ThemeSpec(
    format = THEME_FORMAT,
    id = "sunset",
    name = "Sunset", nameVi = "Hoàng hôn",
    dark = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFF140E12),
            "surface" to Color(0xFF221820),
            "surfaceHigh" to Color(0xFF2E2129),
            "border" to Color(0xFF45323D),
            "primary" to Color(0xFFE0703A),
            "onPrimary" to Color(0xFF1A0E08),
            "active" to Color(0xFFFFAA70),
            "text" to Color(0xFFF8EEF0),
            "textSecondary" to Color(0xFFB49FA8),
            "favorite" to Color(0xFFFF7A94),
            "success" to Color(0xFF6CC79A),
            "warning" to Color(0xFFF5C26B),
            "error" to Color(0xFFFF7B6E),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFFE0703A), Color(0xFF8F3A1C)),
            "video" to TileColors(Color(0xFFC9405A), Color(0xFF7A2238)),
            "audio" to TileColors(Color(0xFFC9506A), Color(0xFF7A2840)),
            "favorites" to TileColors(Color(0xFFE89A3A), Color(0xFF9C5A13)),
            "playlists" to TileColors(Color(0xFF7A4BA8), Color(0xFF4A2A70)),
            "stats" to TileColors(Color(0xFFB8566E), Color(0xFF6E2A44)),
        ),
        heroGradient = listOf(Color(0xFF2A1436), Color(0xFF8E3A59), Color(0xFFE0703A)),
    ),
    light = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFFFDF1EA),
            "surface" to Color(0xFFFFFFFF),
            "surfaceHigh" to Color(0xFFF6DFD2),
            "border" to Color(0xFFE5C3B2),
            "primary" to Color(0xFFB9471A),
            "active" to Color(0xFF9C3D16),
            "text" to Color(0xFF2B1610),
            "textSecondary" to Color(0xFF6A4A3E),
            "favorite" to Color(0xFFC8335C),
            "success" to Color(0xFF23845A),
            "warning" to Color(0xFF9A5A00),
            "error" to Color(0xFFC0322A),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFFE0703A), Color(0xFF8F3A1C)),
            "video" to TileColors(Color(0xFFC9405A), Color(0xFF7A2238)),
            "audio" to TileColors(Color(0xFFC9506A), Color(0xFF7A2840)),
            "favorites" to TileColors(Color(0xFFE89A3A), Color(0xFF9C5A13)),
            "playlists" to TileColors(Color(0xFF7A4BA8), Color(0xFF4A2A70)),
            "stats" to TileColors(Color(0xFFB8566E), Color(0xFF6E2A44)),
        ),
        heroGradient = listOf(Color(0xFF2A1436), Color(0xFF8E3A59), Color(0xFFE0703A)),
    ),
)

private val Spring = ThemeSpec(
    format = THEME_FORMAT,
    id = "spring",
    name = "Spring", nameVi = "Mùa xuân",
    dark = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFF0F1712),
            "surface" to Color(0xFF18231C),
            "surfaceHigh" to Color(0xFF213027),
            "border" to Color(0xFF2F4236),
            "primary" to Color(0xFF2F9A5E),
            "active" to Color(0xFF8EE0A8),
            "text" to Color(0xFFEEF7F0),
            "textSecondary" to Color(0xFF9DB3A5),
            "favorite" to Color(0xFFF59AC0),
            "success" to Color(0xFF7FD69B),
            "warning" to Color(0xFFF1C76C),
            "error" to Color(0xFFF27C7C),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFF2F9A5E), Color(0xFF1C6B3D)),
            "video" to TileColors(Color(0xFFD9628E), Color(0xFF8E3A5C)),
            "audio" to TileColors(Color(0xFF5AAE3A), Color(0xFF35701F)),
            "favorites" to TileColors(Color(0xFFE07AA0), Color(0xFF9C4468)),
            "playlists" to TileColors(Color(0xFF8A6BD0), Color(0xFF56409A)),
            "stats" to TileColors(Color(0xFF2E9C9A), Color(0xFF1A6664)),
        ),
        heroGradient = listOf(Color(0xFF1F5C45), Color(0xFF4E8A5E), Color(0xFFC9708E)),
    ),
    light = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFFF1F8F0),
            "surface" to Color(0xFFFFFFFF),
            "surfaceHigh" to Color(0xFFE1F0E2),
            "border" to Color(0xFFC3DCC6),
            "primary" to Color(0xFF2A7F50),
            "active" to Color(0xFF1F6E42),
            "text" to Color(0xFF13261A),
            "textSecondary" to Color(0xFF4F6656),
            "favorite" to Color(0xFFC43B78),
            "success" to Color(0xFF23845A),
            "warning" to Color(0xFF9A5A00),
            "error" to Color(0xFFC0322A),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFF2F9A5E), Color(0xFF1C6B3D)),
            "video" to TileColors(Color(0xFFD9628E), Color(0xFF8E3A5C)),
            "audio" to TileColors(Color(0xFF5AAE3A), Color(0xFF35701F)),
            "favorites" to TileColors(Color(0xFFE07AA0), Color(0xFF9C4468)),
            "playlists" to TileColors(Color(0xFF8A6BD0), Color(0xFF56409A)),
            "stats" to TileColors(Color(0xFF2E9C9A), Color(0xFF1A6664)),
        ),
        heroGradient = listOf(Color(0xFF1F5C45), Color(0xFF4E8A5E), Color(0xFFC9708E)),
    ),
)

private val Summer = ThemeSpec(
    format = THEME_FORMAT,
    id = "summer",
    name = "Summer", nameVi = "Mùa hè",
    dark = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFF0C1519),
            "surface" to Color(0xFF142229),
            "surfaceHigh" to Color(0xFF1C2E36),
            "border" to Color(0xFF2A424D),
            "primary" to Color(0xFF0E8E9B),
            "active" to Color(0xFF5FD8E6),
            "text" to Color(0xFFEEF8FA),
            "textSecondary" to Color(0xFF97B2BA),
            "favorite" to Color(0xFFFF8A65),
            "success" to Color(0xFF5FD3A0),
            "warning" to Color(0xFFFFC857),
            "error" to Color(0xFFFF7B6E),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFF0E8E9B), Color(0xFF08575F)),
            "video" to TileColors(Color(0xFFE0603A), Color(0xFF9C3A1C)),
            "audio" to TileColors(Color(0xFF1F8FD0), Color(0xFF125A88)),
            "favorites" to TileColors(Color(0xFFE89A2A), Color(0xFFA0600F)),
            "playlists" to TileColors(Color(0xFF5A6BD0), Color(0xFF36409A)),
            "stats" to TileColors(Color(0xFF20A07A), Color(0xFF106A4F)),
        ),
        heroGradient = listOf(Color(0xFF0B4F6C), Color(0xFF0E7E9B), Color(0xFFE0A030)),
    ),
    light = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFFEEF8FB),
            "surface" to Color(0xFFFFFFFF),
            "surfaceHigh" to Color(0xFFDDF0F5),
            "border" to Color(0xFFBCDCE5),
            "primary" to Color(0xFF0A7480),
            "active" to Color(0xFF086A75),
            "text" to Color(0xFF0F2228),
            "textSecondary" to Color(0xFF4A6670),
            "favorite" to Color(0xFFD4503A),
            "success" to Color(0xFF1E8257),
            "warning" to Color(0xFF9A5A00),
            "error" to Color(0xFFC0322A),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFF0E8E9B), Color(0xFF08575F)),
            "video" to TileColors(Color(0xFFE0603A), Color(0xFF9C3A1C)),
            "audio" to TileColors(Color(0xFF1F8FD0), Color(0xFF125A88)),
            "favorites" to TileColors(Color(0xFFE89A2A), Color(0xFFA0600F)),
            "playlists" to TileColors(Color(0xFF5A6BD0), Color(0xFF36409A)),
            "stats" to TileColors(Color(0xFF20A07A), Color(0xFF106A4F)),
        ),
        heroGradient = listOf(Color(0xFF0B4F6C), Color(0xFF0E7E9B), Color(0xFFE0A030)),
    ),
)

private val Autumn = ThemeSpec(
    format = THEME_FORMAT,
    id = "autumn",
    name = "Autumn", nameVi = "Mùa thu",
    dark = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFF16110C),
            "surface" to Color(0xFF221A13),
            "surfaceHigh" to Color(0xFF2E2319),
            "border" to Color(0xFF463526),
            "primary" to Color(0xFFB85E18),
            "active" to Color(0xFFF2A65A),
            "text" to Color(0xFFF8F1E8),
            "textSecondary" to Color(0xFFB5A390),
            "favorite" to Color(0xFFE86A6A),
            "success" to Color(0xFF8CC77A),
            "warning" to Color(0xFFF2C15C),
            "error" to Color(0xFFFF7B6E),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFFB85E18), Color(0xFF7A3A0C)),
            "video" to TileColors(Color(0xFFA83A2A), Color(0xFF6A2014)),
            "audio" to TileColors(Color(0xFF8C8A2A), Color(0xFF5A5814)),
            "favorites" to TileColors(Color(0xFFD9892A), Color(0xFF94560F)),
            "playlists" to TileColors(Color(0xFF8A4A6E), Color(0xFF5A2A44)),
            "stats" to TileColors(Color(0xFF9C6A3A), Color(0xFF64401C)),
        ),
        heroGradient = listOf(Color(0xFF3B1F14), Color(0xFF7A3418), Color(0xFFC27A28)),
    ),
    light = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFFFBF4EA),
            "surface" to Color(0xFFFFFFFF),
            "surfaceHigh" to Color(0xFFF3E4CF),
            "border" to Color(0xFFE2CBAE),
            "primary" to Color(0xFFA14E18),
            "active" to Color(0xFF8C4314),
            "text" to Color(0xFF2A1C10),
            "textSecondary" to Color(0xFF6B5440),
            "favorite" to Color(0xFFB83A3A),
            "success" to Color(0xFF3F7A2E),
            "warning" to Color(0xFF8F5A00),
            "error" to Color(0xFFB8322A),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFFB85E18), Color(0xFF7A3A0C)),
            "video" to TileColors(Color(0xFFA83A2A), Color(0xFF6A2014)),
            "audio" to TileColors(Color(0xFF8C8A2A), Color(0xFF5A5814)),
            "favorites" to TileColors(Color(0xFFD9892A), Color(0xFF94560F)),
            "playlists" to TileColors(Color(0xFF8A4A6E), Color(0xFF5A2A44)),
            "stats" to TileColors(Color(0xFF9C6A3A), Color(0xFF64401C)),
        ),
        heroGradient = listOf(Color(0xFF3B1F14), Color(0xFF7A3418), Color(0xFFC27A28)),
    ),
)

private val Winter = ThemeSpec(
    format = THEME_FORMAT,
    id = "winter",
    name = "Winter", nameVi = "Mùa đông",
    dark = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFF0E1318),
            "surface" to Color(0xFF172029),
            "surfaceHigh" to Color(0xFF202B36),
            "border" to Color(0xFF2F3D4B),
            "primary" to Color(0xFF3F84B8),
            "active" to Color(0xFFA8D8F0),
            "text" to Color(0xFFF2F7FB),
            "textSecondary" to Color(0xFF9FB0BF),
            "favorite" to Color(0xFFE58FB0),
            "success" to Color(0xFF6CC7A6),
            "warning" to Color(0xFFEFC56E),
            "error" to Color(0xFFF28080),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFF3F84B8), Color(0xFF25547A)),
            "video" to TileColors(Color(0xFF6A6FC0), Color(0xFF40448A)),
            "audio" to TileColors(Color(0xFF3A9CA8), Color(0xFF226670)),
            "favorites" to TileColors(Color(0xFFB86A92), Color(0xFF7A3E5E)),
            "playlists" to TileColors(Color(0xFF5A7A9C), Color(0xFF3A5068)),
            "stats" to TileColors(Color(0xFF4A8C8C), Color(0xFF2C5A5A)),
        ),
        heroGradient = listOf(Color(0xFF1B2A41), Color(0xFF3E5C76), Color(0xFF7FA3C2)),
    ),
    light = ThemeVariant(
        colors = mapOf(
            "background" to Color(0xFFF2F6FA),
            "surface" to Color(0xFFFFFFFF),
            "surfaceHigh" to Color(0xFFE3EBF3),
            "border" to Color(0xFFC9D6E3),
            "primary" to Color(0xFF2F6E9E),
            "active" to Color(0xFF245A84),
            "text" to Color(0xFF111D28),
            "textSecondary" to Color(0xFF4E5F6E),
            "favorite" to Color(0xFFB83C6E),
            "success" to Color(0xFF1E7A55),
            "warning" to Color(0xFF8F5A00),
            "error" to Color(0xFFB8322A),
        ),
        homeTiles = mapOf(
            "allMedia" to TileColors(Color(0xFF3F84B8), Color(0xFF25547A)),
            "video" to TileColors(Color(0xFF6A6FC0), Color(0xFF40448A)),
            "audio" to TileColors(Color(0xFF3A9CA8), Color(0xFF226670)),
            "favorites" to TileColors(Color(0xFFB86A92), Color(0xFF7A3E5E)),
            "playlists" to TileColors(Color(0xFF5A7A9C), Color(0xFF3A5068)),
            "stats" to TileColors(Color(0xFF4A8C8C), Color(0xFF2C5A5A)),
        ),
        heroGradient = listOf(Color(0xFF1B2A41), Color(0xFF3E5C76), Color(0xFF7FA3C2)),
    ),
)
