package com.carmedia.player.ui.playlist

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.database.dao.PlaylistEntryRow
import com.carmedia.player.data.database.dao.PlaylistSummary
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.ConfirmDialog
import com.carmedia.player.ui.components.MediaActions
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaList
import com.carmedia.player.ui.components.MediaThumbnail
import com.carmedia.player.ui.components.MenuButton
import com.carmedia.player.ui.components.MenuItem
import com.carmedia.player.ui.components.NameDialog
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.formatLongDuration
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/** P04-02 Playlists (design_UI/playlist.png): cards left, selected playlist right. */
@Composable
fun PlaylistsScreen(vm: PlaylistsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val actions = rememberMediaActions()
    MediaActionsDialogs(actions)
    val compact = LocalConfiguration.current.screenWidthDp < Dimens.COMPACT_WIDTH_DP
    var showDetail by rememberSaveable { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PlaylistSummary?>(null) }
    var deleting by remember { mutableStateOf<PlaylistSummary?>(null) }

    if (creating) {
        NameDialog(
            title = stringResource(R.string.playlist_new),
            initial = "",
            confirm = stringResource(R.string.action_create),
            onConfirm = { vm.create(it); creating = false; showDetail = true },
            onDismiss = { creating = false },
        )
    }
    renaming?.let { p ->
        NameDialog(
            title = stringResource(R.string.playlist_rename),
            initial = p.name,
            confirm = stringResource(R.string.action_save),
            onConfirm = { vm.rename(p.id, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { p ->
        ConfirmDialog(
            title = stringResource(R.string.playlist_delete_title),
            text = stringResource(R.string.playlist_delete_text, p.name),
            confirm = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = { vm.delete(p.id); deleting = null },
            onDismiss = { deleting = null },
        )
    }
    val cardMenu = @Composable { p: PlaylistSummary ->
        listOf(
            MenuItem(stringResource(R.string.playlist_rename), Icons.Outlined.Edit) { renaming = p },
            MenuItem(stringResource(R.string.playlist_delete_title), Icons.Outlined.Delete, destructive = true) { deleting = p },
        )
    }

    if (compact) {
        BackHandler(showDetail) { showDetail = false }
        if (showDetail && ui.detail != null) {
            DetailPanel(ui, vm, actions, Modifier.fillMaxSize(), onBack = { showDetail = false }, onRename = { renaming = it })
        } else {
            CardsPanel(ui, vm, Modifier.fillMaxSize(), onOpen = { vm.select(it); showDetail = true }, onCreate = { creating = true }, cardMenu = cardMenu)
        }
    } else {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
            CardsPanel(ui, vm, Modifier.weight(0.56f).fillMaxSize(), onOpen = vm::select, onCreate = { creating = true }, cardMenu = cardMenu)
            DetailPanel(ui, vm, actions, Modifier.weight(0.44f).fillMaxSize(), onBack = null, onRename = { renaming = it })
        }
    }
}

@Composable
private fun CardsPanel(
    ui: PlaylistsUi,
    vm: PlaylistsViewModel,
    modifier: Modifier,
    onOpen: (PlaylistSelection) -> Unit,
    onCreate: () -> Unit,
    cardMenu: @Composable (PlaylistSummary) -> List<MenuItem>,
) {
    CarPanel(modifier, padding = PaddingValues(Dimens.Gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = CarColors.Text, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.nav_playlists), style = MaterialTheme.typography.headlineMedium, color = CarColors.Text)
                Text(
                    pluralStringResource(R.plurals.playlist_summary, ui.playlists.size, ui.playlists.size) + " • " +
                        pluralStringResource(R.plurals.lib_items, ui.totalItems, ui.totalItems),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                )
            }
            CarButton(stringResource(R.string.playlist_create), onCreate, icon = Icons.Outlined.Add, primary = true)
        }
        Spacer(Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(260.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            items(ui.playlists, key = { it.id }) { p ->
                val sel = PlaylistSelection.Playlist(p.id)
                PlaylistCard(
                    title = p.name,
                    subtitle = countLine(p.count, p.audioCount, p.videoCount),
                    selected = ui.selection == sel,
                    onClick = { onOpen(sel) },
                    onPlay = { vm.playCard(sel) }.takeIf { p.count > 0 },
                    menu = cardMenu(p),
                ) { mod ->
                    val cover = p.coverUri
                    if (cover != null && p.coverType != null) {
                        MediaThumbnail(coverRow(cover, p.coverType, p.coverSize ?: 0), mod, showBadges = false)
                    } else {
                        Box(mod.background(CarColors.SurfaceHigh), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = CarColors.Border, modifier = Modifier.size(48.dp))
                        }
                    }
                }
            }
            item(key = "favorites") {
                val f = ui.favorites
                PlaylistCard(
                    title = stringResource(R.string.nav_favorites),
                    subtitle = countLine(f.count, f.audio, f.video),
                    selected = ui.selection == PlaylistSelection.Favorites,
                    onClick = { onOpen(PlaylistSelection.Favorites) },
                    onPlay = { vm.playCard(PlaylistSelection.Favorites) }.takeIf { f.count > 0 },
                    menu = emptyList(),
                ) { mod ->
                    Box(
                        mod.background(Brush.linearGradient(listOf(Color(0xFF3B1F4F), Color(0xFF7A2E5C), Color(0xFF2B2F6B)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Favorite, null, tint = CarColors.Favorite, modifier = Modifier.size(56.dp))
                    }
                }
            }
            item(key = "new") { NewPlaylistCard(onCreate) }
        }
    }
}

@Composable
private fun countLine(count: Int, audio: Int, video: Int): String = when {
    count == 0 -> stringResource(R.string.playlist_empty_short)
    video == 0 -> pluralStringResource(R.plurals.playlist_count_audio, count, count)
    audio == 0 -> pluralStringResource(R.plurals.playlist_count_video, count, count)
    else -> pluralStringResource(R.plurals.playlist_count_mixed, count, count, audio, video)
}

private fun coverRow(uri: String, type: com.carmedia.player.core.model.MediaType, size: Long) = LibraryRow(
    id = 0, storageId = 0, contentUri = uri, fileName = "", mediaType = type, extension = "", title = null, artist = null,
    album = null, durationMs = null, fileSize = size, folderPath = "", createdAt = 0, width = null, height = null, available = true,
)

@Composable
private fun PlaylistCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    onPlay: (() -> Unit)?,
    menu: List<MenuItem>,
    cover: @Composable (Modifier) -> Unit,
) {
    val shape = RoundedCornerShape(Dimens.Corner)
    Column(
        Modifier
            .clip(shape)
            .background(CarColors.SurfaceHigh)
            .border(if (selected) 3.dp else 1.dp, if (selected) CarColors.Primary else CarColors.Border, shape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(120.dp)) {
            cover(Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = Dimens.Corner, topEnd = Dimens.Corner)))
            if (onPlay != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA000000))
                        .clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, stringResource(R.string.lib_play_all), tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }
        Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            MenuButton(menu)
            if (menu.isEmpty()) Spacer(Modifier.width(14.dp))
        }
    }
}

@Composable
private fun NewPlaylistCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(Dimens.Corner)
    Column(
        Modifier
            .fillMaxWidth()
            .height(188.dp)
            .clip(shape)
            .drawBehind {
                drawRoundRect(
                    color = CarColors.Border,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                    cornerRadius = CornerRadius(Dimens.Corner.toPx()),
                )
            }
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(56.dp).border(2.dp, CarColors.Active, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Add, null, tint = CarColors.Active, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.playlist_new), style = MaterialTheme.typography.titleSmall, color = CarColors.Text)
    }
}

@Composable
private fun DetailPanel(
    ui: PlaylistsUi,
    vm: PlaylistsViewModel,
    actions: MediaActions,
    modifier: Modifier,
    onBack: (() -> Unit)?,
    onRename: (PlaylistSummary) -> Unit,
) {
    val detail = ui.detail
    val favorites by actions.vm.favoriteIds.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var selecting by remember(detail?.selection) { mutableStateOf(false) }
    var selected by remember(detail?.selection) { mutableStateOf(emptySet<Long>()) }
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(detail?.entries) {
        // Drop selections whose entries are gone.
        val keys = detail?.entries?.map { it.itemId }?.toSet().orEmpty()
        if (!keys.containsAll(selected)) selected = selected intersect keys
    }
    val summary = (detail?.selection as? PlaylistSelection.Playlist)?.let { s -> ui.playlists.firstOrNull { it.id == s.id } }

    if (adding && summary != null) {
        val rows by vm.pickerRows.collectAsStateWithLifecycle(emptyList())
        AddItemsDialog(rows, onAdd = { vm.addItems(summary.id, it); adding = false }, onDismiss = { adding = false })
    }
    if (confirmRemove && detail != null) {
        ConfirmDialog(
            title = stringResource(R.string.playlist_remove_title),
            text = if (detail.isFavorites) {
                pluralStringResource(R.plurals.playlist_unfavorite_text, selected.size, selected.size)
            } else {
                pluralStringResource(R.plurals.playlist_remove_text, selected.size, selected.size, summary?.name ?: "")
            },
            confirm = stringResource(R.string.action_remove),
            destructive = true,
            onConfirm = {
                if (detail.isFavorites) {
                    actions.vm.setFavorite(selected.map { -it }, false)
                } else if (summary != null) {
                    vm.removeItems(summary.id, selected.toList())
                }
                selected = emptySet()
                selecting = false
                confirmRemove = false
            },
            onDismiss = { confirmRemove = false },
        )
    }

    CarPanel(modifier, padding = PaddingValues(Dimens.Gutter)) {
        if (detail == null) return@CarPanel
        val title = if (detail.isFavorites) stringResource(R.string.nav_favorites) else detail.name
        Row(verticalAlignment = Alignment.CenterVertically) {
            onBack?.let { CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), it); Spacer(Modifier.width(8.dp)) }
            Box(Modifier.size(width = 112.dp, height = 63.dp).clip(RoundedCornerShape(Dimens.CornerSmall)).background(CarColors.SurfaceHigh), contentAlignment = Alignment.Center) {
                val first = detail.rows.firstOrNull()
                if (first != null) {
                    MediaThumbnail(first, Modifier.fillMaxSize(), showBadges = false)
                } else {
                    Icon(if (detail.isFavorites) Icons.Outlined.FavoriteBorder else Icons.AutoMirrored.Outlined.QueueMusic, null, tint = CarColors.Border)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    pluralStringResource(R.plurals.lib_items, detail.entries.size, detail.entries.size) +
                        detail.durationMs.takeIf { it > 0 }?.let { " • " + formatLongDuration(it) }.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarColors.TextSecondary,
                )
            }
            val hasItems = detail.entries.isNotEmpty()
            if (!selecting) CarIconButton(Icons.Outlined.Checklist, stringResource(R.string.action_select), { selecting = true }, enabled = hasItems)
            if (summary != null) CarIconButton(Icons.Outlined.Edit, stringResource(R.string.playlist_rename), { onRename(summary) })
        }
        Spacer(Modifier.height(12.dp))
        val hasItems = detail.entries.isNotEmpty()
        if (selecting) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CarIconButton(Icons.Outlined.Close, stringResource(R.string.action_cancel), { selecting = false; selected = emptySet() })
                Text(
                    pluralStringResource(R.plurals.selected_count, selected.size, selected.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = CarColors.Text,
                    modifier = Modifier.weight(1f),
                )
                CarButton(
                    stringResource(if (detail.isFavorites) R.string.cd_unfavorite else R.string.playlist_remove_title),
                    { confirmRemove = true },
                    icon = Icons.Outlined.PlaylistRemove,
                    enabled = selected.isNotEmpty(),
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CarButton(stringResource(R.string.lib_play_all), { if (!vm.playAll(false)) actions.vm.toastUnavailable() }, icon = Icons.Rounded.PlayArrow, primary = true, enabled = hasItems)
                CarButton(stringResource(R.string.playlist_shuffle), { if (!vm.playAll(true)) actions.vm.toastUnavailable() }, icon = Icons.Outlined.Shuffle, enabled = hasItems)
                if (summary != null) CarButton(stringResource(R.string.playlist_add_items), { adding = true }, icon = Icons.Outlined.Add)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (!hasItems) {
            StateView(
                stringResource(if (detail.isFavorites) R.string.fav_empty else R.string.playlist_empty),
                icon = if (detail.isFavorites) Icons.Outlined.FavoriteBorder else Icons.AutoMirrored.Outlined.QueueMusic,
                detail = stringResource(if (detail.isFavorites) R.string.fav_empty_detail else R.string.playlist_empty_detail),
            )
            return@CarPanel
        }
        val entries = detail.entries
        val menu = @Composable { index: Int, r: LibraryRow ->
            val entry = entries[index]
            val extra = if (summary == null) {
                emptyList()
            } else {
                listOf(
                    MenuItem(stringResource(R.string.action_move_up), Icons.Outlined.ArrowUpward, enabled = index > 0) { vm.move(summary.id, entry.itemId, index - 1) },
                    MenuItem(stringResource(R.string.action_move_down), Icons.Outlined.ArrowDownward, enabled = index < entries.size - 1) { vm.move(summary.id, entry.itemId, index + 1) },
                    MenuItem(stringResource(R.string.playlist_remove_title), Icons.Outlined.PlaylistRemove, destructive = true) { vm.removeItems(summary.id, listOf(entry.itemId)) },
                )
            }
            actions.menu(r, play = { if (!vm.playFrom(index)) actions.vm.toastUnavailable() }, extra = extra, favorites = favorites)
        }
        MediaList(
            rows = detail.rows,
            onPlay = { i ->
                if (selecting) {
                    val k = entries[i].itemId
                    selected = if (k in selected) selected - k else selected + k
                } else if (!vm.playFrom(i)) {
                    actions.vm.toastUnavailable()
                }
            },
            menu = menu,
            favorites = if (detail.isFavorites) emptySet() else favorites,
            key = { i, _ -> entries[i].itemId },
            leading = { i, _ -> EntryLeading(i, entries[i], selecting, entries[i].itemId in selected) },
        )
    }
}

@Composable
private fun EntryLeading(index: Int, entry: PlaylistEntryRow, selecting: Boolean, checked: Boolean) {
    if (selecting) {
        Checkbox(checked, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = CarColors.Primary, uncheckedColor = CarColors.TextSecondary))
        Spacer(Modifier.width(8.dp))
    } else {
        Text(
            "${index + 1}",
            style = MaterialTheme.typography.titleSmall,
            color = CarColors.TextSecondary,
            modifier = Modifier.width(36.dp),
        )
    }
}
