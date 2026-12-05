package com.carmedia.player.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
fun CarMediaTheme(light: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (light) LightPalette else DarkPalette
    // Publish after composition; reading CarColors afterwards recomposes everything once.
    SideEffect { if (CarColors.palette != palette) CarColors.palette = palette }
    val scheme = remember(palette) { palette.scheme() }
    MaterialTheme(colorScheme = scheme, typography = CarTypography, content = content)
}
