package com.carmedia.player.ui.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.database.dao.MediaItemDao
import com.carmedia.player.data.repository.QueueMedia
import com.carmedia.player.data.repository.toQueueMedia
import com.carmedia.player.data.scanner.MediaStoreQuickImport
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.playback.session.PlaybackSessionState
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.playback.session.QueueItemUi
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TestLibraryUi(
    val permissionGranted: Boolean = false,
    val loading: Boolean = false,
    val loadFailed: Boolean = false,
    val media: List<QueueMedia> = emptyList(),
)

/** P01-09 temporary acceptance screen. Replaced by the real Library (P02-06, P03-02). */
@HiltViewModel
class TestLibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val importer: MediaStoreQuickImport,
    private val mediaDao: MediaItemDao,
    private val playback: PlaybackStateHolder,
    sessionState: PlaybackSessionState,
) : ViewModel() {

    private val _ui = MutableStateFlow(TestLibraryUi())
    val ui: StateFlow<TestLibraryUi> = _ui.asStateFlow()

    val queue: StateFlow<List<QueueItemUi>> = sessionState.queue
    val currentEntryId: StateFlow<Long?> = sessionState.currentEntryId

    init {
        refreshPermission()
        viewModelScope.launch { showFromDb() }
    }

    fun refreshPermission() {
        val granted = StoragePermissions.granted(context).values.all { it }
        val was = _ui.value.permissionGranted
        _ui.update { it.copy(permissionGranted = granted) }
        if (granted && !was && _ui.value.media.isEmpty()) load()
    }

    fun load() {
        if (_ui.value.loading) return
        _ui.update { it.copy(loading = true, loadFailed = false) }
        viewModelScope.launch {
            val result = importer.import()
            showFromDb()
            _ui.update { it.copy(loading = false, loadFailed = result.isFailure) }
        }
    }

    private suspend fun showFromDb() {
        val rows = mediaDao.availableByTitle().map { it.toQueueMedia() }
        _ui.update { it.copy(media = rows) }
    }

    /** Snapshot of the whole displayed list, starting at the tapped item (ML-13, T07). */
    fun play(index: Int) {
        val ids = _ui.value.media.map { it.mediaId }
        if (ids.isNotEmpty()) playback.playSnapshot(ids, index)
    }

    /** Selecting inside the queue does not rebuild it (PQ-03, T06). */
    fun playEntry(entryId: Long) = playback.playEntry(entryId)
}
