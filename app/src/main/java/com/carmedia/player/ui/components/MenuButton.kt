package com.carmedia.player.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carmedia.player.R
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/** One ⋮ menu entry (P03-02, P04). [destructive] entries are red; [selected] = the current choice (✓). */
data class MenuItem(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val selected: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun MenuButton(items: List<MenuItem>, modifier: Modifier = Modifier, icon: ImageVector = Icons.Outlined.MoreVert, description: String? = null, iconSize: Dp = 26.dp, textStyle: TextStyle? = null,
    /** Denser rows (40dp, below the 48dp touch minimum by user decision 2026-12-26) and a smaller ✓ — for the Sort list. */
    compact: Boolean = false,
) {
    if (items.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    // The menu is a popup window, which takes its density from its own view, not from
    // CarMediaTheme: re-provide the app's density so the font-size setting applies here too.
    val density = LocalDensity.current
    Box(modifier) {
        CarIconButton(icon, description ?: stringResource(R.string.cd_more), { open = true }, size = 48.dp, iconSize = iconSize)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CarColors.SurfaceHigh) {
            CompositionLocalProvider(LocalDensity provides density) {
                // One width for every row, from the widest label, so a label never wraps
                // (2026-12-28, car screen cut the Sort labels). DropdownMenuItem caps rows at 280dp;
                // an explicit width overrides that cap.
                val style = textStyle ?: MaterialTheme.typography.bodyLarge
                val checkSize = if (compact) 18.dp else 24.dp
                val measurer = rememberTextMeasurer()
                val labelPx = items.maxOf { measurer.measure(it.label, style, softWrap = false, maxLines = 1).size.width }
                // Row: 12 padding + 24 icon + 12 gap + label + 12 gap + ✓ + 12 padding (+ 4 rounding slack).
                val rowWidth = with(density) { labelPx.toDp() } + 12.dp + 24.dp + 12.dp + 12.dp + checkSize + 12.dp + 4.dp
                items.forEach { item ->
                val color = when {
                    item.destructive -> CarColors.Error
                    item.selected -> CarColors.Active
                    else -> CarColors.Text
                }
                DropdownMenuItem(
                    text = { Text(item.label, style = style, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip) },
                    leadingIcon = { Icon(item.icon, null, tint = color) },
                    trailingIcon = if (item.selected) ({ Icon(Icons.Outlined.Check, null, tint = color, modifier = Modifier.size(checkSize)) }) else null,
                    onClick = { open = false; item.onClick() },
                    enabled = item.enabled,
                    // DropdownMenuItem has its own 48dp minimum: a fixed height is needed to go below it.
                    modifier = (if (compact) Modifier.height(40.dp) else Modifier.heightIn(min = Dimens.TouchMin)).width(rowWidth).alpha(if (item.enabled) 1f else 0.4f),
                )
            } }
        }
    }
}
