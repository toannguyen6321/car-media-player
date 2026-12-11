package com.carmedia.player.ui.components

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import kotlinx.coroutines.delay

private const val HINT_MS = 2_500L

/**
 * A short label above a control, shown on every tap for ~2s so the driver sees what the button
 * did — e.g. "Shuffle: On", "Repeat: This song". [hint] is read while the label is up, so it shows
 * the state after the tap once the player has applied it. Not focusable and does not take
 * touches, so the next tap goes straight to the controls.
 */
@Composable
fun WithHint(hint: String, content: @Composable (showHint: () -> Unit) -> Unit) {
    var requested by remember { mutableLongStateOf(0L) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(requested) {
        if (requested == 0L) return@LaunchedEffect
        visible = true
        delay(HINT_MS)
        visible = false
    }
    Box {
        content { requested = SystemClock.uptimeMillis() }
        if (visible) {
            val gap = with(LocalDensity.current) { 12.dp.roundToPx() }
            Popup(
                popupPositionProvider = remember(gap) { AboveAnchor(gap) },
                properties = PopupProperties(focusable = false, dismissOnBackPress = false, dismissOnClickOutside = false, clippingEnabled = false),
            ) {
                Text(
                    hint,
                    style = MaterialTheme.typography.titleMedium,
                    color = CarColors.Text,
                    modifier = Modifier
                        .background(CarColors.SurfaceHigh, RoundedCornerShape(Dimens.CornerSmall))
                        .border(1.dp, CarColors.Border, RoundedCornerShape(Dimens.CornerSmall))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** Centered above the anchor (below it if there is no room), kept inside the window. */
private class AboveAnchor(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val above = anchorBounds.top - gap - popupContentSize.height
        val y = if (above >= 0) above else anchorBounds.bottom + gap
        return IntOffset(x, y)
    }
}
