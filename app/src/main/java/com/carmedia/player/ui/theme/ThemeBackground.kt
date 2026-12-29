package com.carmedia.player.ui.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil.compose.rememberAsyncImagePainter

/**
 * Screen background, bottom to top: colour, gradient, image at its own opacity (docs/10
 * "background"). Nothing is drawn over the image: readability comes from [itemBackground] and the
 * panel fills. Used by the song list and the management UI only — not the player, Driving screen
 * or screen saver.
 */
@Composable
fun Modifier.themeBackground(): Modifier {
    val images = CarColors.images
    val gradient = CarColors.palette.backgroundGradient
    val base = background(CarColors.Background).then(if (gradient != null) Modifier.background(Brush.verticalGradient(gradient)) else Modifier)
    val file = images.background ?: return base
    val painter = rememberAsyncImagePainter(file)
    return base.paint(painter, sizeToIntrinsics = false, contentScale = ContentScale.Crop, alpha = images.backgroundOpacity)
}

/** True inside a panel or dialog, whose own fill already backs the text. */
val LocalOnPanel = staticCompositionLocalOf { false }

/** Tint of the playing / checked item, over its normal fill. */
const val SELECTED_TINT = 0.22f

/**
 * Fill of one item (song card or row, header group, rail…). Lying directly on the screen
 * background it gets the theme's item fill; inside a panel it stays transparent, so there is only
 * ever one see-through layer between the image and the text. [selected] adds the primary tint.
 */
@Composable
fun Modifier.itemBackground(shape: Shape, selected: Boolean = false): Modifier {
    val fill = if (LocalOnPanel.current) Color.Transparent else CarColors.Item
    return clip(shape)
        .background(fill)
        .then(if (selected) Modifier.background(CarColors.Primary.copy(alpha = SELECTED_TINT)) else Modifier)
}
