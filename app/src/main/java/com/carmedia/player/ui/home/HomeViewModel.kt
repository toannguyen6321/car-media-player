package com.carmedia.player.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.dao.RecentRow
import com.carmedia.player.data.repository.LibraryTab
import com.carmedia.player.data.settings.LibraryPrefs
import com.carmedia.player.playback.session.PlaybackSessionState
import com.carmedia.player.playback.session.PlaybackStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUi(
    val recent: List<RecentRow> = emptyList(),
    /** Title of the paused current item (P03-01 resume), null while playing / nothing queued. */
    val resumeTitle: String? = null,
    val now: Long = System.currentTimeMillis(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    historyDao: HistoryDao,
    private val holder: PlaybackStateHolder,
    session: PlaybackSessionState,
    private val libraryPrefs: LibraryPrefs,
) : ViewModel() {

    val ui: StateFlow<HomeUi> = combine(
        historyDao.observeRecent(RECENT_LIMIT),
        holder.state,
        session.queue,
        session.currentEntryId,
    ) { recent, player, queue, current ->
        val currentTitle = current?.let { id -> queue.firstOrNull { it.entryId == id }?.title }
        HomeUi(
            recent = recent,
            resumeTitle = currentTitle?.takeIf { !player.playWhenReady },
            now = System.currentTimeMillis(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUi())

    /** Play the recent list as a snapshot starting at [index] (same rule as the library, T07). */
    fun playRecent(index: Int) {
        val rows = ui.value.recent
        if (rows.isNotEmpty()) holder.playSnapshot(rows.map { it.id }, index.coerceIn(0, rows.size - 1))
    }

    fun resume() = holder.togglePlayPause()

    /** Shortcut cards open the library on the given tab (the other remembered filters stay). */
    fun openLibrary(tab: LibraryTab) {
        viewModelScope.launch { libraryPrefs.update { it.copy(tab = tab) } }
    }

    private companion object {
        const val RECENT_LIMIT = 20
    }
}
