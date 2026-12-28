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

private fun CarPalette.scheme(): ColorScheme {
    val base = if (isLight) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primary,
        onPrimaryContainer = onPrimary,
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

/**
 * P05-04: [palette] is the built-in Dark/Light one or a variant of an imported theme (docs/10),
 * picked by MainActivity from the theme setting and Dark / Light / Auto.
 */
@Composable
fun CarMediaTheme(palette: CarPalette = DarkPalette, images: ThemeImages = ThemeImages.None, lightMode: Boolean = palette.isLight, fontScale: Float = 1f, content: @Composable () -> Unit) {
    // Publish after composition; reading CarColors afterwards recomposes everything once.
    SideEffect {
        if (CarColors.palette != palette) CarColors.palette = palette
        if (CarColors.images != images) CarColors.images = images
        if (CarColors.lightMode != lightMode) CarColors.lightMode = lightMode
    }
    val scheme = remember(palette) { palette.scheme() }
    // P06-01 (A4): Settings › Hiển thị › Cỡ chữ scales sp text on top of the system font scale.
    val base = LocalDensity.current
    val density = remember(base, fontScale) { Density(base.density, base.fontScale * fontScale) }
    CompositionLocalProvider(LocalDensity provides density) {
        MaterialTheme(colorScheme = scheme, typography = CarTypography, content = content)
    }
}
