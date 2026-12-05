package com.carmedia.player.ui.driving

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.database.dao.FavoriteDao
import com.carmedia.player.data.database.dao.PlaylistDao
import com.carmedia.player.data.database.dao.PlaylistSummary
import com.carmedia.player.playback.session.PlaybackStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One big tile on the Driving screen: the virtual Favorites list (A8) or a playlist. */
data class DrivingTile(val playlistId: Long?, val name: String?, val count: Int)

/** P05-02: quick-play tiles; transport goes through the shared NowPlayingViewModel. */
@HiltViewModel
class DrivingViewModel @Inject constructor(
    private val favoriteDao: FavoriteDao,
    private val playlistDao: PlaylistDao,
    private val playback: PlaybackStateHolder,
    private val driving: DrivingMode,
) : ViewModel() {
    val tiles: StateFlow<List<DrivingTile>> = combine(favoriteDao.observeRows(), playlistDao.observeSummaries()) { fav, lists ->
        listOf(DrivingTile(null, null, fav.count { it.available })) +
            lists.map { p: PlaylistSummary -> DrivingTile(p.id, p.name, p.count) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Plays the whole list from the top (a snapshot, like everywhere else — T07). */
    fun play(tile: DrivingTile) {
        viewModelScope.launch {
            val rows = if (tile.playlistId == null) favoriteDao.observeRows().first()
            else playlistDao.observeEntries(tile.playlistId).first().map { it.media }
            val ids = rows.filter { it.available }.map { it.id }
            if (ids.isNotEmpty()) playback.playSnapshot(ids, 0)
        }
    }

    fun exit() = driving.set(false)
}
