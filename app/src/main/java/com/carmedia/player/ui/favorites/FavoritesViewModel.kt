package com.carmedia.player.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.FavoriteDao
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.settings.ViewMode
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.ui.components.matchesSearch
import com.carmedia.player.ui.components.playableSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class TypeTab { ALL, AUDIO, VIDEO }

data class FavoritesUi(
    val loading: Boolean = true,
    val all: List<LibraryRow> = emptyList(),
    val rows: List<LibraryRow> = emptyList(),
    val tab: TypeTab = TypeTab.ALL,
    val search: String = "",
    val viewMode: ViewMode = ViewMode.GRID,
) {
    val audioCount get() = all.count { it.mediaType == MediaType.AUDIO }
    val videoCount get() = all.count { it.mediaType == MediaType.VIDEO }
}

/** P04-01 (FV-01..06, T15): favorites survive USB removal and show as "not connected". */
@HiltViewModel
class FavoritesViewModel @Inject constructor(
    favoriteDao: FavoriteDao,
    private val playback: PlaybackStateHolder,
) : ViewModel() {
    private val tab = MutableStateFlow(TypeTab.ALL)
    private val search = MutableStateFlow("")
    private val viewMode = MutableStateFlow(ViewMode.GRID)

    val ui: StateFlow<FavoritesUi> = combine(favoriteDao.observeRows(), tab, search, viewMode) { all, t, q, mode ->
        FavoritesUi(
            loading = false,
            all = all,
            rows = all.filter { it.matches(t) && matchesSearch(it, q) },
            tab = t,
            search = q,
            viewMode = mode,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesUi())

    fun setTab(t: TypeTab) { tab.value = t }
    fun setSearch(q: String) { search.value = q }
    fun setViewMode(m: ViewMode) { viewMode.value = m }

    /** False when the tapped favorite's source is not connected. */
    fun play(index: Int): Boolean {
        val (ids, start) = playableSnapshot(ui.value.rows, index) ?: return false
        playback.playSnapshot(ids, start)
        return true
    }

    private fun LibraryRow.matches(t: TypeTab) = when (t) {
        TypeTab.ALL -> true
        TypeTab.AUDIO -> mediaType == MediaType.AUDIO
        TypeTab.VIDEO -> mediaType == MediaType.VIDEO
    }
}
