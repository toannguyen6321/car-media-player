package com.carmedia.player.ui.files

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.R
import com.carmedia.player.core.model.FileOperationType
import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.dao.FileOpsDao
import com.carmedia.player.data.database.dao.LibraryDao
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.fileops.ConflictPolicy
import com.carmedia.player.data.fileops.FileNames
import com.carmedia.player.data.fileops.FileLocations
import com.carmedia.player.data.fileops.FileOp
import com.carmedia.player.data.fileops.FileOpsEngine
import com.carmedia.player.data.fileops.FsEntry
import com.carmedia.player.data.fileops.FsLocation
import com.carmedia.player.data.fileops.OpError
import com.carmedia.player.data.fileops.OpProgress
import com.carmedia.player.data.fileops.OpResult
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.playback.session.PlaybackStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class FileSort { NAME, TYPE, SIZE, MODIFIED }

data class FileRef(val locationKey: String, val path: String)

data class Usage(val label: String, val used: Long, val total: Long)

data class FileManagerUi(
    val loading: Boolean = true,
    val locations: List<FsLocation> = emptyList(),
    val current: FileRef? = null,
    val entries: List<FsEntry> = emptyList(),
    /** Library rows of media files in the current folder, by file name (thumbnails, duration). */
    val media: Map<String, LibraryRow> = emptyMap(),
    val listError: Boolean = false,
    val expanded: Set<FileRef> = emptySet(),
    /** Sub-folders per opened tree node. */
    val treeChildren: Map<FileRef, List<FsEntry>> = emptyMap(),
    val sort: FileSort = FileSort.NAME,
    val ascending: Boolean = true,
    val selected: Set<String> = emptySet(),
    val usage: Usage? = null,
    val progress: OpProgress? = null,
) {
    val location: FsLocation? get() = locations.firstOrNull { it.key == current?.locationKey }
    val writable: Boolean get() = location?.let { it.fs != null && it.readOnly == null } == true
    val selectedEntries: List<FsEntry> get() = entries.filter { it.path in selected }
    val selectedBytes: Long get() = selectedEntries.sumOf { it.size }
}

/** Ask before a copy/move whose names already exist at the target (FM-10). */
data class ConflictQuestion(val op: FileOp.Transfer, val names: List<String>)

/** Facts for the physical delete confirmation (P04-08, T17). */
data class DeleteQuestion(
    val paths: List<String>,
    val files: Int,
    val folders: Int,
    val mediaCount: Int,
    val favorites: Int,
    val playlists: Int,
)

/**
 * P04-07 File manager (File Manager.png): browse every location (whole volume, picked SAF
 * folders), select, copy/move/rename/delete/mkdir through [FileOpsEngine]; read-only places show
 * guidance instead of failing (T20).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FileManagerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locations: FileLocations,
    private val engine: FileOpsEngine,
    private val fileOpsDao: FileOpsDao,
    private val libraryDao: LibraryDao,
    registry: StorageRegistry,
    private val playback: PlaybackStateHolder,
) : ViewModel() {
    private val _ui = MutableStateFlow(FileManagerUi())
    val ui: StateFlow<FileManagerUi> = _ui.asStateFlow()

    val conflict = MutableStateFlow<ConflictQuestion?>(null)
    val deleting = MutableStateFlow<DeleteQuestion?>(null)

    init {
        // Locations follow mounts / picked folders.
        viewModelScope.launch {
            registry.sources.map { list -> list.map { it.id to it.available } }.distinctUntilChanged().collect { reloadLocations() }
        }
        viewModelScope.launch { engine.progress.collect { p -> _ui.update { it.copy(progress = p) } } }
        viewModelScope.launch {
            engine.results.collect { r ->
                report(r)
                refresh(select = r.resultPath)
            }
        }
        // Library info for the current folder (thumbnails, duration).
        viewModelScope.launch {
            _ui.map { u -> u.location?.storage?.id to u.current?.path }.distinctUntilChanged().flatMapLatest { (sid, path) ->
                if (sid == null || path == null) flowOf(emptyList()) else libraryDao.observeFolder(sid, path)
            }.collect { rows -> _ui.update { it.copy(media = rows.associateBy { r -> r.fileName }) } }
        }
    }

    private suspend fun reloadLocations() {
        val locs = withContext(Dispatchers.IO) { runCatching { locations.load() }.getOrDefault(emptyList()) }
        val cur = _ui.value.current?.takeIf { c -> locs.any { it.key == c.locationKey && it.fs != null } }
            ?: locs.firstOrNull { it.fs != null }?.let { FileRef(it.key, it.basePath) }
        _ui.update { it.copy(loading = false, locations = locs, treeChildren = emptyMap()) }
        if (cur != null) {
            open(cur, keepSelection = false)
            expandTo(cur)
        } else {
            _ui.update { it.copy(current = null, entries = emptyList(), usage = null) }
        }
    }

    // ---- navigation ----

    fun open(ref: FileRef, keepSelection: Boolean = false) {
        val loc = _ui.value.locations.firstOrNull { it.key == ref.locationKey } ?: return
        val fs = loc.fs ?: return
        viewModelScope.launch {
            val (list, usage) = withContext(Dispatchers.IO) {
                val l = fs.list(ref.path)?.filterNot { it.name.startsWith('.') }
                val total = fs.totalBytes()
                val free = fs.freeBytes()
                l to if (total != null && free != null) Usage(loc.storage.label, total - free, total) else null
            }
            _ui.update {
                it.copy(
                    current = ref,
                    entries = sorted(list.orEmpty(), it.sort, it.ascending),
                    listError = list == null,
                    usage = usage,
                    selected = if (keepSelection) it.selected intersect list.orEmpty().map { e -> e.path }.toSet() else emptySet(),
                )
            }
        }
        expandTo(ref)
    }

    fun up() {
        val u = _ui.value
        val cur = u.current ?: return
        val base = u.location?.basePath ?: return
        if (cur.path != base) open(cur.copy(path = FileNames.parent(cur.path)))
    }

    fun refresh(select: String? = null) {
        val cur = _ui.value.current ?: return
        _ui.update { it.copy(treeChildren = emptyMap()) }
        open(cur, keepSelection = select == null)
        _ui.value.expanded.forEach { loadChildren(it) }
        if (select != null) _ui.update { it.copy(selected = emptySet()) }
    }

    private fun expandTo(ref: FileRef) {
        val base = _ui.value.locations.firstOrNull { it.key == ref.locationKey }?.basePath ?: return
        var p = ref.path
        val chain = ArrayList<String>()
        while (true) {
            chain += p
            if (p == base || p.isEmpty()) break
            p = FileNames.parent(p)
        }
        chain.forEach { setExpanded(FileRef(ref.locationKey, it), true) }
    }

    fun toggleExpanded(ref: FileRef) = setExpanded(ref, ref !in _ui.value.expanded)

    private fun setExpanded(ref: FileRef, open: Boolean) {
        _ui.update { it.copy(expanded = if (open) it.expanded + ref else it.expanded - ref) }
        if (open && ref !in _ui.value.treeChildren) loadChildren(ref)
    }

    private fun loadChildren(ref: FileRef) {
        val fs = _ui.value.locations.firstOrNull { it.key == ref.locationKey }?.fs ?: return
        viewModelScope.launch {
            val dirs = withContext(Dispatchers.IO) {
                fs.list(ref.path).orEmpty().filter { it.isDirectory && !it.name.startsWith('.') }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            }
            _ui.update { it.copy(treeChildren = it.treeChildren + (ref to dirs)) }
        }
    }

    // ---- sort & selection ----

    fun setSort(s: FileSort) = _ui.update {
        val asc = if (it.sort == s) !it.ascending else true
        it.copy(sort = s, ascending = asc, entries = sorted(it.entries, s, asc))
    }

    fun toggle(path: String) = _ui.update { it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path) }
    fun selectAll(all: Boolean) = _ui.update { it.copy(selected = if (all) it.entries.map { e -> e.path }.toSet() else emptySet()) }
    fun clearSelection() = _ui.update { it.copy(selected = emptySet()) }

    private fun sorted(list: List<FsEntry>, s: FileSort, asc: Boolean): List<FsEntry> {
        val byName = compareBy(String.CASE_INSENSITIVE_ORDER) { e: FsEntry -> e.name }
        val c = when (s) {
            FileSort.NAME -> byName
            FileSort.TYPE -> compareBy<FsEntry> { it.name.substringAfterLast('.', "").lowercase() }.then(byName)
            FileSort.SIZE -> compareBy<FsEntry> { it.size }.then(byName)
            FileSort.MODIFIED -> compareBy<FsEntry> { it.modifiedAt }.then(byName)
        }
        val (dirs, files) = list.partition { it.isDirectory }
        // Folders always first, like the mockup and every file manager.
        return dirs.sortedWith(byName) + files.sortedWith(c).let { if (asc) it else it.reversed() }
    }

    // ---- media actions on the selection (play / playlist / favorite) ----

    /** Available media rows of the selected files and of everything inside selected folders. */
    suspend fun selectedMediaIds(paths: Collection<String> = _ui.value.selected, availableOnly: Boolean = true): List<Long> {
        val sid = _ui.value.location?.storage?.id ?: return emptyList()
        return withContext(Dispatchers.IO) {
            paths.sortedWith(String.CASE_INSENSITIVE_ORDER).flatMap { p ->
                fileOpsDao.mediaUnder(sid, p, TextNormalizer.escapeLike(p) + "/%")
                    .filter { !availableOnly || it.isAvailable }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.relativePath })
                    .map { it.id }
            }.distinct()
        }
    }

    fun playSelection() = viewModelScope.launch {
        val ids = selectedMediaIds()
        if (ids.isEmpty()) toast(R.string.files_no_media) else playback.playSnapshot(ids, 0)
    }

    /** Tapping a media file plays the folder's media from it (T07 with the folder as the list). */
    fun playFile(entry: FsEntry) = viewModelScope.launch {
        val files = _ui.value.entries.filter { !it.isDirectory }
        val ids = selectedMediaIds(files.map { it.path })
        val tapped = selectedMediaIds(listOf(entry.path)).firstOrNull()
        if (tapped == null) {
            toast(R.string.files_not_in_library)
            return@launch
        }
        playback.playSnapshot(ids, ids.indexOf(tapped).coerceAtLeast(0))
    }

    // ---- file operations ----

    fun rename(entry: FsEntry, newName: String) {
        submit(FileOp.Rename(fs() ?: return, entry.path, newName))
    }

    fun mkdir(name: String) {
        val cur = _ui.value.current ?: return
        submit(FileOp.Mkdir(fs() ?: return, cur.path, name))
    }

    /** Collect the delete facts first; the dialog confirms (T17). */
    fun askDelete(paths: List<String>) = viewModelScope.launch {
        val entries = _ui.value.entries.filter { it.path in paths }
        // Missing rows under these paths lose their references too, so count them all.
        val ids = selectedMediaIds(paths, availableOnly = false)
        val playing = engine.playingLocation()
        val sid = _ui.value.location?.storage?.id
        if (playing != null && playing.first == sid && paths.any { FileNames.isSameOrUnder(playing.second, it) }) {
            toast(R.string.files_error_playing)
            return@launch
        }
        deleting.value = DeleteQuestion(
            paths = paths,
            files = entries.count { !it.isDirectory },
            folders = entries.count { it.isDirectory },
            mediaCount = ids.size,
            favorites = if (ids.isEmpty()) 0 else withContext(Dispatchers.IO) { ids.chunked(900).sumOf { fileOpsDao.favoriteCount(it) } },
            playlists = if (ids.isEmpty()) 0 else withContext(Dispatchers.IO) { fileOpsDao.playlistCount(ids.take(900)) },
        )
    }

    fun confirmDelete() {
        val q = deleting.value ?: return
        deleting.value = null
        submit(FileOp.Delete(fs() ?: return, q.paths))
    }

    /** Copy/move [paths] of the current location to [target]; asks first if names collide. */
    fun transfer(move: Boolean, paths: List<String>, target: FileRef) = viewModelScope.launch {
        val src = fs() ?: return@launch
        val dst = _ui.value.locations.firstOrNull { it.key == target.locationKey }?.fs ?: return@launch
        val op = FileOp.Transfer(move, src, paths, dst, target.path, ConflictPolicy.SKIP)
        val names = engine.conflicts(dst, target.path, paths)
        // Moving within the same folder is a no-op, not a conflict.
        val real = if (move && src.sameRootAs(dst) && paths.all { FileNames.parent(it) == target.path }) emptyList() else names
        if (real.isEmpty()) submit(op) else conflict.value = ConflictQuestion(op, real)
    }

    fun resolveConflict(policy: ConflictPolicy?) {
        val q = conflict.value ?: return
        conflict.value = null
        if (policy != null) submit(q.op.copy(policy = policy))
    }

    fun cancelOperation() = engine.cancel()

    private fun submit(op: FileOp) {
        if (!engine.submit(op)) toast(R.string.files_busy)
    }

    private fun fs() = _ui.value.location?.fs

    /** Sub-folders of [ref] for the destination picker. */
    suspend fun folders(ref: FileRef): List<FsEntry> = withContext(Dispatchers.IO) {
        _ui.value.locations.firstOrNull { it.key == ref.locationKey }?.fs?.list(ref.path).orEmpty()
            .filter { it.isDirectory && !it.name.startsWith('.') }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    private fun report(r: OpResult) {
        val res = context.resources
        val text = when (r.error) {
            OpError.PLAYING -> context.getString(R.string.files_error_playing)
            OpError.READ_ONLY -> context.getString(R.string.files_error_read_only)
            OpError.NO_SPACE -> context.getString(R.string.files_error_space)
            OpError.EXISTS -> context.getString(R.string.files_error_exists)
            OpError.INTO_ITSELF -> context.getString(R.string.files_error_into_itself)
            OpError.CANCELLED -> context.getString(R.string.files_cancelled)
            OpError.IO -> res.getQuantityString(R.plurals.files_failed, r.failed.coerceAtLeast(1), r.failed.coerceAtLeast(1))
            null -> when (r.type) {
                FileOperationType.RENAME -> context.getString(R.string.files_done_rename)
                FileOperationType.MKDIR -> context.getString(R.string.files_done_mkdir)
                FileOperationType.DELETE -> res.getQuantityString(R.plurals.files_done_delete, r.done, r.done)
                FileOperationType.COPY -> res.getQuantityString(R.plurals.files_done_copy, r.done, r.done)
                FileOperationType.MOVE -> res.getQuantityString(R.plurals.files_done_move, r.done, r.done)
            }
        }
        val skipped = if (r.skipped > 0) " " + res.getQuantityString(R.plurals.files_skipped, r.skipped, r.skipped) else ""
        Toast.makeText(context, text + skipped, Toast.LENGTH_LONG).show()
    }

    private fun toast(res: Int) = Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
}
