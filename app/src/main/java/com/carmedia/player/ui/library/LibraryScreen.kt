package com.carmedia.player.ui.library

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
import com.carmedia.player.ui.player.MediaInfoDialog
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
        SearchField(ui.search, vm::setSearch, Modifier.width(420.dp))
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
private fun SearchField(text: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(
        modifier
            .height(Dimens.TouchMin)
            .clip(shape)
            .background(CarColors.Background)
            .border(1.dp, CarColors.Border, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = CarColors.TextSecondary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text(stringResource(R.string.lib_search_hint), style = MaterialTheme.typography.bodyLarge, color = CarColors.TextSecondary, maxLines = 1)
            }
            BasicTextField(
                value = text,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = CarColors.Text),
                cursorBrush = SolidColor(CarColors.Active),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (text.isNotEmpty()) {
            CarIconButton(Icons.Outlined.Close, stringResource(R.string.lib_search_clear), { onChange("") }, size = 44.dp, iconSize = 22.dp)
        }
    }
}

@Composable
private fun Segmented(items: List<Triple<ImageVector, Boolean, () -> Unit>>) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(Modifier.clip(shape).border(1.dp, CarColors.Border, shape).background(CarColors.SurfaceHigh)) {
        items.forEach { (icon, selected, onClick) ->
            Box(
                Modifier
                    .size(width = 64.dp, height = Dimens.TouchMin)
                    .background(if (selected) CarColors.Primary else Color.Transparent)
                    .clickable(role = Role.Tab, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(26.dp))
            }
        }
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
                Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text("${stringResource(label)} (${nf.format(count)})", style = MaterialTheme.typography.labelLarge, color = CarColors.Text, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Filters(ui: LibraryUi, vm: LibraryViewModel) {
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
                Dropdown(
                    label = p.extension?.uppercase() ?: stringResource(R.string.lib_filter_all_formats),
                    active = p.extension != null,
                    options = listOf(stringResource(R.string.lib_filter_all_formats) to { vm.setExtension(null) }) +
                        MediaFormats.commonExtensions.map { ext -> ext.uppercase() to { vm.setExtension(ext) } },
                )
            }
            item {
                Dropdown(
                    label = sourceLabel,
                    active = p.storageId != null,
                    options = listOf(allSources to { vm.setStorage(null) }) +
                        ui.sources.filter { it.available }.map { s -> s.label to { vm.setStorage(s.id) } },
                )
            }
            item {
                Dropdown(
                    label = timeLabels.getValue(p.timeRange),
                    active = p.timeRange != TimeRange.ALL,
                    options = TimeRange.entries.map { r -> timeLabels.getValue(r) to { vm.setTimeRange(r) } },
                )
            }
            item {
                Dropdown(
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
            CarButton(stringResource(R.string.lib_play_all), { vm.play(0) }, icon = Icons.Rounded.PlayArrow, primary = true, enabled = itemCount > 0)
        }
    }
}

@Composable
private fun Dropdown(label: String, active: Boolean, options: List<Pair<String, () -> Unit>>, icon: ImageVector? = null) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CarColors.Surface,
            border = BorderStroke(1.dp, if (active) CarColors.Active else CarColors.Border),
            modifier = Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.DropdownList) { open = true },
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(label, style = MaterialTheme.typography.labelLarge, color = CarColors.Text, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = CarColors.Text, modifier = Modifier.size(22.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CarColors.SurfaceHigh) {
            options.forEach { (text, action) ->
                DropdownMenuItem(
                    text = { Text(text, style = MaterialTheme.typography.bodyLarge, color = CarColors.Text) },
                    onClick = { open = false; action() },
                    modifier = Modifier.heightIn(min = Dimens.TouchMin),
                )
            }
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
    var infoId by rememberSaveable { mutableStateOf<Long?>(null) }
    val menu = { index: Int, r: LibraryRow ->
        MediaMenuActions(
            play = { vm.play(index) },
            playNext = { vm.playNext(r.id) },
            addToQueue = { vm.addToQueue(r.id) },
            info = { infoId = r.id },
        )
    }
    infoId?.let { id ->
        val media by remember(id) { vm.media(id) }.collectAsStateWithLifecycle(null)
        MediaInfoDialog(media, ui.sources.firstOrNull { it.id == media?.storageId }?.label) { infoId = null }
    }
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
                    ui.prefs.viewMode == ViewMode.GRID -> ItemGrid(content.rows, vm::play, menu)
                    else -> ItemList(content.rows, vm::play, menu)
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
private fun ItemGrid(rows: List<LibraryRow>, onPlay: (Int) -> Unit, menu: (Int, LibraryRow) -> MediaMenuActions) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(210.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
    ) {
        itemsIndexed(rows, key = { _, r -> r.id }) { index, r ->
            Column(Modifier.clip(RoundedCornerShape(Dimens.CornerSmall)).clickable { onPlay(index) }) {
                Thumb(r, Modifier.fillMaxWidth().aspectRatio(16f / 9f), showBadges = true)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(displayTitle(r), style = MaterialTheme.typography.titleSmall, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle(r), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    MediaMenuButton(menu(index, r))
                }
            }
        }
    }
}

@Composable
private fun ItemList(rows: List<LibraryRow>, onPlay: (Int) -> Unit, menu: (Int, LibraryRow) -> MediaMenuActions) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
        itemsIndexed(rows, key = { _, r -> r.id }) { index, r ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.CornerSmall))
                    .clickable { onPlay(index) }
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Thumb(r, Modifier.size(width = 112.dp, height = 63.dp), showBadges = false)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(displayTitle(r), style = MaterialTheme.typography.titleSmall, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(subtitle(r), r.artist, r.album).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                r.durationMs?.takeIf { it > 0 }?.let {
                    Text(formatDuration(it), style = MaterialTheme.typography.labelMedium, color = CarColors.TextSecondary)
                }
                Spacer(Modifier.width(4.dp))
                MediaMenuButton(menu(index, r))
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

@Composable
private fun Thumb(r: LibraryRow, modifier: Modifier, showBadges: Boolean) {
    val isVideo = r.mediaType == MediaType.VIDEO
    Box(modifier.clip(RoundedCornerShape(Dimens.CornerSmall)).background(CarColors.SurfaceHigh)) {
        SubcomposeAsyncImage(
            model = MediaThumb(r.contentUri, r.mediaType, r.fileSize),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = { ThumbPlaceholder(isVideo) },
            error = { ThumbPlaceholder(isVideo) },
        )
        if (showBadges) {
            Box(
                Modifier.align(Alignment.BottomStart).padding(8.dp).size(36.dp).clip(CircleShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (isVideo) Icons.Rounded.PlayArrow else Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            r.durationMs?.takeIf { it > 0 }?.let {
                Text(
                    formatDuration(it),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ThumbPlaceholder(isVideo: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(if (isVideo) Icons.Outlined.Movie else Icons.Outlined.MusicNote, null, tint = CarColors.Border, modifier = Modifier.size(40.dp))
    }
}

/** Title tag, else the file name (ML: fallback filename). */
private fun displayTitle(r: LibraryRow) = r.title?.takeIf { it.isNotBlank() } ?: r.fileName

@Composable
private fun subtitle(r: LibraryRow): String {
    val type = stringResource(if (r.mediaType == MediaType.VIDEO) R.string.lib_tab_video else R.string.lib_tab_audio)
    return "$type • ${Formatter.formatShortFileSize(LocalContext.current, r.fileSize)}"
}
