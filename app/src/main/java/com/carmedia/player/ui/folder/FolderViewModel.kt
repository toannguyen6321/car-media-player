package com.carmedia.player.ui.folder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.database.dao.LibraryDao
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.data.storage.StorageSource
import com.carmedia.player.playback.session.PlaybackStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class FolderSort { NAME, TYPE, SIZE, DURATION }

data class FolderLocation(val storageId: Long, val path: String)

data class StorageTree(val source: StorageSource, val tree: FolderTree)

data class FolderUi(
    val loading: Boolean = true,
    val storages: List<StorageTree> = emptyList(),
    val location: FolderLocation? = null,
    /** Tree nodes the user opened (storage root = path ""). */
    val expanded: Set<FolderLocation> = emptySet(),
    val subfolders: List<FolderTree.Node> = emptyList(),
    val files: List<LibraryRow> = emptyList(),
    val sort: FolderSort = FolderSort.NAME,
    val ascending: Boolean = true,
    val selected: Set<Long> = emptySet(),
) {
    val currentStorage: StorageTree? get() = storages.firstOrNull { it.source.id == location?.storageId }
}

/**
 * P04-05 Folders (Folder Browser.png): browse the scanned media by storage › folder and play.
 * Built from the library rows, so it works the same for File API, MediaStore and SAF sources;
 * file-system changes (mkdir, rename…) belong to the File manager (D4).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FolderViewModel @Inject constructor(
    private val libraryDao: LibraryDao,
    registry: StorageRegistry,
    private val playback: PlaybackStateHolder,
) : ViewModel() {
    private val location = MutableStateFlow<FolderLocation?>(null)
    private val expanded = MutableStateFlow<Set<FolderLocation>>(emptySet())
    private val sort = MutableStateFlow(FolderSort.NAME to true)
    private val selected = MutableStateFlow<Set<Long>>(emptySet())

    private val storages = combine(registry.sources, libraryDao.observeFolderCounts()) { sources, counts ->
        val byStorage = counts.groupBy { it.storageId }
        sources.filter { it.available }.map { s ->
            StorageTree(s, FolderTree.build(byStorage[s.id].orEmpty().associate { it.path to it.count }))
        }
    }

    private val files = location.flatMapLatest { loc ->
        if (loc == null) flowOf(emptyList()) else libraryDao.observeFolder(loc.storageId, loc.path)
    }

    val ui: StateFlow<FolderUi> = combine(storages, location, expanded, files, combine(sort, selected) { a, b -> a to b }) { st, loc, exp, rows, (srt, sel) ->
        // Default / vanished location: the first storage's root.
        val effective = loc?.takeIf { l -> st.any { it.source.id == l.storageId && it.tree[l.path] != null } }
            ?: st.firstOrNull()?.let { FolderLocation(it.source.id, "") }
        if (effective != loc) {
            location.value = effective
            effective?.let { expanded.value = expanded.value + it }
        }
        val tree = st.firstOrNull { it.source.id == effective?.storageId }?.tree
        val (key, asc) = srt
        val sortedFiles = rows.sortedWith(comparator(key)).let { if (asc) it else it.reversed() }
        FolderUi(
            loading = false,
            storages = st,
            location = effective,
            expanded = exp,
            subfolders = if (effective != null && tree != null) tree.children(effective.path) else emptyList(),
            files = if (effective == loc) sortedFiles else emptyList(),
            sort = key,
            ascending = asc,
            selected = sel intersect rows.map { it.id }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FolderUi())

    fun open(loc: FolderLocation) {
        if (loc != location.value) selected.value = emptySet()
        location.value = loc
        // Opening a folder unfolds the tree down to it.
        expanded.value = expanded.value + FolderTree.chain(loc.path).map { FolderLocation(loc.storageId, it) }
    }

    fun up() {
        val loc = location.value ?: return
        if (loc.path.isNotEmpty()) open(loc.copy(path = FolderTree.parent(loc.path)))
    }

    fun toggleExpanded(loc: FolderLocation) {
        expanded.value = if (loc in expanded.value) expanded.value - loc else expanded.value + loc
    }

    fun setSort(key: FolderSort) {
        val (cur, asc) = sort.value
        sort.value = key to (if (cur == key) !asc else true)
    }

    fun toggleSelected(id: Long) { selected.value = selected.value.let { if (id in it) it - id else it + id } }
    fun selectAll(all: Boolean) { selected.value = if (all) ui.value.files.map { it.id }.toSet() else emptySet() }
    fun clearSelection() { selected.value = emptySet() }

    /** T07: the folder's files as shown, starting at [index]. */
    fun play(index: Int) {
        val files = ui.value.files
        if (files.isNotEmpty()) playback.playSnapshot(files.map { it.id }, index.coerceIn(0, files.size - 1))
    }

    fun ids(): List<Long> = ui.value.files.map { it.id }

    /** Selected files in display order. */
    fun selectedIds(): List<Long> = ui.value.let { u -> u.files.filter { it.id in u.selected }.map { it.id } }

    fun playSelected() {
        val ids = selectedIds()
        if (ids.isNotEmpty()) playback.playSnapshot(ids, 0)
        clearSelection()
    }

    private fun comparator(key: FolderSort): Comparator<LibraryRow> {
        val byName = compareBy(String.CASE_INSENSITIVE_ORDER) { r: LibraryRow -> r.fileName }
        return when (key) {
            FolderSort.NAME -> byName
            FolderSort.TYPE -> compareBy<LibraryRow> { it.extension.lowercase() }.then(byName)
            FolderSort.SIZE -> compareBy<LibraryRow> { it.fileSize }.then(byName)
            FolderSort.DURATION -> compareBy<LibraryRow> { it.durationMs ?: 0 }.then(byName)
        }
    }
}
