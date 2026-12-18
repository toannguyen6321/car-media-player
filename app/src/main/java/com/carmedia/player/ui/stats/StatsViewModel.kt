package com.carmedia.player.ui.stats

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.FileOpsDao
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.dao.PlayStatRow
import com.carmedia.player.data.fileops.FileLocations
import com.carmedia.player.data.fileops.FileOp
import com.carmedia.player.data.fileops.FileOpsEngine
import com.carmedia.player.data.fileops.OpError
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.ui.components.playableSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class StatsFilter(
    /** Null = audio and video. */
    val type: MediaType? = null,
    val mostPlayed: Boolean = false,
    val neverOnly: Boolean = false,
    /**
     * Leave out media added to the library less than [NEW_DAYS] days ago. Off by default: right
     * after install every media is "new" and the list would be empty.
     */
    val hideNew: Boolean = false,
)

data class StatsUi(
    val loading: Boolean = true,
    val filter: StatsFilter = StatsFilter(),
    val rows: List<PlayStatRow> = emptyList(),
)

/** Asked before deleting: what the selection holds (T17-style facts). */
data class StatsDeleteQuestion(val ids: Set<Long>, val files: Int, val bytes: Long, val favorites: Int, val playlists: Int)

/**
 * Stats screen (2026-12-18, user decision (a): plays only, no skip counting). Lists every playable
 * media with its play count from play_history so rarely played ones can be found and deleted.
 * Deleting goes through [FileOpsEngine] (journal, never the playing file, library rows marked
 * deleted, not removed), one operation per writable root.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val historyDao: HistoryDao,
    private val fileOpsDao: FileOpsDao,
    private val locations: FileLocations,
    private val engine: FileOpsEngine,
    private val playback: PlaybackStateHolder,
) : ViewModel() {
    private val filter = MutableStateFlow(StatsFilter())

    val ui: StateFlow<StatsUi> = filter.flatMapLatest { f ->
        val addedBefore = if (f.hideNew) System.currentTimeMillis() - NEW_DAYS * DAY_MS else 0L
        historyDao.observePlayStats(f.type?.name, addedBefore, f.neverOnly, f.mostPlayed).map { StatsUi(false, f, it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUi())

    private val _selected = MutableStateFlow<Set<Long>>(emptySet())

    /** Selected IDs still listed (a filter change or a delete drops the others). */
    val selected: StateFlow<Set<Long>> = combine(_selected, ui) { sel, u ->
        if (sel.isEmpty()) sel else sel.intersect(u.rows.mapTo(HashSet()) { it.media.id })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _deleting = MutableStateFlow(false)
    val deleting: StateFlow<Boolean> = _deleting.asStateFlow()

    val question = MutableStateFlow<StatsDeleteQuestion?>(null)

    fun setFilter(f: StatsFilter) { filter.value = f }

    fun toggle(id: Long) = _selected.update { if (id in it) it - id else it + id }

    fun selectAll() { _selected.value = ui.value.rows.mapTo(HashSet()) { it.media.id } }

    fun clearSelection() { _selected.value = emptySet() }

    fun play(index: Int): Boolean {
        val (ids, start) = playableSnapshot(ui.value.rows.map { it.media }, index) ?: return false
        playback.playSnapshot(ids, start)
        return true
    }

    fun askDelete() = viewModelScope.launch {
        val ids = selected.value
        if (ids.isEmpty()) return@launch
        val rows = ui.value.rows.filter { it.media.id in ids }
        val list = ids.toList()
        val (favorites, playlists) = withContext(Dispatchers.IO) {
            list.chunked(900).sumOf { fileOpsDao.favoriteCount(it) } to fileOpsDao.playlistCount(list.take(900))
        }
        question.value = StatsDeleteQuestion(ids, rows.size, rows.sumOf { it.media.fileSize }, favorites, playlists)
    }

    fun confirmDelete() {
        val q = question.value ?: return
        question.value = null
        if (_deleting.value) return
        _deleting.value = true
        viewModelScope.launch {
            try {
                delete(ui.value.rows.filter { it.media.id in q.ids })
            } finally {
                _deleting.value = false
            }
        }
    }

    private suspend fun delete(rows: List<PlayStatRow>) {
        val playing = engine.playingLocation()
        val (blocked, rest) = rows.partition { playing != null && it.media.storageId == playing.first && it.relativePath == playing.second }
        val locs = withContext(Dispatchers.IO) { runCatching { locations.load() }.getOrDefault(emptyList()) }
        var done = 0
        var failed = 0
        var readOnly = 0
        // Group by the writable root holding each file; no root (e.g. MediaStore only) = can't delete.
        val byRoot = rest.groupBy { locations.rootFor(it.media.storageId, it.relativePath, locs) }
        for ((root, group) in byRoot) {
            if (root == null) {
                readOnly += group.size
                continue
            }
            val r = engine.run(FileOp.Delete(root, group.map { it.relativePath }))
            done += r.done
            when (r.error) {
                OpError.READ_ONLY -> readOnly += group.size
                null, OpError.IO -> failed += r.failed
                else -> failed += group.size - r.done
            }
        }
        _selected.update { it - rows.mapTo(HashSet()) { r -> r.media.id } }
        val res = context.resources
        val parts = buildList {
            if (done > 0 || (failed == 0 && readOnly == 0 && blocked.isEmpty())) add(res.getQuantityString(R.plurals.files_done_delete, done, done))
            if (blocked.isNotEmpty()) add(context.getString(R.string.stats_skipped_playing))
            if (readOnly > 0) add(res.getQuantityString(R.plurals.stats_read_only, readOnly, readOnly))
            if (failed > 0) add(res.getQuantityString(R.plurals.files_failed, failed, failed))
        }
        Toast.makeText(context, parts.joinToString(". "), Toast.LENGTH_LONG).show()
    }

    companion object {
        const val NEW_DAYS = 30L
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
