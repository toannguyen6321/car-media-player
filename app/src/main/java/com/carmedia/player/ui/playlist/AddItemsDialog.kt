package com.carmedia.player.ui.playlist

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.carmedia.player.R
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.ui.components.MediaList
import com.carmedia.player.ui.components.SearchField
import com.carmedia.player.ui.components.matchesSearch
import com.carmedia.player.ui.theme.CarColors
import androidx.compose.runtime.CompositionLocalProvider
import com.carmedia.player.ui.theme.LocalOnPanel

/** P04-02 "Add items": multi-select from the available library, appended in tap order. */
@Composable
fun AddItemsDialog(rows: List<LibraryRow>, onAdd: (List<Long>) -> Unit, onDismiss: () -> Unit) {
    var search by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(listOf<Long>()) }
    val shown = remember(rows, search) { rows.filter { matchesSearch(it, search) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth(0.8f),
        containerColor = CarColors.SurfaceHigh,
        title = { Text(stringResource(R.string.playlist_add_items), color = CarColors.Text) },
        text = {
            Column {
                SearchField(search, { search = it }, stringResource(R.string.playlist_add_search), Modifier.fillMaxWidth(), systemKeyboard = true)
                Spacer(Modifier.height(10.dp))
                // The dialog is opaque: its rows need no fill of their own.
                CompositionLocalProvider(LocalOnPanel provides true) { Column(Modifier.heightIn(max = 460.dp)) {
                    MediaList(
                        rows = shown,
                        onPlay = { i ->
                            val id = shown[i].id
                            picked = if (id in picked) picked - id else picked + id
                        },
                        menu = { _, _ -> emptyList() },
                        leading = { _, r ->
                            Checkbox(r.id in picked, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = CarColors.Primary, uncheckedColor = CarColors.TextSecondary))
                            Spacer(Modifier.width(8.dp))
                        },
                    )
                } }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(picked) }, enabled = picked.isNotEmpty()) {
                Text(stringResource(R.string.action_add) + if (picked.isNotEmpty()) " (${picked.size})" else "")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
