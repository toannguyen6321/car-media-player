package com.carmedia.player.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

private fun CarPalette.scheme(): ColorScheme {
    val base = if (isLight) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primary,
        onPrimaryContainer = Color.White,
        secondary = active,
        onSecondary = background,
        tertiary = favorite,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = textSecondary,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHigh,
        outline = border,
        outlineVariant = border,
        error = error,
    )
}

/** P05-04: [light] comes from [ThemeController] (Dark / Light / Auto day-night). */
@Composable
fun CarMediaTheme(light: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
    val palette = if (light) LightPalette else DarkPalette
    // Publish after composition; reading CarColors afterwards recomposes everything once.
    SideEffect { if (CarColors.palette != palette) CarColors.palette = palette }
    val scheme = remember(palette) { palette.scheme() }
    // P06-01 (A4): Settings › Hiển thị › Cỡ chữ scales sp text on top of the system font scale.
    val base = LocalDensity.current
    val density = remember(base, fontScale) { Density(base.density, base.fontScale * fontScale) }
    CompositionLocalProvider(LocalDensity provides density) {
        MaterialTheme(colorScheme = scheme, typography = CarTypography, content = content)
    }
}
