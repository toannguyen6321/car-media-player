package com.carmedia.player.ui.playermode

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.FavoriteDao
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.dao.LibraryDao
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.database.dao.PlaylistDao
import com.carmedia.player.data.database.dao.PlaylistSummary
import com.carmedia.player.data.repository.LibraryFilter
import com.carmedia.player.data.repository.GroupSelection
import com.carmedia.player.data.database.dao.GroupRow
import com.carmedia.player.data.settings.PlayerListSort
import com.carmedia.player.data.settings.PlayerListStyle
import com.carmedia.player.data.settings.SettingsRepository
import kotlinx.coroutines.launch
import com.carmedia.player.data.repository.LibraryRepository
import com.carmedia.player.data.repository.LibrarySort
import com.carmedia.player.data.repository.LibraryTab
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.playback.session.PlaybackSessionState
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.ui.components.matchesSearch
import com.carmedia.player.ui.components.playableSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Tabs of the player-mode song list. */
enum class PlayerTab { ALL, AUDIO, VIDEO, ARTISTS, FOLDERS, FAVORITES, PLAYLISTS }

data class FolderEntry(val storageId: Long, val path: String, val storageLabel: String, val count: Int) {
    val name: String get() = path.substringAfterLast('/').ifEmpty { storageLabel }
}

data class PlayerListUi(
    val tab: PlayerTab = PlayerTab.ALL,
    val query: String = "",
    val rows: List<LibraryRow> = emptyList(),
    val folders: List<FolderEntry> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val artists: List<GroupRow> = emptyList(),
    val openFolder: FolderEntry? = null,
    val openPlaylist: PlaylistSummary? = null,
    /** Selected artist; [UNKNOWN_ARTIST] for songs without one. */
    val openArtist: String? = null,
    val style: PlayerListStyle = PlayerListStyle.LIST,
    val sort: PlayerListSort = PlayerListSort.NAME,
    val currentMediaId: Long? = null,
    val permissionGranted: Boolean = true,
    val loaded: Boolean = false,
) {
    /** True when the list shows media rows (not folders / playlists to pick). */
    val showsMedia: Boolean
        get() = when (tab) {
            PlayerTab.FOLDERS -> openFolder != null
            PlayerTab.PLAYLISTS -> openPlaylist != null
            PlayerTab.ARTISTS -> openArtist != null
            else -> true
        }
}

/**
 * Player mode (2026-12-11, user decision): the app opens on a plain song list; tapping an item
 * plays the list as shown (snapshot, T07) and opens the full-screen player. The management UI
 * (rail, library filters, file manager, settings) is one tap away.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class PlayerModeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val library: LibraryRepository,
    private val favoriteDao: FavoriteDao,
    private val libraryDao: LibraryDao,
    private val playlistDao: PlaylistDao,
    private val historyDao: HistoryDao,
    private val registry: StorageRegistry,
    session: PlaybackSessionState,
    private val scanner: MediaScanner,
    private val playback: PlaybackStateHolder,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val tab = MutableStateFlow(PlayerTab.ALL)
    private val query = MutableStateFlow("")
    private val openFolder = MutableStateFlow<FolderEntry?>(null)
    private val openPlaylist = MutableStateFlow<PlaylistSummary?>(null)
    private val openArtist = MutableStateFlow<String?>(null)
    private val permission = MutableStateFlow(hasPermission())

    private val folders: Flow<List<FolderEntry>> = combine(libraryDao.observeFolderCounts(), registry.sources) { counts, sources ->
        val labels = sources.associate { it.id to it.label }
        counts.map { FolderEntry(it.storageId, it.path, labels[it.storageId] ?: "", it.count) }
            .sortedWith(compareBy({ it.storageLabel.lowercase() }, { it.path.lowercase() }))
    }

    private val sort = settingsRepo.settings.map { it.playerListSort }.distinctUntilChanged()

    private val rows: Flow<List<LibraryRow>> = combine(
        combine(tab, query.debounce(150), openFolder, openPlaylist, openArtist) { t, q, f, p, a -> Sel(t, q, f, p, a) },
        sort,
    ) { sel, s -> sel to s }
        .flatMapLatest { (sel, s) -> rowsFor(sel, s) }

    /**
     * The rows of a tab / opened folder / playlist / artist, filtered by the search words, in the
     * chosen order (2026-12-26). Play counts are read once per list/order change, not live: a
     * list that reorders itself 30s into a song (when its play is counted) is hard to use driving.
     */
    private fun rowsFor(sel: Sel, order: PlayerListSort): Flow<List<LibraryRow>> {
        val base = baseRowsFor(sel)
        if (order == PlayerListSort.NAME || !PlayerListSorter.appliesTo(sel.tab)) return base
        if (!PlayerListSorter.needsPlays(order)) return base.map { PlayerListSorter.sort(it, order) }
        return flow {
            val plays = historyDao.playsPerMedia().associateBy { it.mediaId }
            emitAll(base.map { PlayerListSorter.sort(it, order, plays) })
        }
    }

    private fun baseRowsFor(sel: Sel): Flow<List<LibraryRow>> {
        val (t, q, f, p, a) = sel
        return when (t) {
                PlayerTab.ALL, PlayerTab.AUDIO, PlayerTab.VIDEO -> library.items(
                    LibraryFilter(
                        tab = when (t) { PlayerTab.AUDIO -> LibraryTab.AUDIO; PlayerTab.VIDEO -> LibraryTab.VIDEO; else -> LibraryTab.ALL },
                        search = q,
                    ),
                    LibrarySort(),
                )
                PlayerTab.ARTISTS -> if (a == null) flowOf(emptyList()) else library.items(
                    LibraryFilter(tab = LibraryTab.ARTIST, search = q, group = GroupSelection(LibraryTab.ARTIST, a.takeIf { it != UNKNOWN_ARTIST })),
                    LibrarySort(),
                )
                PlayerTab.FAVORITES -> favoriteDao.observeRows().map { list -> list.filter { matchesSearch(it, q) } }
                PlayerTab.FOLDERS -> f?.let { libraryDao.observeFolder(it.storageId, it.path).map { l -> l.filter { r -> matchesSearch(r, q) } } } ?: flowOf(emptyList())
                PlayerTab.PLAYLISTS -> p?.let { playlistDao.observeEntries(it.id).map { l -> l.map { e -> e.media }.filter { r -> matchesSearch(r, q) } } } ?: flowOf(emptyList())
            }
    }

    private data class Sel(val tab: PlayerTab, val query: String, val folder: FolderEntry?, val playlist: PlaylistSummary?, val artist: String?)
    private data class Lists(val folders: List<FolderEntry>, val playlists: List<PlaylistSummary>, val artists: List<GroupRow>, val rows: List<LibraryRow>)

    private val artists = query.debounce(150).flatMapLatest { q -> library.groups(LibraryTab.ARTIST, LibraryFilter(search = q)) }

    private val lists = combine(folders, playlistDao.observeSummaries(), artists, rows) { f, p, a, r -> Lists(f, p, a, r) }

    val ui: StateFlow<PlayerListUi> = combine(
        combine(tab, query, openFolder, openPlaylist, openArtist) { t, q, f, p, a -> Sel(t, q, f, p, a) },
        lists,
        session.currentMediaId,
        permission,
        settingsRepo.settings,
    ) { sel, l, current, granted, settings ->
        PlayerListUi(
            tab = sel.tab,
            query = sel.query,
            rows = l.rows,
            folders = l.folders.filter { sel.query.isBlank() || it.name.contains(sel.query, ignoreCase = true) },
            playlists = l.playlists.filter { sel.query.isBlank() || it.name.contains(sel.query, ignoreCase = true) },
            artists = l.artists,
            openFolder = sel.folder,
            openPlaylist = sel.playlist,
            openArtist = sel.artist,
            style = settings.playerListStyle,
            sort = settings.playerListSort,
            currentMediaId = current,
            permissionGranted = granted,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerListUi(loaded = false))

    /** Set once the user changes the scope: the restore must not override their choice. */
    private var scopeTouched = false

    init {
        // Car test 2026-12-15: keep the tab / opened folder / playlist / artist across restarts,
        // so the list and its search stay scoped to what was chosen (and match the queue).
        viewModelScope.launch {
            restoreScope(PlayerScope.decode(settingsRepo.settings.first().lastPlayerScope))
            combine(tab, openFolder, openPlaylist, openArtist) { t, f, p, a ->
                PlayerScope(t, f?.storageId, f?.path, p?.id, a).encode()
            }.distinctUntilChanged().collect { encoded ->
                settingsRepo.update { if (it.lastPlayerScope == encoded) it else it.copy(lastPlayerScope = encoded) }
            }
        }
    }

    private suspend fun restoreScope(scope: PlayerScope) {
        if (scopeTouched) return
        tab.value = scope.tab
        when (scope.tab) {
            PlayerTab.FOLDERS -> if (scope.folderStorageId != null && scope.folderPath != null) {
                // The USB may still be mounting at startup: wait a little for its folder.
                val folder = withTimeoutOrNull(SCOPE_WAIT_MS) {
                    folders.first { list -> list.any { it.storageId == scope.folderStorageId && it.path == scope.folderPath } }
                        .first { it.storageId == scope.folderStorageId && it.path == scope.folderPath }
                }
                if (folder != null && !scopeTouched) openFolder.value = folder
            }
            PlayerTab.PLAYLISTS -> scope.playlistId?.let { id ->
                val playlist = playlistDao.observeSummaries().first().firstOrNull { it.id == id }
                if (playlist != null && !scopeTouched) openPlaylist.value = playlist
            }
            PlayerTab.ARTISTS -> openArtist.value = scope.artist
            else -> Unit
        }
    }

    fun selectTab(t: PlayerTab) {
        scopeTouched = true
        tab.value = t
        openFolder.value = null
        openPlaylist.value = null
        openArtist.value = null
    }

    fun setQuery(q: String) { query.value = q }
    fun open(folder: FolderEntry) { scopeTouched = true; openFolder.value = folder }
    fun open(playlist: PlaylistSummary) { scopeTouched = true; openPlaylist.value = playlist }
    fun open(artist: GroupRow) { scopeTouched = true; openArtist.value = artist.name ?: UNKNOWN_ARTIST }
    fun setStyle(style: PlayerListStyle) {
        viewModelScope.launch { settingsRepo.update { it.copy(playerListStyle = style) } }
    }

    fun setSort(order: PlayerListSort) {
        viewModelScope.launch { settingsRepo.update { it.copy(playerListSort = order) } }
    }

    /** Back inside the list (folder / playlist → their list). False when already at the top. */
    fun up(): Boolean = when {
        openFolder.value != null -> { openFolder.value = null; true }
        openPlaylist.value != null -> { openPlaylist.value = null; true }
        openArtist.value != null -> { openArtist.value = null; true }
        else -> false
    }.also { if (it) scopeTouched = true }

    /**
     * Plays from the row at [index]; false if that item cannot play (its source is missing).
     * The queue is the whole current list (tab / folder / playlist / artist) WITHOUT the search
     * words (2026-12-13 car test, user decision): search only finds the song, so Next/Previous
     * then move through the full list instead of a one-song queue.
     */
    fun play(index: Int): Boolean {
        val state = ui.value
        val tapped = state.rows.getOrNull(index) ?: return false
        if (!tapped.available) return false
        if (state.query.isBlank()) {
            val (ids, start) = playableSnapshot(state.rows, index) ?: return false
            playback.playSnapshot(ids, start)
            return true
        }
        val sel = Sel(state.tab, "", state.openFolder, state.openPlaylist, state.openArtist)
        viewModelScope.launch {
            val full = rowsFor(sel, state.sort).first()
            val snapshot = full.indexOfFirst { it.id == tapped.id }.takeIf { it >= 0 }?.let { playableSnapshot(full, it) }
                ?: playableSnapshot(state.rows, index)
                ?: return@launch
            playback.playSnapshot(snapshot.first, snapshot.second)
        }
        return true
    }

    fun isVideo(r: LibraryRow) = r.mediaType == MediaType.VIDEO

    fun refreshPermission() {
        val was = permission.value
        permission.value = hasPermission()
        if (permission.value && !was) {
            registry.refresh()
            scanner.requestScan()
        }
    }

    companion object {
        /** Key of the "Unknown artist" group (artist column NULL). */
        const val UNKNOWN_ARTIST = "\u0000unknown"
        private const val SCOPE_WAIT_MS = 10_000L
    }

    private fun hasPermission() = StoragePermissions.granted(context).values.all { it }
}
