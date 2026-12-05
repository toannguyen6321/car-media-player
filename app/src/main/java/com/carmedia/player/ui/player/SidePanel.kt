package com.carmedia.player.ui.player

import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.hilt.navigation.compose.hiltViewModel
import com.carmedia.player.ui.components.MediaActionsViewModel
import com.carmedia.player.ui.components.MenuButton
import com.carmedia.player.ui.components.MenuItem
import com.carmedia.player.ui.components.NameDialog
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.playback.session.QueueItemUi
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.KeyValueRow
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import java.util.Date

enum class SideTab { QUEUE, INFO }

/** Two-tab header like the mockups' "Danh sách phát | Thông tin". */
@Composable
fun SideTabs(selected: SideTab, onSelect: (SideTab) -> Unit, modifier: Modifier = Modifier, extra: List<Pair<String, ImageVector>> = emptyList(), extraSelected: Int = -1, onExtra: (Int) -> Unit = {}) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(modifier.fillMaxWidth().clip(shape).background(CarColors.SurfaceHigh).border(1.dp, CarColors.Border, shape)) {
        val tabs = extra.mapIndexed { i, (label, icon) -> Triple(label, icon, extraSelected == i) to { onExtra(i) } } +
            listOf(
                Triple(stringResource(R.string.player_tab_queue), Icons.AutoMirrored.Outlined.QueueMusic, extraSelected < 0 && selected == SideTab.QUEUE) to { onSelect(SideTab.QUEUE) },
                Triple(stringResource(R.string.player_tab_info), Icons.Outlined.Info, extraSelected < 0 && selected == SideTab.INFO) to { onSelect(SideTab.INFO) },
            )
        tabs.forEach { (t, onClick) ->
            val (label, icon, active) = t
            Row(
                Modifier
                    .weight(1f)
                    .height(Dimens.TouchMin)
                    .background(if (active) CarColors.Primary else Color.Transparent)
                    .clickable(role = Role.Tab, onClick = onClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, tint = (if (active) CarColors.OnPrimary else CarColors.Text), modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = (if (active) CarColors.OnPrimary else CarColors.Text), maxLines = 1)
            }
        }
    }
}

/** Right-hand panel of the Audio / Video players (A1). */
@Composable
fun SidePanel(ui: NowPlayingUi, vm: NowPlayingViewModel, tab: SideTab, onTab: (SideTab) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        SideTabs(tab, onTab)
        Spacer(Modifier.height(12.dp))
        when (tab) {
            SideTab.QUEUE -> QueuePane(ui, vm, Modifier.weight(1f))
            SideTab.INFO -> InfoPane(ui, Modifier.weight(1f))
        }
    }
}

/** PQ: the queue as the service holds it; selecting an entry never rebuilds it (PQ-03). */
@Composable
fun QueuePane(ui: NowPlayingUi, vm: NowPlayingViewModel, modifier: Modifier = Modifier) {
    var confirmClear by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val actions: MediaActionsViewModel = hiltViewModel()
    if (saving) {
        // P04-03: the queue as a new playlist (duplicates kept, natural order).
        NameDialog(
            title = stringResource(R.string.player_queue_save),
            initial = "",
            confirm = stringResource(R.string.action_create),
            onConfirm = { actions.createPlaylist(it, ui.queue.map { e -> e.mediaId }); saving = false },
            onDismiss = { saving = false },
        )
    }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.player_queue_count, ui.queue.size),
                style = MaterialTheme.typography.titleSmall,
                color = CarColors.Text,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            CarIconButton(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.player_queue_save), { saving = true }, iconSize = 28.dp, enabled = ui.queue.isNotEmpty())
            CarIconButton(Icons.Outlined.DeleteOutline, stringResource(R.string.player_queue_clear), { confirmClear = true }, iconSize = 28.dp, enabled = ui.queue.isNotEmpty())
        }
        if (ui.queue.isEmpty()) {
            StateView(stringResource(R.string.player_queue_empty), icon = Icons.AutoMirrored.Outlined.QueueMusic)
            return@Column
        }
        val state = rememberLazyListState()
        // Bring the playing entry into view when the panel opens / the track changes.
        LaunchedEffect(ui.currentEntryId) {
            val i = ui.queue.indexOfFirst { it.entryId == ui.currentEntryId }
            if (i >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == i }) state.scrollToItem((i - 1).coerceAtLeast(0))
        }
        LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
            itemsIndexed(ui.queue, key = { _, e -> e.entryId }) { i, e ->
                // PQ-07: reorder in the natural order; the current entry may move too (it keeps playing).
                val menu = listOf(
                    MenuItem(stringResource(R.string.action_move_up), Icons.Outlined.ArrowUpward, enabled = i > 0) { vm.moveEntry(e.entryId, i - 1) },
                    MenuItem(stringResource(R.string.action_move_down), Icons.Outlined.ArrowDownward, enabled = i < ui.queue.size - 1) { vm.moveEntry(e.entryId, i + 1) },
                    MenuItem(stringResource(R.string.player_queue_remove), Icons.Outlined.RemoveCircleOutline, destructive = true) { vm.removeEntry(e.entryId) },
                )
                QueueRow(e, current = e.entryId == ui.currentEntryId, playing = ui.player.isPlaying, onClick = { vm.playEntry(e.entryId) }, menu = menu)
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = CarColors.SurfaceHigh,
            title = { Text(stringResource(R.string.player_queue_clear), color = CarColors.Text) },
            text = { Text(stringResource(R.string.player_queue_clear_confirm), color = CarColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearQueue() }, modifier = Modifier.height(Dimens.TouchMin)) {
                    Text(stringResource(R.string.player_queue_clear), color = CarColors.Active)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, modifier = Modifier.height(Dimens.TouchMin)) {
                    Text(stringResource(R.string.action_cancel), color = CarColors.Text)
                }
            },
        )
    }
}

@Composable
private fun QueueRow(e: QueueItemUi, current: Boolean, playing: Boolean, onClick: () -> Unit, menu: List<MenuItem>) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (current) CarColors.Primary.copy(alpha = 0.28f) else Color.Transparent)
            .border(1.dp, if (current) CarColors.Primary else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 88.dp, height = 56.dp).clip(ArtShape)) {
            MediaArt(e.uri, e.type, Modifier.fillMaxSize(), iconSize = 28.dp)
            if (current) {
                Box(Modifier.fillMaxSize().background(Color(0x88000000)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Equalizer, null, tint = if (playing) CarColors.Active else Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                e.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
                color = CarColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            e.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        e.durationMs?.takeIf { it > 0 }?.let {
            Text(formatDuration(it), style = MaterialTheme.typography.labelMedium, color = CarColors.TextSecondary)
        }
        MenuButton(menu)
    }
}

@Composable
fun InfoPane(ui: NowPlayingUi, modifier: Modifier = Modifier) {
    val m = ui.media
    if (m == null) {
        StateView(stringResource(R.string.player_nothing), modifier, icon = Icons.Outlined.Info)
        return
    }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
        MediaInfoRows(m, ui.storageLabel)
    }
}

/** Every known detail of a media row (Info tab, Library ⋮ › Info). Missing tags are skipped. */
@Composable
fun MediaInfoRows(m: MediaItemEntity, storageLabel: String?) {
    val context = LocalContext.current
    val unknown = stringResource(R.string.lib_unknown)
    val rows = buildList {
        add(R.string.info_title to (m.title?.takeIf { it.isNotBlank() } ?: m.fileName))
        if (m.mediaType == MediaType.AUDIO) {
            add(R.string.info_artist to (m.artist ?: unknown))
            add(R.string.info_album to (m.album ?: unknown))
            m.genre?.let { add(R.string.info_genre to it) }
        }
        m.durationMs?.takeIf { it > 0 }?.let { add(R.string.info_duration to formatDuration(it)) }
        add(R.string.info_format to formatLine(m))
        if (m.width != null && m.height != null) add(R.string.info_resolution to "${m.width} × ${m.height}")
        m.sampleRate?.let { add(R.string.info_sample_rate to "$it Hz") }
        add(R.string.info_size to Formatter.formatFileSize(context, m.fileSize))
        add(R.string.info_location to listOfNotNull(storageLabel, "/" + m.relativePath).joinToString(" › "))
        add(R.string.info_modified to DateFormat.getMediumDateFormat(context).format(Date(m.modifiedAt)))
    }
    rows.forEach { (label, value) -> KeyValueRow(stringResource(label), value, labelWidth = 150.dp) }
}

/** "MP3 • 320 kbps" (audio.png). */
fun formatLine(m: MediaItemEntity): String =
    listOfNotNull(m.extension.uppercase().ifEmpty { null }, m.bitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" }).joinToString(" • ")

@Composable
fun MediaInfoDialog(media: MediaItemEntity?, storageLabel: String?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarColors.SurfaceHigh,
        title = { Text(stringResource(R.string.player_tab_info), color = CarColors.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (media != null) MediaInfoRows(media, storageLabel)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(Dimens.TouchMin)) { Text(stringResource(R.string.action_close), color = CarColors.Active) }
        },
    )
}
