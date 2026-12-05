package com.carmedia.player.ui.files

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.data.fileops.ConflictPolicy
import com.carmedia.player.data.fileops.FileNames
import com.carmedia.player.data.fileops.FsEntry
import com.carmedia.player.ui.components.NameDialog
import com.carmedia.player.ui.theme.CarColors

@Composable
fun FileDialogs(
    vm: FileManagerViewModel,
    ui: FileManagerUi,
    renaming: FsEntry?,
    onRenameDone: () -> Unit,
    creating: Boolean,
    onCreateDone: () -> Unit,
    picking: Pair<Boolean, List<String>>?,
    onPickDone: () -> Unit,
) {
    renaming?.let { e ->
        ValidatedNameDialog(
            title = stringResource(R.string.files_rename),
            initial = e.name,
            confirm = stringResource(R.string.action_save),
            taken = ui.entries.map { it.name }.toSet() - e.name,
            onConfirm = { vm.rename(e, it); onRenameDone() },
            onDismiss = onRenameDone,
        )
    }
    if (creating) {
        ValidatedNameDialog(
            title = stringResource(R.string.files_new_folder),
            initial = "",
            confirm = stringResource(R.string.action_create),
            taken = ui.entries.map { it.name }.toSet(),
            onConfirm = { vm.mkdir(it); onCreateDone() },
            onDismiss = onCreateDone,
        )
    }
    val deleting by vm.deleting.collectAsStateWithLifecycle()
    deleting?.let { DeleteDialog(it, onConfirm = vm::confirmDelete, onDismiss = { vm.deleting.value = null }) }
    val conflict by vm.conflict.collectAsStateWithLifecycle()
    conflict?.let { ConflictDialog(it, vm::resolveConflict) }
    picking?.let { (move, paths) ->
        DestinationPicker(
            vm = vm,
            ui = ui,
            move = move,
            count = paths.size,
            onPick = { target -> vm.transfer(move, paths, target); onPickDone() },
            onDismiss = onPickDone,
        )
    }
}

/** Rename / new folder: FAT-safe names, no clash with an existing entry (never overwrite). */
@Composable
private fun ValidatedNameDialog(title: String, initial: String, confirm: String, taken: Set<String>, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var current by remember { mutableStateOf(initial) }
    val problem = FileNames.validate(current.trim())
    val clash = current.trim() in taken
    val error = when {
        current.isEmpty() -> null
        clash -> stringResource(R.string.files_error_exists)
        problem == FileNames.Problem.FORBIDDEN_CHAR -> stringResource(R.string.files_name_chars)
        problem == FileNames.Problem.TOO_LONG -> stringResource(R.string.files_name_long)
        problem == FileNames.Problem.RESERVED -> stringResource(R.string.files_name_reserved)
        else -> null
    }
    NameDialog(
        title = title,
        initial = initial,
        confirm = confirm,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        error = error,
        validate = { text -> FileNames.validate(text) == null && text !in taken && text != initial },
        onTextChange = { current = it },
    )
}

/** P04-08: a physical delete says exactly what goes, and what it takes with it (T17). */
@Composable
private fun DeleteDialog(q: DeleteQuestion, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarColors.SurfaceHigh,
        icon = { Icon(Icons.Outlined.Warning, null, tint = CarColors.Error) },
        title = { Text(stringResource(R.string.files_delete_title), color = CarColors.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val what = buildList {
                    if (q.files > 0) add(pluralStringResource(R.plurals.files_n_files, q.files, q.files))
                    if (q.folders > 0) add(pluralStringResource(R.plurals.files_n_folders, q.folders, q.folders))
                }.joinToString(", ")
                Text(stringResource(R.string.files_delete_text, what), style = MaterialTheme.typography.bodyLarge, color = CarColors.Text)
                if (q.mediaCount > 0) {
                    Text(pluralStringResource(R.plurals.files_delete_media, q.mediaCount, q.mediaCount), style = MaterialTheme.typography.bodyMedium, color = CarColors.TextSecondary)
                }
                if (q.favorites > 0 || q.playlists > 0) {
                    Text(
                        stringResource(R.string.files_delete_refs, q.favorites, q.playlists),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarColors.Warning,
                    )
                }
                Text(stringResource(R.string.files_delete_hint), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.files_delete_confirm), color = CarColors.Error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** FM-10: never overwrite — skip the clashing items or keep both ("name (1)"). */
@Composable
private fun ConflictDialog(q: ConflictQuestion, onResolve: (ConflictPolicy?) -> Unit) {
    AlertDialog(
        onDismissRequest = { onResolve(null) },
        containerColor = CarColors.SurfaceHigh,
        title = { Text(stringResource(R.string.files_conflict_title), color = CarColors.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    pluralStringResource(R.plurals.files_conflict_text, q.names.size, q.names.size),
                    style = MaterialTheme.typography.bodyLarge,
                    color = CarColors.Text,
                )
                q.names.take(5).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (q.names.size > 5) Text("…", color = CarColors.TextSecondary)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onResolve(null) }) { Text(stringResource(R.string.action_cancel)) }
                TextButton(onClick = { onResolve(ConflictPolicy.SKIP) }) { Text(stringResource(R.string.files_conflict_skip)) }
                TextButton(onClick = { onResolve(ConflictPolicy.KEEP_BOTH) }) { Text(stringResource(R.string.files_conflict_keep)) }
            }
        },
    )
}

/** Destination for copy/move: any writable location and folder (cross-volume allowed). */
@Composable
private fun DestinationPicker(
    vm: FileManagerViewModel,
    ui: FileManagerUi,
    move: Boolean,
    count: Int,
    onPick: (FileRef) -> Unit,
    onDismiss: () -> Unit,
) {
    var at by remember { mutableStateOf<FileRef?>(ui.current) }
    var folders by remember { mutableStateOf<List<FsEntry>>(emptyList()) }
    LaunchedEffect(at) { folders = at?.let { vm.folders(it) }.orEmpty() }
    val loc = ui.locations.firstOrNull { it.key == at?.locationKey }
    val canDrop = at != null && loc?.fs != null && loc.readOnly == null
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(0.7f),
        containerColor = CarColors.SurfaceHigh,
        title = {
            Text(
                pluralStringResource(if (move) R.plurals.files_move_to else R.plurals.files_copy_to, count, count),
                color = CarColors.Text,
            )
        },
        text = {
            Column {
                val here = at
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        at = when {
                            here == null -> null
                            here.path == loc?.basePath -> null
                            else -> here.copy(path = FileNames.parent(here.path))
                        }
                    }, enabled = here != null) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, null)
                    }
                    Text(
                        if (here == null || loc == null) stringResource(R.string.files_pick_location) else listOf(locationTitle(loc.storage.label, loc.basePath), here.path.removePrefix(loc.basePath).trim('/')).filter { it.isNotEmpty() }.joinToString(" › "),
                        style = MaterialTheme.typography.titleSmall,
                        color = CarColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LazyColumn(Modifier.heightIn(min = 200.dp, max = 420.dp)) {
                    if (here == null) {
                        items(ui.locations.filter { it.fs != null }, key = { it.key }) { l ->
                            PickRow(locationTitle(l.storage.label, l.basePath), if (l.readOnly != null) Icons.Outlined.Lock else Icons.Outlined.Usb, CarColors.Text) {
                                at = FileRef(l.key, l.basePath)
                            }
                        }
                    } else {
                        items(folders, key = { it.path }) { f ->
                            // A folder can't go into itself.
                            val blocked = move && here.locationKey == ui.current?.locationKey && ui.selected.any { FileNames.isSameOrUnder(f.path, it) }
                            if (!blocked) PickRow(f.name, Icons.Rounded.Folder, Color(0xFFF1C14E)) { at = here.copy(path = f.path) }
                        }
                    }
                }
                if (here != null && !canDrop) {
                    Text(stringResource(R.string.files_error_read_only), style = MaterialTheme.typography.bodySmall, color = CarColors.Warning)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { at?.let(onPick) }, enabled = canDrop) {
                Text(stringResource(if (move) R.string.files_move_here else R.string.files_copy_here))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun locationTitle(label: String, basePath: String) = if (basePath.isEmpty()) label else "$label › ${FileNames.name(basePath)}"

@Composable
private fun PickRow(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
