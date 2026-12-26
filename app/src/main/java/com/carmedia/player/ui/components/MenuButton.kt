package com.carmedia.player.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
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
fun MenuButton(items: List<MenuItem>, modifier: Modifier = Modifier, icon: ImageVector = Icons.Outlined.MoreVert, description: String? = null) {
    if (items.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        CarIconButton(icon, description ?: stringResource(R.string.cd_more), { open = true }, size = 48.dp, iconSize = 26.dp)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CarColors.SurfaceHigh) {
            items.forEach { item ->
                val color = when {
                    item.destructive -> CarColors.Error
                    item.selected -> CarColors.Active
                    else -> CarColors.Text
                }
                DropdownMenuItem(
                    text = { Text(item.label, style = MaterialTheme.typography.bodyLarge, color = color) },
                    leadingIcon = { Icon(item.icon, null, tint = color) },
                    trailingIcon = if (item.selected) ({ Icon(Icons.Outlined.Check, null, tint = color) }) else null,
                    onClick = { open = false; item.onClick() },
                    enabled = item.enabled,
                    modifier = Modifier.heightIn(min = Dimens.TouchMin).alpha(if (item.enabled) 1f else 0.4f),
                )
            }
        }
    }
}
