package com.carmedia.player.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.FavoriteDao
import com.carmedia.player.data.database.dao.LibraryDao
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.database.dao.PlaylistDao
import com.carmedia.player.data.database.dao.PlaylistEntryRow
import com.carmedia.player.data.database.dao.PlaylistSummary
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.ui.components.playableSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the right-hand panel shows: a real playlist or the virtual Favorites one (A8). */
sealed interface PlaylistSelection {
    data object Favorites : PlaylistSelection
    data class Playlist(val id: Long) : PlaylistSelection
}

/** The Favorites card: same numbers as a playlist summary. */
data class FavoritesCard(val count: Int, val audio: Int, val video: Int, val cover: LibraryRow?)

data class PlaylistDetail(
    val selection: PlaylistSelection,
    val name: String,
    val entries: List<PlaylistEntryRow>,
) {
    val rows: List<LibraryRow> get() = entries.map { it.media }
    val durationMs: Long get() = entries.sumOf { it.media.durationMs ?: 0 }
    val isFavorites: Boolean get() = selection == PlaylistSelection.Favorites
}

data class PlaylistsUi(
    val playlists: List<PlaylistSummary> = emptyList(),
    val favorites: FavoritesCard = FavoritesCard(0, 0, 0, null),
    val selection: PlaylistSelection? = null,
    val detail: PlaylistDetail? = null,
) {
    val totalItems: Int get() = playlists.sumOf { it.count }
}

/** P04-02 (PL-01..05): CRUD, add/remove many, reorder; duplicates allowed like the queue. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val playlistDao: PlaylistDao,
    favoriteDao: FavoriteDao,
    libraryDao: LibraryDao,
    private val playback: PlaybackStateHolder,
) : ViewModel() {
    private val selection = MutableStateFlow<PlaylistSelection?>(null)
    private val favoriteRows = favoriteDao.observeRows()

    /** Library rows for the "Add songs" picker. */
    val pickerRows: Flow<List<LibraryRow>> = libraryDao.observeAvailableRows()

    private val detail: Flow<PlaylistDetail?> = selection.flatMapLatest { sel ->
        when (sel) {
            null -> flowOf(null)
            PlaylistSelection.Favorites -> favoriteRows.map { rows ->
                // Favorites have no playlist entry: the media ID (negated) stands in as the key.
                PlaylistDetail(sel, "", rows.mapIndexed { i, r -> PlaylistEntryRow(-r.id, i, r) })
            }
            is PlaylistSelection.Playlist -> playlistDao.observeEntries(sel.id).map { PlaylistDetail(sel, "", it) }
        }
    }

    val ui: StateFlow<PlaylistsUi> = combine(playlistDao.observeSummaries(), favoriteRows, selection, detail) { lists, favs, sel, det ->
        // Default / stale selection: first playlist, else Favorites.
        val effective = when {
            sel is PlaylistSelection.Playlist && lists.none { it.id == sel.id } -> null
            else -> sel
        } ?: lists.firstOrNull()?.let { PlaylistSelection.Playlist(it.id) } ?: PlaylistSelection.Favorites
        if (effective != sel) selection.value = effective
        val name = (effective as? PlaylistSelection.Playlist)?.let { s -> lists.firstOrNull { it.id == s.id }?.name }
        PlaylistsUi(
            playlists = lists,
            favorites = FavoritesCard(
                favs.size,
                favs.count { it.mediaType == MediaType.AUDIO },
                favs.count { it.mediaType == MediaType.VIDEO },
                favs.firstOrNull(),
            ),
            selection = effective,
            detail = det?.takeIf { it.selection == effective }?.copy(name = name ?: ""),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistsUi())

    fun select(s: PlaylistSelection) { selection.value = s }

    fun create(name: String, then: (Long) -> Unit = {}) = viewModelScope.launch {
        val id = playlistDao.create(name, emptyList(), System.currentTimeMillis())
        selection.value = PlaylistSelection.Playlist(id)
        then(id)
    }

    fun rename(id: Long, name: String) = viewModelScope.launch { playlistDao.rename(id, name, System.currentTimeMillis()) }

    /** Entries go with it, never the media (PL-01, docs/04). */
    fun delete(id: Long) = viewModelScope.launch {
        playlistDao.delete(id)
        if (selection.value == PlaylistSelection.Playlist(id)) selection.value = null
    }

    fun addItems(playlistId: Long, mediaIds: List<Long>) = viewModelScope.launch {
        if (mediaIds.isNotEmpty()) playlistDao.append(playlistId, mediaIds, System.currentTimeMillis())
    }

    fun removeItems(playlistId: Long, itemIds: List<Long>) = viewModelScope.launch {
        playlistDao.removeItems(playlistId, itemIds, System.currentTimeMillis())
    }

    fun move(playlistId: Long, itemId: Long, toIndex: Int) = viewModelScope.launch {
        playlistDao.move(playlistId, itemId, toIndex, System.currentTimeMillis())
    }

    /** False when the tapped item's source is not connected. */
    fun playFrom(index: Int): Boolean {
        val rows = ui.value.detail?.rows ?: return false
        val (ids, start) = playableSnapshot(rows, index) ?: return false
        playback.playSnapshot(ids, start)
        return true
    }

    fun playAll(shuffle: Boolean): Boolean {
        val ids = ui.value.detail?.rows?.filter { it.available }?.map { it.id }.orEmpty()
        if (ids.isEmpty()) return false
        if (shuffle) playback.playShuffled(ids) else playback.playSnapshot(ids, 0)
        return true
    }

    /** Play a whole card from the grid (its ▶ badge). */
    fun playCard(s: PlaylistSelection) {
        select(s)
        viewModelScope.launch {
            val rows = when (s) {
                PlaylistSelection.Favorites -> favoriteRows.first()
                is PlaylistSelection.Playlist -> playlistDao.observeEntries(s.id).first().map { it.media }
            }
            val ids = rows.filter { it.available }.map { it.id }
            if (ids.isNotEmpty()) playback.playSnapshot(ids, 0)
        }
    }
}
