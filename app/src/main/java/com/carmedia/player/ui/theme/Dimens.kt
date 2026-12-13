package com.carmedia.player.ui.theme

import androidx.compose.ui.unit.dp

/** Touch targets >= 48dp, prefer 56–72dp (docs/02). */
object Dimens {
    val TouchMin = 56.dp
    val TouchLarge = 72.dp
    // ~10% / ~12% of a 720dp-high window, matching the mockup proportions.
    val TopBarHeight = 72.dp
    val MiniBarHeight = 88.dp

    /** Icon size of EVERY mini-bar button (2026-12-13: same as Play), in a TouchLarge box. */
    val MiniBarIcon = 48.dp

    /** Icon size of every button in the full-screen player controls (same as Play). */
    val PlayerIcon = 60.dp
    val RailItemMax = 64.dp
    val RailItemMin = 48.dp
    val RailWidth = 220.dp
    val RailWidthCompact = 96.dp
    val Gutter = 16.dp
    val GutterLarge = 24.dp
    val Corner = 16.dp
    val CornerSmall = 10.dp

    /** Below this window width the rail collapses to icons (1024×600 class units, T22). */
    const val COMPACT_WIDTH_DP = 1100
}
