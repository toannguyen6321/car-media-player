package com.carmedia.player.ui.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.database.dao.GroupRow
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.repository.GroupSelection
import com.carmedia.player.data.repository.LibraryCounts
import com.carmedia.player.data.repository.LibraryFilter
import com.carmedia.player.data.repository.LibraryRepository
import com.carmedia.player.data.repository.LibrarySort
import com.carmedia.player.data.repository.LibraryTab
import com.carmedia.player.data.repository.SortField
import com.carmedia.player.data.repository.TimeRange
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.data.scanner.ScanProgress
import com.carmedia.player.data.settings.LibraryPrefs
import com.carmedia.player.data.settings.LibraryPrefsState
import com.carmedia.player.data.settings.ViewMode
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.data.storage.StorageSource
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.playback.session.PlaybackStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the content area shows: media items, or album/artist groups. */
sealed interface LibraryContent {
    data object Loading : LibraryContent
    data class Items(val rows: List<LibraryRow>) : LibraryContent
    data class Groups(val tab: LibraryTab, val groups: List<GroupRow>) : LibraryContent
}

data class LibraryUi(
    val prefs: LibraryPrefsState = LibraryPrefsState(),
    val search: String = "",
    val group: GroupSelection? = null,
    val counts: LibraryCounts = LibraryCounts(),
    val content: LibraryContent = LibraryContent.Loading,
    val sources: List<StorageSource> = emptyList(),
    val scan: ScanProgress = ScanProgress(),
    val permissionGranted: Boolean = true,
)

/** P02-06 library (seed of P03-02). Selecting an item snapshots the whole filtered+sorted list (ML-13, T07). */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: LibraryRepository,
    private val prefs: LibraryPrefs,
    private val scanner: MediaScanner,
    private val registry: StorageRegistry,
    private val playback: PlaybackStateHolder,
) : ViewModel() {

    private val search = MutableStateFlow("")
    private val group = MutableStateFlow<GroupSelection?>(null)
    private val permission = MutableStateFlow(hasPermission())

    private val filter = combine(
        prefs.state,
        search.debounce(250).onStart { emit(search.value) }.distinctUntilChanged(),
        group,
    ) { p, q, g ->
        LibraryFilter(tab = p.tab, storageId = p.storageId, extension = p.extension, timeRange = p.timeRange, search = q, group = g) to
            LibrarySort(p.sortField, p.ascending)
    }.distinctUntilChanged()

    private val content = filter.flatMapLatest { (f, sort) ->
        val groupTab = f.tab == LibraryTab.ALBUM || f.tab == LibraryTab.ARTIST
        if (groupTab && f.group == null) {
            repository.groups(f.tab, f).map<List<GroupRow>, LibraryContent> { LibraryContent.Groups(f.tab, it) }
        } else {
            repository.items(f, sort).map<List<LibraryRow>, LibraryContent> { LibraryContent.Items(it) }
        }
    }.onStart { emit(LibraryContent.Loading) }

    private val counts = filter.flatMapLatest { (f, _) -> repository.counts(f) }.onStart { emit(LibraryCounts()) }

    private val inputs = combine(prefs.state, search, group, permission) { p, q, g, perm -> Inputs(p, q, g, perm) }

    val ui: StateFlow<LibraryUi> = combine(inputs, counts, content, registry.sources, scanner.progress) { i, c, content, sources, scan ->
        LibraryUi(i.prefs, i.search, i.group, c, content, sources, scan, i.permission)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUi())

    private data class Inputs(val prefs: LibraryPrefsState, val search: String, val group: GroupSelection?, val permission: Boolean)

    // ---- intents ----

    fun setSearch(text: String) {
        search.value = text
    }

    fun selectTab(tab: LibraryTab) = update { it.copy(tab = tab) }.also { group.value = null }
    fun openGroup(tab: LibraryTab, name: String?) {
        group.value = GroupSelection(tab, name)
    }
    fun closeGroup() {
        group.value = null
    }
    fun setStorage(id: Long?) = update { it.copy(storageId = id) }
    fun setExtension(ext: String?) = update { it.copy(extension = ext) }
    fun setTimeRange(range: TimeRange) = update { it.copy(timeRange = range) }
    fun setSort(field: SortField) = update {
        // Choosing the active field again flips the direction.
        if (it.sortField == field) it.copy(ascending = !it.ascending) else it.copy(sortField = field, ascending = field == SortField.NAME || field == SortField.ARTIST)
    }
    fun setViewMode(mode: ViewMode) = update { it.copy(viewMode = mode) }

    fun refreshPermission() {
        val was = permission.value
        permission.value = hasPermission()
        if (permission.value && !was) {
            registry.refresh()
            scanner.requestScan()
        }
    }

    fun rescan() = scanner.requestScan()

    /**
     * Snapshot of what is listed, starting at [index] (T07) — but the search words are not part of
     * it (2026-12-13, user decision): search only finds the item, the queue is the list with the
     * other filters (tab, source, type, time, group) and sort, so Next goes on to other items.
     * The search is cleared afterwards.
     */
    fun play(index: Int) {
        val rows = (ui.value.content as? LibraryContent.Items)?.rows ?: return
        if (rows.isEmpty()) return
        val i = index.coerceIn(0, rows.size - 1)
        if (search.value.isBlank()) {
            playback.playSnapshot(rows.map { it.id }, i)
            return
        }
        val tapped = rows[i]
        playUnsearched(fallback = { playback.playSnapshot(rows.map { it.id }, i) }) { full ->
            full.indexOfFirst { it.id == tapped.id }.takeIf { it >= 0 }
        }
    }

    /** "Play all": the whole list (without the search words) from the top. */
    fun playAll() {
        if (search.value.isBlank()) play(0) else playUnsearched(fallback = {}) { full -> 0.takeIf { full.isNotEmpty() } }
    }

    /** Loads the list without the search words and plays it from [start] (else [fallback]); clears the search. */
    private fun playUnsearched(fallback: () -> Unit, start: (List<LibraryRow>) -> Int?) {
        viewModelScope.launch {
            val (f, sort) = filter.first()
            val full = repository.items(f.copy(search = ""), sort).first()
            val i = start(full)
            if (i == null) fallback() else playback.playSnapshot(full.map { it.id }, i)
            search.value = ""
        }
    }

    private fun update(transform: (LibraryPrefsState) -> LibraryPrefsState) {
        viewModelScope.launch { prefs.update(transform) }
    }

    private fun hasPermission() = StoragePermissions.granted(context).values.all { it }
}
