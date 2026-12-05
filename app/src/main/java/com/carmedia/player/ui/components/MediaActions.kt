package com.carmedia.player.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carmedia.player.R
import com.carmedia.player.data.database.dao.FavoriteDao
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.database.dao.PlaylistDao
import com.carmedia.player.data.database.dao.PlaylistSummary
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.ui.player.MediaInfoDialog
import com.carmedia.player.ui.theme.CarColors
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Item actions shared by every media list (P03-02, P04-01/02): queue (PQ-04/05), favorites
 * (FV-01), playlists (PL-02) and the info dialog. Queue changes go through the service.
 */
@HiltViewModel
class MediaActionsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playback: PlaybackStateHolder,
    private val favoriteDao: FavoriteDao,
    private val playlistDao: PlaylistDao,
    private val historyDao: HistoryDao,
    private val registry: StorageRegistry,
) : ViewModel() {
    val favoriteIds: StateFlow<Set<Long>> = favoriteDao.observeIds().map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val playlists: StateFlow<List<PlaylistSummary>> = playlistDao.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun playNext(ids: List<Long>) {
        playback.playNext(ids)
        toast(context.resources.getQuantityString(R.plurals.toast_play_next, ids.size, ids.size))
    }

    fun addToQueue(ids: List<Long>) {
        playback.addToQueue(ids)
        toast(context.resources.getQuantityString(R.plurals.toast_added_queue, ids.size, ids.size))
    }

    fun toggleFavorite(id: Long) = setFavorite(listOf(id), id !in favoriteIds.value)

    fun setFavorite(ids: List<Long>, favorite: Boolean) {
        viewModelScope.launch {
            if (favorite) {
                val now = System.currentTimeMillis()
                favoriteDao.addAll(ids.map { FavoriteEntity(it, now) })
            } else {
                ids.chunked(900).forEach { favoriteDao.removeAll(it) }
            }
        }
    }

    fun addToPlaylist(playlist: PlaylistSummary, ids: List<Long>) {
        viewModelScope.launch {
            playlistDao.append(playlist.id, ids, System.currentTimeMillis())
            toast(context.resources.getQuantityString(R.plurals.toast_added_playlist, ids.size, ids.size, playlist.name))
        }
    }

    fun createPlaylist(name: String, ids: List<Long>) {
        viewModelScope.launch {
            playlistDao.create(name.trim(), ids, System.currentTimeMillis())
            toast(context.getString(R.string.toast_playlist_created, name.trim()))
        }
    }

    fun media(id: Long): Flow<MediaItemEntity?> = historyDao.observeMedia(id)
    fun storageLabel(storageId: Long?): String? = registry.sources.value.firstOrNull { it.id == storageId }?.label

    fun toastUnavailable() = toast(context.getString(R.string.media_unavailable_toast))

    private fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

@Stable
class MediaActions(val vm: MediaActionsViewModel) {
    var infoId by mutableStateOf<Long?>(null)
    var pickPlaylistFor by mutableStateOf<List<Long>?>(null)
    var createPlaylistFor by mutableStateOf<List<Long>?>(null)

    /** The standard ⋮ menu for one media; [extra] goes after the standard entries. */
    @Composable
    fun menu(r: LibraryRow, play: () -> Unit, extra: List<MenuItem> = emptyList(), favorites: Set<Long>): List<MenuItem> {
        val fav = r.id in favorites
        return listOf(
            MenuItem(stringResource(R.string.menu_play), Icons.Rounded.PlayArrow, enabled = r.available, onClick = play),
            MenuItem(stringResource(R.string.menu_play_next), Icons.AutoMirrored.Outlined.PlaylistPlay, enabled = r.available) { vm.playNext(listOf(r.id)) },
            MenuItem(stringResource(R.string.menu_add_to_queue), Icons.AutoMirrored.Outlined.QueueMusic, enabled = r.available) { vm.addToQueue(listOf(r.id)) },
            MenuItem(
                stringResource(if (fav) R.string.cd_unfavorite else R.string.cd_favorite),
                if (fav) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
            ) { vm.toggleFavorite(r.id) },
            MenuItem(stringResource(R.string.menu_add_to_playlist), Icons.AutoMirrored.Outlined.PlaylistAdd) { pickPlaylistFor = listOf(r.id) },
        ) + extra + MenuItem(stringResource(R.string.player_tab_info), Icons.Outlined.Info) { infoId = r.id }
    }
}

@Composable
fun rememberMediaActions(vm: MediaActionsViewModel = hiltViewModel()): MediaActions = remember(vm) { MediaActions(vm) }

/** Dialogs of [MediaActions]; place once per screen. */
@Composable
fun MediaActionsDialogs(actions: MediaActions) {
    val vm = actions.vm
    actions.infoId?.let { id ->
        val media by remember(id) { vm.media(id) }.collectAsStateWithLifecycle(null)
        MediaInfoDialog(media, vm.storageLabel(media?.storageId)) { actions.infoId = null }
    }
    actions.pickPlaylistFor?.let { ids ->
        val playlists by vm.playlists.collectAsStateWithLifecycle()
        PlaylistPickerDialog(
            playlists = playlists,
            onPick = { vm.addToPlaylist(it, ids); actions.pickPlaylistFor = null },
            onCreate = { actions.pickPlaylistFor = null; actions.createPlaylistFor = ids },
            onDismiss = { actions.pickPlaylistFor = null },
        )
    }
    actions.createPlaylistFor?.let { ids ->
        NameDialog(
            title = stringResource(R.string.playlist_new),
            initial = "",
            confirm = stringResource(R.string.action_create),
            onConfirm = { vm.createPlaylist(it, ids); actions.createPlaylistFor = null },
            onDismiss = { actions.createPlaylistFor = null },
        )
    }
}

@Composable
fun PlaylistPickerDialog(playlists: List<PlaylistSummary>, onPick: (PlaylistSummary) -> Unit, onCreate: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarColors.SurfaceHigh,
        title = { Text(stringResource(R.string.menu_add_to_playlist), color = CarColors.Text) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item {
                    PickerRow(Icons.Outlined.Add, stringResource(R.string.playlist_new), null, onCreate)
                }
                items(playlists, key = { it.id }) { p ->
                    PickerRow(
                        Icons.AutoMirrored.Outlined.QueueMusic,
                        p.name,
                        pluralStringResource(R.plurals.lib_items, p.count, p.count),
                    ) { onPick(p) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun PickerRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = CarColors.Text)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary) }
        }
    }
}

/** Single text input (new / rename playlist, new folder, rename file). Blank input can't be confirmed. */
@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    error: String? = null,
    validate: (String) -> Boolean = { it.isNotBlank() },
    onTextChange: (String) -> Unit = {},
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarColors.SurfaceHigh,
        title = { Text(title, color = CarColors.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; onTextChange(it.trim()) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CarColors.Text,
                        unfocusedTextColor = CarColors.Text,
                        cursorColor = CarColors.Active,
                        focusedBorderColor = CarColors.Active,
                        unfocusedBorderColor = CarColors.Border,
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CarColors.Error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = validate(text.trim())) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Yes/no confirmation; [destructive] colours the confirm button red (T17). */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarColors.SurfaceHigh,
        title = { Text(title, color = CarColors.Text) },
        text = { Text(text, color = CarColors.TextSecondary, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirm, color = if (destructive) CarColors.Error else CarColors.Active) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
