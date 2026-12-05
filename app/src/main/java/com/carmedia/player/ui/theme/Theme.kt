package com.carmedia.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkScheme = darkColorScheme(
    primary = CarColors.Primary,
    onPrimary = Color.White,
    primaryContainer = CarColors.Primary,
    onPrimaryContainer = Color.White,
    secondary = CarColors.Active,
    onSecondary = CarColors.Background,
    tertiary = CarColors.Favorite,
    background = CarColors.Background,
    onBackground = CarColors.Text,
    surface = CarColors.Surface,
    onSurface = CarColors.Text,
    surfaceVariant = CarColors.SurfaceHigh,
    onSurfaceVariant = CarColors.TextSecondary,
    surfaceContainer = CarColors.Surface,
    surfaceContainerHigh = CarColors.SurfaceHigh,
    surfaceContainerHighest = CarColors.SurfaceHigh,
    outline = CarColors.Border,
    outlineVariant = CarColors.Border,
    error = CarColors.Error,
)

@Composable
fun CarMediaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkScheme, typography = CarTypography, content = content)
}
