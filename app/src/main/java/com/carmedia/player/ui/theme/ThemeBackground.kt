package com.carmedia.player.ui.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import coil.compose.rememberAsyncImagePainter

/**
 * Screen background: the background colour, plus the theme's background image (docs/10) under a
 * layer of that colour at `backgroundDim` opacity so text on it stays readable. Used by the song
 * list and the management UI only — not the player, Driving screen or screen saver.
 */
@Composable
fun Modifier.themeBackground(): Modifier {
    val images = CarColors.images
    val base = background(CarColors.Background)
    val file = images.background ?: return base
    val painter = rememberAsyncImagePainter(file)
    return base
        .paint(painter, sizeToIntrinsics = false, contentScale = ContentScale.Crop)
        .background(CarColors.Background.copy(alpha = images.backgroundDim))
}
