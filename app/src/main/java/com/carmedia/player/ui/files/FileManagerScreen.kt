package com.carmedia.player.ui.files

import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.carmedia.player.core.model.FileOperationType
import com.carmedia.player.data.fileops.FileNames
import com.carmedia.player.data.fileops.FsEntry
import com.carmedia.player.data.fileops.FsLocation
import com.carmedia.player.data.fileops.ReadOnlyReason
import com.carmedia.player.data.storage.MediaFormats
import com.carmedia.player.ui.components.Breadcrumb
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.Cell
import com.carmedia.player.ui.components.ExtensionBadge
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaThumbnail
import com.carmedia.player.ui.components.MenuButton
import com.carmedia.player.ui.components.MenuItem
import com.carmedia.player.ui.components.SortHeader
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.TableCheckbox
import com.carmedia.player.ui.components.TreeRow
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.itemBackground
import com.carmedia.player.ui.theme.Dimens
import kotlinx.coroutines.launch

/** P04-07 / P04-08 File manager (design_UI/File Manager.png). */
@Composable
fun FileManagerScreen(onOpenStorageSettings: () -> Unit, vm: FileManagerViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val actions = rememberMediaActions()
    MediaActionsDialogs(actions)
    val scope = rememberCoroutineScope()
    val compact = LocalConfiguration.current.screenWidthDp < Dimens.COMPACT_WIDTH_DP
    var renaming by remember { mutableStateOf<FsEntry?>(null) }
    var creating by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Pair<Boolean, List<String>>?>(null) } // move?, paths
    FileDialogs(
        vm = vm,
        ui = ui,
        renaming = renaming,
        onRenameDone = { renaming = null },
        creating = creating,
        onCreateDone = { creating = false },
        picking = picking,
        onPickDone = { picking = null },
    )
    val cur = ui.current
    val base = ui.location?.basePath
    BackHandler(ui.selected.isNotEmpty() || (cur != null && base != null && cur.path != base)) {
        if (ui.selected.isNotEmpty()) vm.clearSelection() else vm.up()
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(bottom = 8.dp).itemBackground(RoundedCornerShape(Dimens.CornerSmall)).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // Single-line header: the table needs the height more than a subtitle does.
            Icon(Icons.Outlined.FolderCopy, null, tint = CarColors.Text, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.nav_files), style = MaterialTheme.typography.headlineSmall, color = CarColors.Text)
            Spacer(Modifier.width(16.dp))
            Text(
                stringResource(R.string.files_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = CarColors.TextSecondary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (ui.loading) return@Column
        if (ui.locations.isEmpty()) {
            CarPanel(Modifier.fillMaxSize()) {
                StateView(stringResource(R.string.folder_no_source), icon = Icons.Outlined.FolderOff, detail = stringResource(R.string.folder_no_source_detail))
            }
            return@Column
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
            if (!compact) {
                CarPanel(Modifier.weight(0.28f).fillMaxHeight(), padding = PaddingValues(10.dp)) { TreePane(ui, vm) }
            }
            CarPanel(Modifier.weight(0.72f).fillMaxHeight(), padding = PaddingValues(Dimens.Gutter)) {
                ContentPane(
                    ui = ui,
                    vm = vm,
                    onOpenStorageSettings = onOpenStorageSettings,
                    onRename = { renaming = it },
                    onCreate = { creating = true },
                    onTransfer = { move, paths -> picking = move to paths },
                    onAddToPlaylist = { scope.launch { vm.selectedMediaIds().takeIf { it.isNotEmpty() }?.let { actions.pickPlaylistFor = it } } },
                    onFavorite = {
                        scope.launch {
                            val ids = vm.selectedMediaIds()
                            if (ids.isNotEmpty()) actions.vm.setFavorite(ids, true)
                            vm.clearSelection()
                        }
                    },
                )
            }
        }
    }
}

// ---- left: locations tree + volume usage ----

@Composable
private fun TreePane(ui: FileManagerUi, vm: FileManagerViewModel) {
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ui.locations.forEach { loc ->
                val rootRef = FileRef(loc.key, loc.basePath)
                val open = rootRef in ui.expanded
                item(key = loc.key) {
                    TreeRow(
                        label = locationLabel(loc),
                        icon = locationIcon(loc),
                        iconTint = CarColors.Text,
                        depth = 0,
                        selected = ui.current == rootRef,
                        expanded = if (loc.fs == null) null else open,
                        onClick = { vm.open(rootRef) },
                        onToggle = { vm.toggleExpanded(rootRef) },
                        detail = if (loc.readOnly != null) "🔒" else null,
                    )
                }
                if (open) {
                    val visible = ArrayList<Pair<FsEntry, Int>>()
                    fun walk(path: String, depth: Int) {
                        ui.treeChildren[FileRef(loc.key, path)].orEmpty().forEach { e ->
                            visible += e to depth
                            if (FileRef(loc.key, e.path) in ui.expanded) walk(e.path, depth + 1)
                        }
                    }
                    walk(loc.basePath, 1)
                    items(visible, key = { (e, _) -> loc.key + "/" + e.path }) { (e, depth) ->
                        val ref = FileRef(loc.key, e.path)
                        val children = ui.treeChildren[ref]
                        TreeRow(
                            label = e.name,
                            icon = Icons.Rounded.Folder,
                            depth = depth,
                            selected = ui.current == ref,
                            expanded = if (children != null && children.isEmpty()) null else ref in ui.expanded,
                            onClick = { vm.open(ref) },
                            onToggle = { vm.toggleExpanded(ref) },
                        )
                    }
                }
                item(key = loc.key + "#div") { HorizontalDivider(Modifier.padding(vertical = 4.dp), color = CarColors.Border) }
            }
        }
        ui.usage?.let { UsageCard(it) }
    }
}

@Composable
private fun UsageCard(u: Usage) {
    val context = LocalContext.current
    val fraction = if (u.total > 0) (u.used.toFloat() / u.total).coerceIn(0f, 1f) else 0f
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(CarColors.Control, RoundedCornerShape(Dimens.CornerSmall))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.SdStorage, null, tint = CarColors.Text, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text(u.label, style = MaterialTheme.typography.titleSmall, color = CarColors.Text)
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = if (fraction > 0.9f) CarColors.Warning else CarColors.Active,
            trackColor = CarColors.Border,
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                R.string.files_usage,
                Formatter.formatShortFileSize(context, u.used),
                Formatter.formatShortFileSize(context, u.total),
                (fraction * 100).toInt(),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = CarColors.TextSecondary,
        )
    }
}

@Composable
private fun locationLabel(loc: FsLocation): String =
    if (loc.basePath.isEmpty()) loc.storage.label else "${loc.storage.label} › ${FileNames.name(loc.basePath)}"

private fun locationIcon(loc: FsLocation) = when {
    loc.storage.stableKey == "primary" || loc.storage.stableKey.startsWith("internal") -> Icons.Outlined.PhoneAndroid
    else -> Icons.Outlined.Usb
}

// ---- right: breadcrumb, toolbar, table, selection bar ----

@Composable
private fun ContentPane(
    ui: FileManagerUi,
    vm: FileManagerViewModel,
    onOpenStorageSettings: () -> Unit,
    onRename: (FsEntry) -> Unit,
    onCreate: () -> Unit,
    onTransfer: (Boolean, List<String>) -> Unit,
    onAddToPlaylist: () -> Unit,
    onFavorite: () -> Unit,
) {
    val loc = ui.location
    val cur = ui.current
    if (loc == null || cur == null) {
        // Only a MediaStore location: explain how to get file access (T20).
        ReadOnlyBanner(ReadOnlyReason.MEDIA_STORE, onOpenStorageSettings)
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.folder_up), vm::up, enabled = cur.path != loc.basePath)
            val crumbs = buildList {
                var p = cur.path
                val chain = ArrayList<String>()
                while (true) {
                    chain += p
                    if (p == loc.basePath || p.isEmpty()) break
                    p = FileNames.parent(p)
                }
                chain.reversed().forEach { path ->
                    add((if (path == loc.basePath) locationLabel(loc) else FileNames.name(path)) to { vm.open(FileRef(loc.key, path)) })
                }
            }
            Breadcrumb(crumbs, Modifier.weight(1f))
            CarIconButton(Icons.Outlined.Refresh, stringResource(R.string.files_refresh), { vm.refresh() })
        }
        Spacer(Modifier.height(4.dp))
        Toolbar(ui, vm, onRename, onCreate, onTransfer)
        loc.readOnly?.let {
            Spacer(Modifier.height(8.dp))
            ReadOnlyBanner(it, onOpenStorageSettings)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f)) {
            when {
                ui.listError -> StateView(stringResource(R.string.files_cannot_list), icon = Icons.Outlined.FolderOff)
                ui.entries.isEmpty() -> StateView(stringResource(R.string.files_empty_folder), icon = Icons.Outlined.FolderOff)
                else -> Table(ui, vm, onRename, onTransfer)
            }
        }
        if (ui.selected.isNotEmpty()) {
            SelectionBar(ui, vm, onAddToPlaylist, onFavorite)
        }
        ui.progress?.let { ProgressBar(it, vm::cancelOperation) }
    }
}

@Composable
private fun Toolbar(
    ui: FileManagerUi,
    vm: FileManagerViewModel,
    onRename: (FsEntry) -> Unit,
    onCreate: () -> Unit,
    onTransfer: (Boolean, List<String>) -> Unit,
) {
    val sel = ui.selected.toList()
    val has = sel.isNotEmpty()
    val busy = ui.progress != null
    val w = ui.writable && !busy
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CarButton(stringResource(R.string.files_copy), { onTransfer(false, sel) }, icon = Icons.Outlined.ContentCopy, enabled = has && !busy)
        CarButton(stringResource(R.string.files_move), { onTransfer(true, sel) }, icon = Icons.AutoMirrored.Outlined.DriveFileMove, enabled = has && w)
        CarButton(stringResource(R.string.files_rename), { ui.selectedEntries.singleOrNull()?.let(onRename) }, icon = Icons.Outlined.DriveFileRenameOutline, enabled = sel.size == 1 && w)
        CarButton(stringResource(R.string.action_delete), { vm.askDelete(sel) }, icon = Icons.Outlined.Delete, enabled = has && w)
        CarButton(stringResource(R.string.files_new_folder), onCreate, icon = Icons.Outlined.CreateNewFolder, enabled = w)
    }
}

@Composable
private fun ReadOnlyBanner(reason: ReadOnlyReason, onOpenStorageSettings: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(CarColors.Warning.copy(alpha = 0.12f), RoundedCornerShape(Dimens.CornerSmall))
            .border(1.dp, CarColors.Warning.copy(alpha = 0.6f), RoundedCornerShape(Dimens.CornerSmall))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Lock, null, tint = CarColors.Warning, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(
                when (reason) {
                    ReadOnlyReason.MEDIA_STORE -> R.string.files_ro_mediastore
                    ReadOnlyReason.VOLUME -> R.string.files_ro_volume
                    ReadOnlyReason.SAF_GRANT -> R.string.files_ro_grant
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = CarColors.Text,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        CarButton(stringResource(R.string.files_ro_action), onOpenStorageSettings)
    }
}

@Composable
private fun Table(ui: FileManagerUi, vm: FileManagerViewModel, onRename: (FsEntry) -> Unit, onTransfer: (Boolean, List<String>) -> Unit) {
    val all = ui.entries.isNotEmpty() && ui.selected.size == ui.entries.size
    Column {
        Row(
            Modifier.fillMaxWidth().background(CarColors.Control, RoundedCornerShape(Dimens.CornerSmall)).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TableCheckbox(all, { vm.selectAll(!all) })
            Spacer(Modifier.width(THUMB_W + 12.dp))
            SortHeader(stringResource(R.string.folder_col_name), ui.sort == FileSort.NAME, ui.ascending, { vm.setSort(FileSort.NAME) }, Modifier.weight(1f))
            Cell(TYPE_W) { SortHeader(stringResource(R.string.folder_col_type), ui.sort == FileSort.TYPE, ui.ascending, { vm.setSort(FileSort.TYPE) }) }
            Cell(SIZE_W) { SortHeader(stringResource(R.string.folder_col_size), ui.sort == FileSort.SIZE, ui.ascending, { vm.setSort(FileSort.SIZE) }) }
            Cell(DATE_W) { SortHeader(stringResource(R.string.files_col_modified), ui.sort == FileSort.MODIFIED, ui.ascending, { vm.setSort(FileSort.MODIFIED) }) }
            Spacer(Modifier.width(48.dp))
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            items(ui.entries, key = { it.path }) { e ->
                EntryRow(e, ui, vm, onRename, onTransfer)
                HorizontalDivider(color = CarColors.Border.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun EntryRow(e: FsEntry, ui: FileManagerUi, vm: FileManagerViewModel, onRename: (FsEntry) -> Unit, onTransfer: (Boolean, List<String>) -> Unit) {
    val context = LocalContext.current
    val checked = e.path in ui.selected
    val media = if (e.isDirectory) null else ui.media[e.name]
    val isMedia = !e.isDirectory && MediaFormats.typeOf(e.name) != null
    val w = ui.writable && ui.progress == null
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(if (checked) CarColors.Primary.copy(alpha = 0.22f) else Color.Transparent, RoundedCornerShape(Dimens.CornerSmall))
            .clickable {
                when {
                    ui.selected.isNotEmpty() -> vm.toggle(e.path)
                    e.isDirectory -> ui.current?.let { vm.open(FileRef(it.locationKey, e.path)) }
                    isMedia -> vm.playFile(e)
                    else -> vm.toggle(e.path)
                }
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TableCheckbox(checked, { vm.toggle(e.path) })
        Box(Modifier.size(width = THUMB_W, height = 46.dp), contentAlignment = Alignment.Center) {
            when {
                e.isDirectory -> Icon(Icons.Rounded.Folder, null, tint = CarColors.Folder, modifier = Modifier.size(38.dp))
                media != null -> MediaThumbnail(media, Modifier.fillMaxSize(), showBadges = false)
                else -> Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, null, tint = CarColors.TextSecondary, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(e.name, style = MaterialTheme.typography.titleSmall, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Cell(TYPE_W) { if (!e.isDirectory) ExtensionBadge(e.name.substringAfterLast('.', "")) }
        Cell(SIZE_W) {
            Text(
                if (e.isDirectory) "" else Formatter.formatShortFileSize(context, e.size),
                style = MaterialTheme.typography.bodyMedium,
                color = CarColors.Text,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Cell(DATE_W) {
            Text(
                if (e.modifiedAt > 0) DateFormat.getDateFormat(context).format(e.modifiedAt) + " " + DateFormat.getTimeFormat(context).format(e.modifiedAt) else "—",
                style = MaterialTheme.typography.bodySmall,
                color = CarColors.TextSecondary,
                maxLines = 1,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        MenuButton(
            listOfNotNull(
                if (isMedia) MenuItem(stringResource(R.string.menu_play), Icons.Rounded.PlayArrow) { vm.playFile(e) } else null,
                MenuItem(stringResource(R.string.files_copy), Icons.Outlined.ContentCopy, enabled = ui.progress == null) { onTransfer(false, listOf(e.path)) },
                MenuItem(stringResource(R.string.files_move), Icons.AutoMirrored.Outlined.DriveFileMove, enabled = w) { onTransfer(true, listOf(e.path)) },
                MenuItem(stringResource(R.string.files_rename), Icons.Outlined.DriveFileRenameOutline, enabled = w) { onRename(e) },
                MenuItem(stringResource(R.string.action_delete), Icons.Outlined.Delete, enabled = w, destructive = true) { vm.askDelete(listOf(e.path)) },
            ),
        )
    }
}

@Composable
private fun SelectionBar(ui: FileManagerUi, vm: FileManagerViewModel, onAddToPlaylist: () -> Unit, onFavorite: () -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(CarColors.Control, RoundedCornerShape(Dimens.CornerSmall))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CarIconButton(Icons.Outlined.Close, stringResource(R.string.action_cancel), vm::clearSelection)
        Text(
            pluralStringResource(R.plurals.files_selected, ui.selected.size, ui.selected.size, Formatter.formatShortFileSize(context, ui.selectedBytes)),
            style = MaterialTheme.typography.titleSmall,
            color = CarColors.Text,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        CarButton(stringResource(R.string.menu_play), { vm.playSelection() }, icon = Icons.Rounded.PlayArrow)
        CarButton(stringResource(R.string.menu_add_to_playlist), onAddToPlaylist, icon = Icons.AutoMirrored.Outlined.PlaylistAdd)
        CarButton(stringResource(R.string.cd_favorite), onFavorite, icon = Icons.Rounded.Favorite)
    }
}

@Composable
private fun ProgressBar(p: com.carmedia.player.data.fileops.OpProgress, onCancel: () -> Unit) {
    val context = LocalContext.current
    val label = stringResource(
        when (p.type) {
            FileOperationType.COPY -> R.string.files_progress_copy
            FileOperationType.MOVE -> R.string.files_progress_move
            FileOperationType.DELETE -> R.string.files_progress_delete
            else -> R.string.files_progress_other
        },
    )
    val fraction = when {
        p.totalBytes > 0 -> p.doneBytes.toFloat() / p.totalBytes
        p.totalItems > 0 -> p.doneItems.toFloat() / p.totalItems
        else -> 0f
    }.coerceIn(0f, 1f)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(CarColors.Primary.copy(alpha = 0.16f), RoundedCornerShape(Dimens.CornerSmall))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "$label ${p.doneItems}/${p.totalItems}" + (p.current?.let { " • $it" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = CarColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(6.dp), color = CarColors.Active, trackColor = CarColors.Border, drawStopIndicator = {})
            if (p.totalBytes > 0) {
                Text(
                    "${Formatter.formatShortFileSize(context, p.doneBytes)} / ${Formatter.formatShortFileSize(context, p.totalBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CarColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        CarButton(stringResource(R.string.action_cancel), onCancel, icon = Icons.Outlined.Close)
    }
}

private val THUMB_W = 76.dp
private val TYPE_W = 90.dp
private val SIZE_W = 100.dp
private val DATE_W = 170.dp
