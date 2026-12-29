package com.carmedia.player.ui.folder

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.storage.SourceKind
import com.carmedia.player.ui.components.Breadcrumb
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.Cell
import com.carmedia.player.ui.components.ExtensionBadge
import com.carmedia.player.ui.components.MediaActions
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaThumbnail
import com.carmedia.player.ui.components.MenuButton
import com.carmedia.player.ui.components.SortHeader
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.TableCheckbox
import com.carmedia.player.ui.components.TreeRow
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.itemBackground
import com.carmedia.player.ui.theme.Dimens

/** P04-05 Folders (design_UI/Folder Browser.png). */
@Composable
fun FolderScreen(vm: FolderViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val actions = rememberMediaActions()
    MediaActionsDialogs(actions)
    val compact = LocalConfiguration.current.screenWidthDp < Dimens.COMPACT_WIDTH_DP
    val loc = ui.location
    BackHandler(ui.selected.isNotEmpty() || (loc != null && loc.path.isNotEmpty())) {
        if (ui.selected.isNotEmpty()) vm.clearSelection() else vm.up()
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(bottom = 8.dp).itemBackground(RoundedCornerShape(Dimens.CornerSmall)).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Folder, null, tint = CarColors.Text, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(14.dp))
            Text(stringResource(R.string.nav_folders), style = MaterialTheme.typography.headlineMedium, color = CarColors.Text)
            Spacer(Modifier.width(24.dp))
            val st = ui.currentStorage
            if (st != null && loc != null) {
                val crumbs = FolderTree.chain(loc.path).map { p ->
                    (if (p.isEmpty()) st.source.label else FolderTree.name(p)) to { vm.open(FolderLocation(loc.storageId, p)) }
                }
                Breadcrumb(crumbs, Modifier.weight(1f))
            }
        }
        if (ui.loading) return@Column
        if (ui.storages.isEmpty()) {
            CarPanel(Modifier.fillMaxSize()) {
                StateView(stringResource(R.string.folder_no_source), icon = Icons.Outlined.FolderOff, detail = stringResource(R.string.folder_no_source_detail))
            }
            return@Column
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
            if (!compact) {
                CarPanel(Modifier.weight(0.3f).fillMaxHeight(), padding = PaddingValues(10.dp)) { TreePane(ui, vm) }
            }
            CarPanel(Modifier.weight(0.7f).fillMaxHeight(), padding = PaddingValues(Dimens.Gutter)) { ContentPane(ui, vm, actions) }
        }
    }
}

@Composable
private fun TreePane(ui: FolderUi, vm: FolderViewModel) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ui.storages.forEach { st ->
            val rootLoc = FolderLocation(st.source.id, "")
            val open = rootLoc in ui.expanded
            item(key = "s${st.source.id}") {
                TreeRow(
                    label = st.source.label,
                    icon = if (st.source.kind == SourceKind.INTERNAL) Icons.Outlined.PhoneAndroid else Icons.Outlined.Usb,
                    iconTint = CarColors.Text,
                    depth = 0,
                    selected = ui.location == rootLoc,
                    expanded = open.takeIf { st.tree.root.children.isNotEmpty() },
                    onClick = { vm.open(rootLoc) },
                    onToggle = { vm.toggleExpanded(rootLoc) },
                    detail = st.tree.root.total.toString(),
                )
            }
            if (open) {
                val visible = ArrayList<Pair<FolderTree.Node, Int>>()
                fun walk(path: String, depth: Int) {
                    st.tree.children(path).forEach { n ->
                        visible += n to depth
                        if (FolderLocation(st.source.id, n.path) in ui.expanded) walk(n.path, depth + 1)
                    }
                }
                walk("", 1)
                items(visible, key = { (n, _) -> "f${st.source.id}/${n.path}" }) { (n, depth) ->
                    val l = FolderLocation(st.source.id, n.path)
                    TreeRow(
                        label = n.name,
                        icon = Icons.Rounded.Folder,
                        depth = depth,
                        selected = ui.location == l,
                        expanded = (l in ui.expanded).takeIf { n.children.isNotEmpty() },
                        onClick = { vm.open(l) },
                        onToggle = { vm.toggleExpanded(l) },
                        detail = n.total.toString(),
                    )
                }
            }
            item(key = "d${st.source.id}") { HorizontalDivider(Modifier.padding(vertical = 4.dp), color = CarColors.Border) }
        }
    }
}

@Composable
private fun ContentPane(ui: FolderUi, vm: FolderViewModel, actions: MediaActions) {
    val loc = ui.location ?: return
    val favorites by actions.vm.favoriteIds.collectAsStateWithLifecycle()
    val hasFiles = ui.files.isNotEmpty()
    // Toolbar, or the selection bar while files are ticked.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ui.selected.isEmpty()) {
            CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.folder_up), vm::up, enabled = loc.path.isNotEmpty())
            CarButton(stringResource(R.string.lib_play_all), { vm.play(0) }, icon = Icons.Rounded.PlayArrow, primary = true, enabled = hasFiles)
            CarButton(stringResource(R.string.menu_add_to_queue), { actions.vm.addToQueue(vm.ids()) }, icon = Icons.AutoMirrored.Outlined.QueueMusic, enabled = hasFiles)
        } else {
            CarIconButton(Icons.Outlined.Close, stringResource(R.string.action_cancel), vm::clearSelection)
            Text(
                pluralStringResource(R.plurals.selected_count, ui.selected.size, ui.selected.size),
                style = MaterialTheme.typography.titleSmall,
                color = CarColors.Text,
            )
            Spacer(Modifier.weight(1f))
            CarButton(stringResource(R.string.menu_play), vm::playSelected, icon = Icons.Rounded.PlayArrow, primary = true)
            CarButton(stringResource(R.string.menu_add_to_queue), { actions.vm.addToQueue(vm.selectedIds()); vm.clearSelection() }, icon = Icons.AutoMirrored.Outlined.QueueMusic)
            CarIconButton(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.menu_add_to_playlist), { actions.pickPlaylistFor = vm.selectedIds() })
            CarIconButton(Icons.Rounded.Favorite, stringResource(R.string.cd_favorite), { actions.vm.setFavorite(vm.selectedIds(), true); vm.clearSelection() }, tint = CarColors.Favorite)
        }
    }
    Spacer(Modifier.height(8.dp))
    if (ui.subfolders.isEmpty() && !hasFiles) {
        StateView(stringResource(R.string.folder_empty), icon = Icons.Outlined.FolderOff)
        return
    }
    // Header
    Row(Modifier.fillMaxWidth().background(CarColors.Control, RoundedCornerShape(Dimens.CornerSmall)).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TableCheckbox(hasFiles && ui.selected.size == ui.files.size, { vm.selectAll(ui.selected.size != ui.files.size) }, enabled = hasFiles)
        Spacer(Modifier.width(THUMB_W + 12.dp))
        SortHeader(stringResource(R.string.folder_col_name), ui.sort == FolderSort.NAME, ui.ascending, { vm.setSort(FolderSort.NAME) }, Modifier.weight(1f))
        Cell(TYPE_W) { SortHeader(stringResource(R.string.folder_col_type), ui.sort == FolderSort.TYPE, ui.ascending, { vm.setSort(FolderSort.TYPE) }) }
        Cell(SIZE_W) { SortHeader(stringResource(R.string.folder_col_size), ui.sort == FolderSort.SIZE, ui.ascending, { vm.setSort(FolderSort.SIZE) }) }
        Cell(DUR_W) { SortHeader(stringResource(R.string.folder_col_duration), ui.sort == FolderSort.DURATION, ui.ascending, { vm.setSort(FolderSort.DURATION) }) }
        Spacer(Modifier.width(48.dp))
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
        items(ui.subfolders, key = { "d" + it.path }) { n ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { vm.open(FolderLocation(loc.storageId, n.path)) }.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(Dimens.TouchMin))
                Box(Modifier.size(width = THUMB_W, height = 50.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Folder, null, tint = CarColors.Folder, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(n.name, style = MaterialTheme.typography.titleSmall, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(pluralStringResource(R.plurals.lib_items, n.total, n.total), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
                Spacer(Modifier.width(48.dp + 12.dp))
            }
            HorizontalDivider(color = CarColors.Border.copy(alpha = 0.5f))
        }
        itemsIndexed(ui.files, key = { _, r -> r.id }) { i, r ->
            FileRow(r, ui.selected, vm, actions, favorites, i)
            HorizontalDivider(color = CarColors.Border.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun FileRow(r: LibraryRow, selected: Set<Long>, vm: FolderViewModel, actions: MediaActions, favorites: Set<Long>, index: Int) {
    val checked = r.id in selected
    val selecting = selected.isNotEmpty()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(if (checked) CarColors.Primary.copy(alpha = 0.22f) else Color.Transparent, RoundedCornerShape(Dimens.CornerSmall))
            .clickable { if (selecting) vm.toggleSelected(r.id) else vm.play(index) }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TableCheckbox(checked, { vm.toggleSelected(r.id) })
        MediaThumbnail(r, Modifier.size(width = THUMB_W, height = 50.dp), showBadges = false, favorite = false)
        Spacer(Modifier.width(12.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(r.fileName, style = MaterialTheme.typography.titleSmall, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (r.id in favorites) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Favorite, null, tint = CarColors.Favorite, modifier = Modifier.size(18.dp))
            }
        }
        Cell(TYPE_W) { ExtensionBadge(r.extension) }
        Cell(SIZE_W) { Text(Formatter.formatShortFileSize(LocalContext.current, r.fileSize), style = MaterialTheme.typography.bodyMedium, color = CarColors.Text, modifier = Modifier.padding(end = 6.dp)) }
        Cell(DUR_W) { Text(r.durationMs?.takeIf { it > 0 }?.let(::formatDuration) ?: "—", style = MaterialTheme.typography.bodyMedium, color = CarColors.Text, modifier = Modifier.padding(end = 6.dp)) }
        MenuButton(actions.menu(r, play = { vm.play(index) }, favorites = favorites))
    }
}

private val THUMB_W = 84.dp
private val TYPE_W = 96.dp
private val SIZE_W = 110.dp
private val DUR_W = 110.dp
