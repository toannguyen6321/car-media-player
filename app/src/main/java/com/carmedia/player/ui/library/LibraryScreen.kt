package com.carmedia.player.ui.library

import com.carmedia.player.ui.keyboard.LocalCarKeyboard
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.GroupRow
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.metadata.MediaThumb
import com.carmedia.player.data.repository.LibraryTab
import com.carmedia.player.data.repository.SortField
import com.carmedia.player.data.repository.TimeRange
import com.carmedia.player.data.settings.ViewMode
import com.carmedia.player.data.storage.MediaFormats
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.FilterDropdown
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaGrid
import com.carmedia.player.ui.components.MediaList
import com.carmedia.player.ui.components.SearchField
import com.carmedia.player.ui.components.Segmented
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import java.text.NumberFormat

/** P02-06 Library (layout follows design_UI/Thu_Vien.png; the item ⋮ menu arrives with Phase 03/04). */
@Composable
fun LibraryScreen(onOpenStorageSettings: () -> Unit, viewModel: LibraryViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshPermission()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermission() }

    CarPanel(Modifier.fillMaxSize(), padding = PaddingValues(horizontal = Dimens.GutterLarge, vertical = Dimens.Gutter)) {
        Header(ui, viewModel)
        Spacer(Modifier.height(12.dp))
        Tabs(ui, viewModel)
        Spacer(Modifier.height(12.dp))
        Filters(ui, viewModel)
        if (ui.scan.running) ScanBanner(ui)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxSize()) {
            when {
                !ui.permissionGranted -> Empty(
                    stringResource(R.string.lib_permission),
                    action = stringResource(R.string.lib_grant) to { permissionLauncher.launch(StoragePermissions.required) },
                )
                else -> Content(ui, viewModel, onOpenStorageSettings)
            }
        }
    }
}

@Composable
private fun Header(ui: LibraryUi, vm: LibraryViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Folder, null, tint = CarColors.Text, modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(14.dp))
        Text(stringResource(R.string.nav_library), style = MaterialTheme.typography.headlineMedium, color = CarColors.Text)
        Spacer(Modifier.weight(1f))
        SearchField(ui.search, vm::setSearch, stringResource(R.string.lib_search_hint), Modifier.width(420.dp))
        Spacer(Modifier.width(16.dp))
        Segmented(
            listOf(
                Triple(Icons.Outlined.GridView, ui.prefs.viewMode == ViewMode.GRID) { vm.setViewMode(ViewMode.GRID) },
                Triple(Icons.AutoMirrored.Outlined.ViewList, ui.prefs.viewMode == ViewMode.LIST) { vm.setViewMode(ViewMode.LIST) },
            ),
        )
    }
}

@Composable
private fun Tabs(ui: LibraryUi, vm: LibraryViewModel) {
    val c = ui.counts
    val nf = remember { NumberFormat.getIntegerInstance() }
    val tabs = listOf(
        Triple(LibraryTab.ALL, R.string.lib_tab_all, c.all) to Icons.Outlined.GridView,
        Triple(LibraryTab.VIDEO, R.string.lib_tab_video, c.video) to Icons.Outlined.Movie,
        Triple(LibraryTab.AUDIO, R.string.lib_tab_audio, c.audio) to Icons.Outlined.MusicNote,
        Triple(LibraryTab.ALBUM, R.string.lib_tab_album, c.albums) to Icons.Outlined.Album,
        Triple(LibraryTab.ARTIST, R.string.lib_tab_artist, c.artists) to Icons.Outlined.Person,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        tabs.forEach { (t, icon) ->
            val (tab, label, count) = t
            val selected = ui.prefs.tab == tab
            val shape = RoundedCornerShape(Dimens.CornerSmall)
            Row(
                Modifier
                    .weight(1f)
                    .height(Dimens.TouchMin)
                    .clip(shape)
                    .background(if (selected) CarColors.Primary else CarColors.SurfaceHigh)
                    .border(1.dp, if (selected) CarColors.Primary else CarColors.Border, shape)
                    .clickable(role = Role.Tab) { vm.selectTab(tab) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, tint = (if (selected) CarColors.OnPrimary else CarColors.Text), modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text("${stringResource(label)} (${nf.format(count)})", style = MaterialTheme.typography.labelLarge, color = (if (selected) CarColors.OnPrimary else CarColors.Text), maxLines = 1)
            }
        }
    }
}

@Composable
private fun Filters(ui: LibraryUi, vm: LibraryViewModel) {
    val keyboard = LocalCarKeyboard.current
    val p = ui.prefs
    val allSources = stringResource(R.string.lib_filter_all_sources)
    val sourceLabel = ui.sources.firstOrNull { it.id == p.storageId }?.label ?: allSources
    val sortLabels = mapOf(
        SortField.NAME to stringResource(R.string.lib_sort_name),
        SortField.DATE_ADDED to stringResource(R.string.lib_sort_date),
        SortField.DURATION to stringResource(R.string.lib_sort_duration),
        SortField.ARTIST to stringResource(R.string.lib_sort_artist),
        SortField.SIZE to stringResource(R.string.lib_sort_size),
    )
    val timeLabels = mapOf(
        TimeRange.ALL to stringResource(R.string.lib_time_all),
        TimeRange.DAYS_7 to stringResource(R.string.lib_time_7),
        TimeRange.DAYS_30 to stringResource(R.string.lib_time_30),
        TimeRange.DAYS_365 to stringResource(R.string.lib_time_365),
    )
    val itemCount = (ui.content as? LibraryContent.Items)?.rows?.size
    Row(verticalAlignment = Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            item { Text(stringResource(R.string.lib_filter), style = MaterialTheme.typography.bodyMedium, color = CarColors.TextSecondary) }
            item {
                FilterDropdown(
                    label = p.extension?.uppercase() ?: stringResource(R.string.lib_filter_all_formats),
                    active = p.extension != null,
                    options = listOf(stringResource(R.string.lib_filter_all_formats) to { vm.setExtension(null) }) +
                        MediaFormats.commonExtensions.map { ext -> ext.uppercase() to { vm.setExtension(ext) } },
                )
            }
            item {
                FilterDropdown(
                    label = sourceLabel,
                    active = p.storageId != null,
                    options = listOf(allSources to { vm.setStorage(null) }) +
                        ui.sources.filter { it.available }.map { s -> s.label to { vm.setStorage(s.id) } },
                )
            }
            item {
                FilterDropdown(
                    label = timeLabels.getValue(p.timeRange),
                    active = p.timeRange != TimeRange.ALL,
                    options = TimeRange.entries.map { r -> timeLabels.getValue(r) to { vm.setTimeRange(r) } },
                )
            }
            item {
                FilterDropdown(
                    label = sortLabels.getValue(p.sortField) + if (p.ascending) " ↑" else " ↓",
                    active = false,
                    icon = Icons.Outlined.Sort,
                    options = SortField.entries.map { f -> sortLabels.getValue(f) to { vm.setSort(f) } },
                )
            }
        }
        if (itemCount != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                pluralStringResource(R.plurals.lib_items, itemCount, NumberFormat.getIntegerInstance().format(itemCount)),
                style = MaterialTheme.typography.bodyMedium,
                color = CarColors.TextSecondary,
            )
            Spacer(Modifier.width(12.dp))
            CarButton(stringResource(R.string.lib_play_all), { keyboard?.close(); vm.playAll() }, icon = Icons.Rounded.PlayArrow, primary = true, enabled = itemCount > 0)
        }
    }
}

@Composable
private fun ScanBanner(ui: LibraryUi) {
    Column(Modifier.padding(top = 10.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = CarColors.Active, trackColor = CarColors.Border)
        Text(
            stringResource(R.string.lib_scanning, ui.scan.storage ?: "", NumberFormat.getIntegerInstance().format(ui.scan.filesFound)),
            style = MaterialTheme.typography.bodySmall,
            color = CarColors.TextSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Content(ui: LibraryUi, vm: LibraryViewModel, onOpenStorageSettings: () -> Unit) {
    val content = ui.content
    val actions = rememberMediaActions()
    val favorites by actions.vm.favoriteIds.collectAsStateWithLifecycle()
    // Picking something to play ends the search: close the in-app keyboard too.
    val keyboard = LocalCarKeyboard.current
    val play = { index: Int -> keyboard?.close(); vm.play(index) }
    val menu = @Composable { index: Int, r: LibraryRow -> actions.menu(r, play = { play(index) }, favorites = favorites) }
    MediaActionsDialogs(actions)
    Column(Modifier.fillMaxSize()) {
        ui.group?.let { g ->
            Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), vm::closeGroup)
                Spacer(Modifier.width(8.dp))
                Text(g.name ?: stringResource(R.string.lib_unknown), style = MaterialTheme.typography.titleLarge, color = CarColors.Text)
            }
        }
        when (content) {
            LibraryContent.Loading -> Unit
            is LibraryContent.Groups ->
                if (content.groups.isEmpty()) EmptyLibrary(ui, vm, onOpenStorageSettings) else GroupGrid(content, vm)
            // New filter/sort/search = new list from the top; scan updates keep the scroll position.
            is LibraryContent.Items -> key(ui.prefs, ui.search, ui.group) {
                when {
                    content.rows.isEmpty() -> EmptyLibrary(ui, vm, onOpenStorageSettings)
                    ui.prefs.viewMode == ViewMode.GRID -> MediaGrid(content.rows, play, menu, favorites)
                    else -> MediaList(content.rows, play, menu, favorites)
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(ui: LibraryUi, vm: LibraryViewModel, onOpenStorageSettings: () -> Unit) {
    val filtered = ui.search.isNotBlank() || ui.prefs.extension != null || ui.prefs.storageId != null || ui.prefs.timeRange != TimeRange.ALL
    when {
        ui.scan.running -> Empty(stringResource(R.string.lib_empty_scanning))
        filtered -> Empty(stringResource(R.string.lib_empty_filtered))
        else -> Empty(
            stringResource(R.string.lib_empty),
            action = stringResource(R.string.lib_rescan) to vm::rescan,
            secondary = stringResource(R.string.lib_open_storage) to onOpenStorageSettings,
        )
    }
}

@Composable
private fun Empty(text: String, action: Pair<String, () -> Unit>? = null, secondary: Pair<String, () -> Unit>? = null) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = CarColors.TextSecondary)
        if (action != null || secondary != null) {
            Spacer(Modifier.height(Dimens.Gutter))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                action?.let { (t, a) -> CarButton(t, a, icon = Icons.Outlined.Refresh, primary = true) }
                secondary?.let { (t, a) -> CarButton(t, a, icon = Icons.Outlined.Folder) }
            }
        }
    }
}

@Composable
private fun GroupGrid(content: LibraryContent.Groups, vm: LibraryViewModel) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
    ) {
        itemsIndexed(content.groups, key = { _, g -> g.name ?: "\u0000unknown" }) { _, g ->
            Column(Modifier.clip(RoundedCornerShape(Dimens.CornerSmall)).clickable { vm.openGroup(content.tab, g.name) }) {
                GroupArt(g, content.tab)
                Spacer(Modifier.height(8.dp))
                Text(g.name ?: stringResource(R.string.lib_unknown), style = MaterialTheme.typography.titleSmall, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pluralStringResource(R.plurals.lib_songs, g.count, g.count), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun GroupArt(g: GroupRow, tab: LibraryTab) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Box(Modifier.fillMaxWidth().aspectRatio(1.25f).clip(shape).background(CarColors.SurfaceHigh), contentAlignment = Alignment.Center) {
        Icon(
            if (tab == LibraryTab.ARTIST) Icons.Outlined.Person else Icons.Outlined.Album,
            null,
            tint = CarColors.TextSecondary,
            modifier = Modifier.size(64.dp),
        )
    }
}

