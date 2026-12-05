package com.carmedia.player.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carmedia.player.R
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/** Actions of the item ⋮ menu (P03-02). Favorite / playlist / file operations arrive in Phase 04. */
data class MediaMenuActions(
    val play: () -> Unit,
    val playNext: () -> Unit,
    val addToQueue: () -> Unit,
    val info: () -> Unit,
)

@Composable
fun MediaMenuButton(actions: MediaMenuActions, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        CarIconButton(Icons.Outlined.MoreVert, stringResource(R.string.cd_more), { open = true }, size = 48.dp, iconSize = 26.dp)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CarColors.SurfaceHigh) {
            val item = @Composable { label: Int, icon: ImageVector, action: () -> Unit ->
                DropdownMenuItem(
                    text = { Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, color = CarColors.Text) },
                    leadingIcon = { Icon(icon, null, tint = CarColors.Text) },
                    onClick = { open = false; action() },
                    modifier = Modifier.height(Dimens.TouchMin),
                )
            }
            item(R.string.menu_play, Icons.Rounded.PlayArrow, actions.play)
            item(R.string.menu_play_next, Icons.AutoMirrored.Outlined.PlaylistPlay, actions.playNext)
            item(R.string.menu_add_to_queue, Icons.AutoMirrored.Outlined.PlaylistAdd, actions.addToQueue)
            item(R.string.player_tab_info, Icons.Outlined.Info, actions.info)
        }
    }
}
