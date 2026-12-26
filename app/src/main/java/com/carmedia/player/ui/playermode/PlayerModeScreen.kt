package com.carmedia.player.ui.playermode

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.carmedia.player.ui.keyboard.LocalCarKeyboard
import androidx.compose.ui.unit.Dp
import com.carmedia.player.data.settings.PlayerListSort
import com.carmedia.player.data.settings.PlayerListStyle
import com.carmedia.player.ui.components.MediaGrid
import com.carmedia.player.ui.components.MenuButton
import com.carmedia.player.ui.components.MenuItem
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaListRow
import com.carmedia.player.ui.components.SearchField
import com.carmedia.player.ui.components.StateAction
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.TabButton
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.player.NowPlayingViewModel
import com.carmedia.player.ui.scaffold.MiniPlayerBar
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/**
 * Player mode main screen: no rail and no top bar — tabs + search, the song list, and the
 * now-playing bar. Tapping a song plays the list as shown and opens the full-screen player.
 */
@Composable
fun PlayerModeScreen(
    nowPlaying: NowPlayingViewModel,
    compact: Boolean,
    onOpenNowPlaying: () -> Unit,
    onManage: () -> Unit,
    onDriving: () -> Unit,
    onBackAtRoot: () -> Unit,
    vm: PlayerModeViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val actions = rememberMediaActions()
    val favorites by actions.vm.favoriteIds.collectAsStateWithLifecycle()
    MediaActionsDialogs(actions)
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.refreshPermission() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshPermission() }
    BackHandler { if (!vm.up()) onBackAtRoot() }

    // 2026-12-13 car test: picking a song from the search results left the keyboard up over the
    // player with no way to close it. Close the (in-app) keyboard before opening the player.
    val keyboard = LocalCarKeyboard.current
    // Search is only for finding a song: once one is picked the search closes, so back from the
    // player the full list shows (with the playing song highlighted).
    var searching by rememberSaveable { mutableStateOf(false) }
    val play = { index: Int ->
        keyboard?.close()
        if (vm.play(index)) {
            if (ui.query.isNotEmpty() || searching) {
                vm.setQuery("")
                searching = false
            }
            onOpenNowPlaying()
        } else {
            actions.vm.toastUnavailable()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
    ) {
        // Header: tabs (or the search field while searching) · search · view style · driving · management.
        val searchOpen = searching || ui.query.isNotEmpty()
        val unknown = stringResource(R.string.lib_unknown)
        // What the list (and so the search) is limited to: the opened folder / playlist / artist,
        // else the tab. Shown while searching, since the tabs are hidden then (car test 2026-12-15).
        val scopeLabel = ui.openFolder?.name
            ?: ui.openPlaylist?.name
            ?: ui.openArtist?.let { if (it == PlayerModeViewModel.UNKNOWN_ARTIST) unknown else it }
            ?: stringResource(ui.tab.label)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.GutterLarge, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searchOpen) {
                SearchScope(ui.tab.icon, scopeLabel)
                Spacer(Modifier.width(8.dp))
                SearchField(ui.query, vm::setQuery, stringResource(R.string.pm_search_in, scopeLabel), Modifier.weight(1f), autoOpen = ui.query.isEmpty())
                CarIconButton(Icons.Outlined.Close, stringResource(R.string.pm_search_close), { vm.setQuery(""); searching = false })
            } else {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 2026-12-12 (car test): less padding, bigger icon, smaller label.
                    PlayerTab.entries.forEach { t ->
                        TabButton(
                            if (compact) "" else stringResource(t.label), t.icon, ui.tab == t, { vm.selectTab(t) },
                            iconSize = 32.dp, paddingH = 10.dp, gap = 6.dp, textStyle = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                CarIconButton(Icons.Outlined.Search, stringResource(R.string.pm_search), { searching = true }, iconSize = 32.dp)
            }
            Spacer(Modifier.width(4.dp))
            // 2026-12-26 (user request): order of the song list. Favorites / Playlists keep their own.
            if (PlayerListSorter.appliesTo(ui.tab)) {
                MenuButton(
                    PlayerListSort.entries.map { o ->
                        MenuItem(stringResource(o.label), o.icon, selected = o == ui.sort, onClick = { vm.setSort(o) })
                    },
                    icon = ui.sort.icon,
                    description = stringResource(R.string.pm_sort),
                )
            }
            MenuButton(
                PlayerListStyle.entries.map { st ->
                    MenuItem(stringResource(st.label), st.icon, selected = st == ui.style, onClick = { vm.setStyle(st) })
                },
                icon = ui.style.icon,
            )
            CarIconButton(Icons.Outlined.DirectionsCar, stringResource(R.string.driving_enter), onDriving, iconSize = 34.dp)
            CarIconButton(Icons.Outlined.Apps, stringResource(R.string.pm_manage), onManage, iconSize = 34.dp)
        }

        // Breadcrumb inside a folder / playlist.
        val inside = ui.openFolder?.let { "${it.storageLabel} › ${it.path.ifEmpty { "/" }}" }
            ?: ui.openPlaylist?.name
            ?: ui.openArtist?.let { if (it == PlayerModeViewModel.UNKNOWN_ARTIST) unknown else it }
        if (inside != null) {
            Row(
                Modifier
                    .padding(horizontal = Dimens.GutterLarge)
                    .clip(RoundedCornerShape(Dimens.CornerSmall))
                    .clickable { vm.up() }
                    .heightIn(min = Dimens.TouchMin)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = CarColors.Text, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Text(inside, style = MaterialTheme.typography.titleMedium, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = Dimens.GutterLarge)) {
            when {
                !ui.permissionGranted -> StateView(
                    stringResource(R.string.lib_permission),
                    actions = listOf(StateAction(stringResource(R.string.lib_grant), { permissionLauncher.launch(StoragePermissions.required) }, primary = true)),
                )
                !ui.loaded -> StateView("", loading = true)
                ui.tab == PlayerTab.FOLDERS && ui.openFolder == null -> PickList(
                    ui.folders,
                    key = { "${it.storageId}:${it.path}" },
                    icon = Icons.Outlined.Folder,
                    title = { it.name },
                    detail = { f -> "${f.storageLabel}${if (f.path.isEmpty()) "" else " › " + f.path.substringBeforeLast('/', "")}" },
                    count = { it.count },
                    onClick = vm::open,
                )
                ui.tab == PlayerTab.PLAYLISTS && ui.openPlaylist == null -> PickList(
                    ui.playlists,
                    key = { it.id },
                    icon = Icons.AutoMirrored.Outlined.QueueMusic,
                    title = { it.name },
                    detail = { p -> if (p.durationMs > 0) formatDuration(p.durationMs) else "" },
                    count = { it.count },
                    onClick = vm::open,
                )
                ui.tab == PlayerTab.ARTISTS && ui.openArtist == null -> PickList(
                    ui.artists,
                    key = { it.name ?: PlayerModeViewModel.UNKNOWN_ARTIST },
                    icon = Icons.Outlined.Person,
                    title = { it.name ?: unknown },
                    detail = { "" },
                    count = { it.count },
                    onClick = vm::open,
                )
                ui.rows.isEmpty() -> StateView(
                    stringResource(if (ui.query.isBlank()) R.string.pm_empty else R.string.pm_no_match),
                    icon = Icons.Outlined.SearchOff,
                )
                else -> SongList(ui.rows, ui.currentMediaId, favorites, ui.style, ui.sort, play) { index, r ->
                    actions.menu(r, play = { play(index) }, favorites = favorites)
                }
            }
        }

        // While typing, the results get the mini bar's room (the keyboard already takes ~40%).
        if (keyboard?.visible != true) {
            MiniPlayerBar(compact = compact, vm = nowPlaying, onExpand = onOpenNowPlaying, onQueue = onOpenNowPlaying)
        }
    }
}

/** The tab / folder / playlist / artist the search is limited to. */
@Composable
private fun SearchScope(icon: ImageVector, label: String) {
    Row(
        Modifier
            .heightIn(min = Dimens.TouchMin)
            .widthIn(max = 320.dp)
            .clip(RoundedCornerShape(Dimens.CornerSmall))
            .background(CarColors.Surface)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = CarColors.Active, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SongList(
    rows: List<LibraryRow>,
    currentId: Long?,
    favorites: Set<Long>,
    style: PlayerListStyle,
    sort: PlayerListSort,
    onPlay: (Int) -> Unit,
    menu: @Composable (Int, LibraryRow) -> List<MenuItem>,
) {
    val key = { i: Int, r: LibraryRow -> "$i:${r.id}" }
    // A new order chosen by the user starts at the top (not on first show: then the playing
    // item is brought into view as before).
    var shownSort by rememberSaveable { mutableStateOf(sort) }
    val sortChanged = shownSort != sort
    if (style == PlayerListStyle.GRID) {
        val state = rememberLazyGridState()
        LaunchedEffect(sort, rows) { if (sortChanged) { state.scrollToItem(0); shownSort = sort } }
        LaunchedEffect(rows.isNotEmpty(), currentId) {
            val i = rows.indexOfFirst { it.id == currentId }
            if (i >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == i }) state.animateScrollToItem(i)
        }
        MediaGrid(rows, onPlay, menu, favorites, key = key, minCell = 300.dp, highlight = { it.id == currentId }, state = state)
        return
    }
    val state = rememberLazyListState()
    LaunchedEffect(sort, rows) { if (sortChanged) { state.scrollToItem(0); shownSort = sort } }
    // Keep what is playing in view (on open, and when the track changes) unless it already is.
    LaunchedEffect(rows.isNotEmpty(), currentId) {
        val i = rows.indexOfFirst { it.id == currentId }
        if (i < 0) return@LaunchedEffect
        val visible = state.layoutInfo.visibleItemsInfo
        if (visible.none { it.index == i } || visible.lastOrNull()?.index == i) state.animateScrollToItem((i - 2).coerceAtLeast(0))
    }
    val thumb: Dp? = when (style) {
        PlayerListStyle.LARGE -> 224.dp
        PlayerListStyle.TITLE -> null
        else -> 112.dp
    }
    LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(if (thumb == null) 2.dp else 6.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
        itemsIndexed(rows, key = key) { index, r ->
            val playing = r.id == currentId
            MediaListRow(r, { onPlay(index) }, menu(index, r), favorite = r.id in favorites, highlighted = playing,
                trailingText = r.durationMs?.takeIf { it > 0 }?.let(::formatDuration), thumbWidth = thumb) {
                Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                    if (playing) Icon(Icons.Rounded.GraphicEq, stringResource(R.string.pm_now_playing), tint = CarColors.Active, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

@Composable
private fun <T> PickList(
    items: List<T>,
    key: (T) -> Any,
    icon: ImageVector,
    title: (T) -> String,
    detail: (T) -> String,
    count: (T) -> Int,
    onClick: (T) -> Unit,
) {
    if (items.isEmpty()) {
        StateView(stringResource(R.string.pm_empty), icon = icon)
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
        items(items, key = key) { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .clip(RoundedCornerShape(Dimens.CornerSmall))
                    .background(CarColors.Surface)
                    .clickable { onClick(item) }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = CarColors.Active, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(title(item), style = MaterialTheme.typography.titleMedium, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val d = detail(item)
                    if (d.isNotEmpty()) Text(d, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(pluralStringResource(R.plurals.lib_items, count(item), count(item).toString()), style = MaterialTheme.typography.labelLarge, color = CarColors.TextSecondary)
            }
        }
    }
}

private val PlayerTab.label: Int
    get() = when (this) {
        PlayerTab.ALL -> R.string.pm_tab_all
        PlayerTab.AUDIO -> R.string.nav_audio
        PlayerTab.VIDEO -> R.string.nav_video
        PlayerTab.ARTISTS -> R.string.pm_tab_artists
        PlayerTab.FOLDERS -> R.string.nav_folders
        PlayerTab.FAVORITES -> R.string.nav_favorites
        PlayerTab.PLAYLISTS -> R.string.nav_playlists
    }

private val PlayerTab.icon: ImageVector
    get() = when (this) {
        PlayerTab.ALL -> Icons.Outlined.LibraryMusic
        PlayerTab.AUDIO -> Icons.Outlined.MusicNote
        PlayerTab.VIDEO -> Icons.Outlined.Movie
        PlayerTab.ARTISTS -> Icons.Outlined.Person
        PlayerTab.FOLDERS -> Icons.Outlined.Folder
        PlayerTab.FAVORITES -> Icons.Outlined.FavoriteBorder
        PlayerTab.PLAYLISTS -> Icons.AutoMirrored.Outlined.QueueMusic
    }

private val PlayerListStyle.label: Int
    get() = when (this) {
        PlayerListStyle.LIST -> R.string.pm_style_list
        PlayerListStyle.LARGE -> R.string.pm_style_large
        PlayerListStyle.GRID -> R.string.pm_style_grid
        PlayerListStyle.TITLE -> R.string.pm_style_title
    }

private val PlayerListStyle.icon: ImageVector
    get() = when (this) {
        PlayerListStyle.LIST -> Icons.AutoMirrored.Outlined.ViewList
        PlayerListStyle.LARGE -> Icons.Outlined.ViewAgenda
        PlayerListStyle.GRID -> Icons.Outlined.GridView
        PlayerListStyle.TITLE -> Icons.AutoMirrored.Outlined.FormatListBulleted
    }

private val PlayerListSort.label: Int
    get() = when (this) {
        PlayerListSort.NAME -> R.string.pm_sort_name
        PlayerListSort.ADDED_NEWEST -> R.string.pm_sort_newest
        PlayerListSort.ADDED_OLDEST -> R.string.pm_sort_oldest
        PlayerListSort.MOST_PLAYED -> R.string.pm_sort_most_played
        PlayerListSort.RECENTLY_PLAYED -> R.string.pm_sort_recent
        PlayerListSort.SHORTEST -> R.string.pm_sort_shortest
    }

private val PlayerListSort.icon: ImageVector
    get() = when (this) {
        PlayerListSort.NAME -> Icons.Outlined.SortByAlpha
        PlayerListSort.ADDED_NEWEST -> Icons.Outlined.NewReleases
        PlayerListSort.ADDED_OLDEST -> Icons.Outlined.Schedule
        PlayerListSort.MOST_PLAYED -> Icons.AutoMirrored.Outlined.TrendingUp
        PlayerListSort.RECENTLY_PLAYED -> Icons.Outlined.History
        PlayerListSort.SHORTEST -> Icons.Outlined.Timer
    }
