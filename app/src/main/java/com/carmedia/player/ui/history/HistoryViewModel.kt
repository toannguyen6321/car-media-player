package com.carmedia.player.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.dao.HistoryRow
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.ui.components.playableSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HistoryUi(val loading: Boolean = true, val byPlays: Boolean = false, val rows: List<HistoryRow> = emptyList())

/** P04-04: Recent / Most played, clear with confirmation. Reached from Home › Recent › See all (D4). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyDao: HistoryDao,
    private val playback: PlaybackStateHolder,
) : ViewModel() {
    private val byPlays = MutableStateFlow(false)

    val ui: StateFlow<HistoryUi> = byPlays.flatMapLatest { plays ->
        historyDao.observeHistory(plays, LIMIT).map { HistoryUi(false, plays, it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi())

    fun setByPlays(v: Boolean) { byPlays.value = v }

    fun play(index: Int): Boolean {
        val (ids, start) = playableSnapshot(ui.value.rows.map { it.media }, index) ?: return false
        playback.playSnapshot(ids, start)
        return true
    }

    /** Only play_history rows; media, favorites and playlists are untouched. */
    fun clear() = viewModelScope.launch { historyDao.clear() }

    private companion object {
        const val LIMIT = 500
    }
}
