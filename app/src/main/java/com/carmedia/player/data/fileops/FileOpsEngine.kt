package com.carmedia.player.data.fileops

import com.carmedia.player.core.model.FileOperationState
import com.carmedia.player.core.model.FileOperationType
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.dao.FileOpsDao
import com.carmedia.player.data.database.dao.Relocation
import com.carmedia.player.data.database.entity.FileOperationJournalEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.data.storage.MediaFormats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

enum class ConflictPolicy { SKIP, KEEP_BOTH }

/** What the user asked for (FM-02..11). Paths are volume-relative inside the given roots. */
sealed interface FileOp {
    val type: FileOperationType

    data class Rename(val root: FsRoot, val path: String, val newName: String) : FileOp {
        override val type get() = FileOperationType.RENAME
    }

    data class Mkdir(val root: FsRoot, val parent: String, val name: String) : FileOp {
        override val type get() = FileOperationType.MKDIR
    }

    data class Delete(val root: FsRoot, val paths: List<String>) : FileOp {
        override val type get() = FileOperationType.DELETE
    }

    data class Transfer(
        val move: Boolean,
        val source: FsRoot,
        val paths: List<String>,
        val target: FsRoot,
        val targetDir: String,
        val policy: ConflictPolicy,
    ) : FileOp {
        override val type get() = if (move) FileOperationType.MOVE else FileOperationType.COPY
    }
}

enum class OpError { PLAYING, READ_ONLY, NO_SPACE, EXISTS, INTO_ITSELF, IO, CANCELLED }

data class OpProgress(
    val type: FileOperationType,
    val totalItems: Int,
    val doneItems: Int = 0,
    val totalBytes: Long = 0,
    val doneBytes: Long = 0,
    val current: String? = null,
)

data class OpResult(
    val type: FileOperationType,
    val done: Int,
    val skipped: Int = 0,
    val failed: Int = 0,
    val error: OpError? = null,
    /** Last created/renamed entry (to select it in the UI). */
    val resultPath: String? = null,
) {
    val ok: Boolean get() = error == null && failed == 0
}

/**
 * P04-06 file operations (FM-02..11, T16–T19). Rules:
 * - one operation at a time, cancellable; a partial destination file is removed;
 * - never overwrite: conflicts are skipped or renamed "name (1)" (chosen before starting);
 * - never touch the file that is playing (nor a folder containing it);
 * - cross-root move = copy, verify size, then delete the source;
 * - the library is changed only after the file system change succeeded; each top-level item is
 *   journaled PENDING → COMMITTED/FAILED so a crash in between is reconciled at next start.
 */
class FileOpsEngine(
    private val dao: FileOpsDao,
    /** Media ID currently loaded in the player. */
    private val currentMediaId: () -> Long?,
    private val mediaChanged: (Set<Long>) -> Unit,
    private val requestScan: () -> Unit,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private var job: Job? = null

    private val _progress = MutableStateFlow<OpProgress?>(null)
    val progress: StateFlow<OpProgress?> = _progress.asStateFlow()

    private val _results = MutableSharedFlow<OpResult>(extraBufferCapacity = 8)
    val results: SharedFlow<OpResult> = _results.asSharedFlow()

    val busy: Boolean get() = job?.isActive == true

    /** Runs [op] in the background; false if another operation is running. */
    fun submit(op: FileOp): Boolean {
        if (busy) return false
        job = scope.launch {
            val result = try {
                run(op)
            } catch (e: CancellationException) {
                OpResult(op.type, 0, error = OpError.CANCELLED)
            }
            _results.emit(result)
        }
        return true
    }

    fun cancel() {
        job?.cancel()
    }

    /** Top-level names of [paths] that already exist in [targetDir] (asked before a transfer). */
    suspend fun conflicts(target: FsRoot, targetDir: String, paths: List<String>): List<String> = withContext(Dispatchers.IO) {
        val existing = target.list(targetDir)?.map { it.name }?.toSet().orEmpty()
        paths.map(FileNames::name).filter { it in existing }
    }

    /** (storageId, path) of the playing file, if known. */
    suspend fun playingLocation(): Pair<Long, String>? {
        val id = currentMediaId() ?: return null
        val m = dao.media(id) ?: return null
        return m.storageId to m.relativePath
    }

    suspend fun run(op: FileOp): OpResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                when (op) {
                    is FileOp.Rename -> rename(op)
                    is FileOp.Mkdir -> mkdir(op)
                    is FileOp.Delete -> delete(op)
                    is FileOp.Transfer -> transfer(op)
                }
            } finally {
                _progress.value = null
            }
        }
    }

    // ---- guards ----

    private suspend fun touchesPlaying(root: FsRoot, paths: List<String>): Boolean {
        val (sid, playing) = playingLocation() ?: return false
        return sid == root.storageId && paths.any { FileNames.isSameOrUnder(playing, it) }
    }

    // ---- operations ----

    private suspend fun rename(op: FileOp.Rename): OpResult {
        val type = op.type
        if (!op.root.writable) return OpResult(type, 0, error = OpError.READ_ONLY)
        if (touchesPlaying(op.root, listOf(op.path))) return OpResult(type, 0, error = OpError.PLAYING)
        val newPath = FileNames.join(FileNames.parent(op.path), op.newName)
        if (newPath == op.path) return OpResult(type, 1, resultPath = newPath)
        val journal = journal(type, op.root.storageId, op.path, op.root.storageId, newPath, null)
        return try {
            val entry = op.root.rename(op.path, op.newName)
            val ids = relocateUnder(op.root, op.path, op.root, entry.path)
            commit(journal, FileNames.location(op.root.storageId, entry.path))
            mediaChanged(ids)
            OpResult(type, 1, resultPath = entry.path)
        } catch (e: IOException) {
            fail(journal, e)
            OpResult(type, 0, failed = 1, error = if (op.root.exists(newPath)) OpError.EXISTS else OpError.IO)
        }
    }

    private suspend fun mkdir(op: FileOp.Mkdir): OpResult {
        val type = op.type
        if (!op.root.writable) return OpResult(type, 0, error = OpError.READ_ONLY)
        val path = FileNames.join(op.parent, op.name)
        if (op.root.exists(path)) return OpResult(type, 0, failed = 1, error = OpError.EXISTS)
        val journal = journal(type, op.root.storageId, path, null, null, null)
        return try {
            val entry = op.root.mkdir(op.parent, op.name)
            commit(journal, null)
            OpResult(type, 1, resultPath = entry.path)
        } catch (e: IOException) {
            fail(journal, e)
            OpResult(type, 0, failed = 1, error = OpError.IO)
        }
    }

    private suspend fun delete(op: FileOp.Delete): OpResult {
        val type = op.type
        if (!op.root.writable) return OpResult(type, 0, error = OpError.READ_ONLY)
        if (touchesPlaying(op.root, op.paths)) return OpResult(type, 0, error = OpError.PLAYING)
        _progress.value = OpProgress(type, op.paths.size)
        var done = 0
        var failed = 0
        val changed = HashSet<Long>()
        for (path in op.paths) {
            currentCoroutineContext().ensureActive()
            _progress.update { it?.copy(current = FileNames.name(path)) }
            val rows = rowsUnder(op.root.storageId, path)
            val journal = journal(type, op.root.storageId, path, null, null, rows.singleOrNull()?.id)
            try {
                op.root.delete(path)
                dao.applyDelete(rows.map { it.id }, now())
                changed += rows.map { it.id }
                commit(journal, null)
                done++
            } catch (e: IOException) {
                // A folder may be partly gone: only rows whose file really disappeared change.
                val gone = rows.filter { !op.root.exists(it.relativePath) }.map { it.id }
                if (gone.isNotEmpty()) dao.applyDelete(gone, now())
                changed += gone
                fail(journal, e)
                failed++
            }
            _progress.update { it?.copy(doneItems = done + failed) }
        }
        mediaChanged(changed)
        return OpResult(type, done, failed = failed, error = if (failed > 0) OpError.IO else null)
    }

    private suspend fun transfer(op: FileOp.Transfer): OpResult {
        val type = op.type
        val src = op.source
        val dst = op.target
        if (!dst.writable || (op.move && !src.writable)) return OpResult(type, 0, error = OpError.READ_ONLY)
        if (op.move && touchesPlaying(src, op.paths)) return OpResult(type, 0, error = OpError.PLAYING)
        val sameRoot = src.sameRootAs(dst)
        // A folder can't go into itself or its own subfolder.
        if (src.storageId == dst.storageId && op.paths.any { FileNames.isSameOrUnder(op.targetDir, it) }) {
            return OpResult(type, 0, error = OpError.INTO_ITSELF)
        }
        val existing = dst.list(op.targetDir)?.map { it.name }?.toMutableSet() ?: return OpResult(type, 0, failed = op.paths.size, error = OpError.IO)

        // Plan: names at the destination (skip / keep both), then bytes to copy.
        data class Item(val path: String, val targetName: String)
        var skipped = 0
        val items = op.paths.mapNotNull { path ->
            val name = FileNames.name(path)
            when {
                // Moving onto its own folder is a no-op.
                op.move && sameRoot && FileNames.parent(path) == op.targetDir -> { skipped++; null }
                name !in existing -> Item(path, name).also { existing += name }
                op.policy == ConflictPolicy.SKIP -> { skipped++; null }
                else -> {
                    val isDir = src.stat(path)?.isDirectory == true
                    Item(path, FileNames.keepBoth(name, isDir) { it in existing }).also { existing += it.targetName }
                }
            }
        }
        val needsCopy = !(op.move && sameRoot)
        val totalBytes = if (needsCopy) items.sumOf { treeSize(src, it.path) } else 0L
        if (needsCopy) {
            val free = dst.freeBytes()
            if (free != null && totalBytes + SPACE_MARGIN > free) return OpResult(type, 0, skipped = skipped, error = OpError.NO_SPACE)
        }
        _progress.value = OpProgress(type, items.size, totalBytes = totalBytes)

        var done = 0
        var failed = 0
        var error: OpError? = null
        val changed = HashSet<Long>()
        var last: String? = null
        for (item in items) {
            currentCoroutineContext().ensureActive()
            _progress.update { it?.copy(current = FileNames.name(item.path)) }
            val targetPath = FileNames.join(op.targetDir, item.targetName)
            val rows = rowsUnder(src.storageId, item.path)
            val journal = journal(type, src.storageId, item.path, dst.storageId, targetPath, rows.singleOrNull()?.id)
            try {
                if (op.move && sameRoot) {
                    val moved = src.moveInside(item.path, op.targetDir, item.targetName)
                    if (moved != null) {
                        changed += relocateUnder(src, item.path, dst, moved.path)
                    } else {
                        changed += copyThenDelete(src, item.path, dst, op.targetDir, item.targetName)
                    }
                } else if (op.move) {
                    changed += copyThenDelete(src, item.path, dst, op.targetDir, item.targetName)
                } else {
                    val copies = ArrayList<Pair<String, FsEntry>>()
                    copyTree(src, item.path, dst, op.targetDir, item.targetName, copies)
                    insertCopies(src.storageId, dst.storageId, copies)
                }
                commit(journal, FileNames.location(dst.storageId, targetPath))
                last = targetPath
                done++
            } catch (e: IOException) {
                fail(journal, e)
                failed++
                error = if (isNoSpace(e)) OpError.NO_SPACE else OpError.IO
                if (error == OpError.NO_SPACE) break
            } catch (e: CancellationException) {
                withContext(NonCancellable) { fail(journal, IOException("cancelled")) }
                mediaChanged(changed)
                if (needsCopy) requestScan()
                throw e
            }
            _progress.update { it?.copy(doneItems = done + failed) }
        }
        mediaChanged(changed)
        if (needsCopy) requestScan()
        return OpResult(type, done, skipped, failed, error, last)
    }

    // ---- copy machinery ----

    private fun treeSize(root: FsRoot, path: String): Long {
        val e = root.stat(path) ?: return 0
        if (!e.isDirectory) return e.size
        return root.list(path).orEmpty().sumOf { treeSize(root, it.path) }
    }

    /**
     * Copies a file or folder tree to [parent]/[name]. On failure or cancel the new top-level
     * entry is removed again (the source is never touched). [copied] gets (source path, new file).
     */
    private suspend fun copyTree(src: FsRoot, path: String, dst: FsRoot, parent: String, name: String, copied: MutableList<Pair<String, FsEntry>>) {
        val top = FileNames.join(parent, name)
        try {
            copyRecursive(src, path, dst, parent, name, copied)
        } catch (e: Throwable) {
            withContext(NonCancellable) { runCatching { dst.delete(top) } }
            throw e
        }
    }

    private suspend fun copyRecursive(src: FsRoot, path: String, dst: FsRoot, parent: String, name: String, copied: MutableList<Pair<String, FsEntry>>) {
        val entry = src.stat(path) ?: throw IOException("Source missing: $path")
        if (entry.isDirectory) {
            val dir = dst.mkdir(parent, name)
            val children = src.list(path) ?: throw IOException("Cannot list: $path")
            for (c in children) copyRecursive(src, c.path, dst, dir.path, c.name, copied)
            return
        }
        val target = dst.createFile(parent, name)
        val buffer = ByteArray(BUFFER)
        src.openRead(path).use { input ->
            dst.openWrite(target).use { output ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    _progress.update { it?.copy(doneBytes = it.doneBytes + n) }
                }
            }
        }
        // Verify before anyone relies on the copy (T18): same size as the source.
        val written = dst.stat(target.path) ?: throw IOException("Copy vanished: ${target.path}")
        if (written.size != entry.size) throw IOException("Size mismatch ${written.size} != ${entry.size}: ${target.path}")
        copied += path to written
    }

    /** Cross-root move: full copy + verify, rows follow (IDs kept), then the source goes. */
    private suspend fun copyThenDelete(src: FsRoot, path: String, dst: FsRoot, parent: String, name: String): Set<Long> {
        val copies = ArrayList<Pair<String, FsEntry>>()
        copyTree(src, path, dst, parent, name, copies)
        val byPath = copies.toMap()
        val rows = rowsUnder(src.storageId, path)
        val relocations = rows.mapNotNull { m -> byPath[m.relativePath]?.let { relocation(m, dst.storageId, it) } }
        // The copy is complete and verified: the library may point at it now.
        dao.applyRelocations(relocations, now())
        try {
            withContext(NonCancellable) { src.delete(path) }
        } catch (e: IOException) {
            // Both copies exist; nothing is lost. Report it, the rescan will list the leftovers.
            AppLog.w(TAG, "Move: source not deleted $path: ${e.message}")
            throw e
        }
        return relocations.map { it.id }.toSet()
    }

    private suspend fun insertCopies(srcStorage: Long, dstStorage: Long, copies: List<Pair<String, FsEntry>>) {
        val now = now()
        val rows = copies.mapNotNull { (srcPath, e) ->
            if (MediaFormats.typeOf(e.name) == null) return@mapNotNull null
            // Copy keeps the tags already read; it is a new media ID (docs/04).
            val m = dao.mediaAt(srcStorage, srcPath) ?: return@mapNotNull null
            val folder = FileNames.parent(e.path)
            m.copy(
                id = 0,
                storageId = dstStorage,
                relativePath = e.path,
                contentUri = e.uri,
                fileName = e.name,
                folderPath = folder,
                isAvailable = true,
                missingReason = null,
                searchText = MediaScanner.searchText(m.title, e.name, m.artist, m.album, folder),
                createdAt = now,
                updatedAt = now,
            )
        }
        if (rows.isNotEmpty()) dao.insertCopies(rows, now)
    }

    // ---- library side ----

    private suspend fun rowsUnder(storageId: Long, path: String): List<MediaItemEntity> =
        dao.mediaUnder(storageId, path, TextNormalizer.escapeLike(path) + "/%")

    /** Rows at/below [from] follow to [to] (rename / same-root move). Returns their IDs. */
    private suspend fun relocateUnder(src: FsRoot, from: String, dst: FsRoot, to: String): Set<Long> {
        val rows = rowsUnder(src.storageId, from)
        if (rows.isEmpty()) return emptySet()
        val relocations = rows.mapNotNull { m ->
            val newPath = FileNames.rebase(m.relativePath, from, to)
            // Missing rows keep a sensible URI too; available ones get the real one.
            val entry = dst.stat(newPath) ?: return@mapNotNull null
            relocation(m, dst.storageId, entry)
        }
        dao.applyRelocations(relocations, now())
        return relocations.map { it.id }.toSet()
    }

    private fun relocation(m: MediaItemEntity, storageId: Long, e: FsEntry) = Relocation(
        id = m.id,
        storageId = storageId,
        path = e.path,
        name = e.name,
        uri = e.uri,
        search = MediaScanner.searchText(m.title, e.name, m.artist, m.album, FileNames.parent(e.path)),
    )

    // ---- journal ----

    private suspend fun journal(type: FileOperationType, srcStorage: Long, src: String, dstStorage: Long?, dst: String?, mediaId: Long?): Long =
        dao.insertJournal(
            FileOperationJournalEntity(
                operation = type,
                sourceUri = FileNames.location(srcStorage, src),
                destinationUri = if (dstStorage != null && dst != null) FileNames.location(dstStorage, dst) else null,
                mediaId = mediaId,
                state = FileOperationState.PENDING,
                error = null,
                updatedAt = now(),
            ),
        )

    private suspend fun commit(id: Long, destination: String?) =
        dao.finishJournal(id, FileOperationState.COMMITTED, null, destination, now())

    private suspend fun fail(id: Long, e: Exception) {
        AppLog.w(TAG, "File op $id failed: ${e.message}")
        dao.finishJournal(id, FileOperationState.FAILED, e.message?.take(300) ?: e.javaClass.simpleName, null, now())
    }

    /**
     * T19: PENDING rows left by a crash/power loss. The file system is the truth: a rename/move
     * that happened gets its library update, a half-written copy is removed, the rest is marked
     * FAILED "interrupted"; then a rescan settles anything else.
     */
    suspend fun reconcile(rootFor: suspend (Long, String) -> FsRoot?): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            val pending = dao.pending()
            for (row in pending) {
                val (srcSid, srcPath) = FileNames.parseLocation(row.sourceUri) ?: (0L to "")
                val dstLoc = row.destinationUri?.let(FileNames::parseLocation)
                val src = rootFor(srcSid, srcPath)
                val dst = dstLoc?.let { rootFor(it.first, it.second) }
                var state = FileOperationState.FAILED
                var note = "interrupted"
                runCatching {
                    when (row.operation) {
                        FileOperationType.MKDIR -> if (src?.exists(srcPath) == true) state = FileOperationState.COMMITTED
                        FileOperationType.DELETE -> if (src != null && !src.exists(srcPath)) {
                            dao.applyDelete(rowsUnder(srcSid, srcPath).map { it.id }, now())
                            state = FileOperationState.COMMITTED
                        }
                        FileOperationType.RENAME, FileOperationType.MOVE -> if (src != null && dst != null && dstLoc != null) {
                            val srcExists = src.exists(srcPath)
                            val dstEntry = dst.stat(dstLoc.second)
                            when {
                                !srcExists && dstEntry != null -> {
                                    val rows = rowsUnder(srcSid, srcPath)
                                    val rel = rows.mapNotNull { m ->
                                        dst.stat(FileNames.rebase(m.relativePath, srcPath, dstLoc.second))?.let { relocation(m, dst.storageId, it) }
                                    }
                                    dao.applyRelocations(rel, now())
                                    mediaChanged(rel.map { it.id }.toSet())
                                    state = FileOperationState.COMMITTED
                                    note = "completed after restart"
                                }
                                srcExists && dstEntry != null && !dstEntry.isDirectory -> {
                                    // Copy phase of a cross-root move: the source is intact, drop a partial copy.
                                    val srcEntry = src.stat(srcPath)
                                    if (srcEntry != null && srcEntry.size != dstEntry.size) dst.delete(dstLoc.second)
                                }
                                else -> Unit
                            }
                        }
                        FileOperationType.COPY -> if (dst != null && dstLoc != null) {
                            val d = dst.stat(dstLoc.second)
                            val s = src?.stat(srcPath)
                            if (d != null && !d.isDirectory && (s == null || s.size != d.size)) dst.delete(dstLoc.second)
                        }
                    }
                }.onFailure { note = "interrupted: ${it.message}" }
                dao.finishJournal(row.id, state, if (state == FileOperationState.COMMITTED) null else note, null, now())
                AppLog.i(TAG, "Reconciled ${row.operation} ${row.sourceUri} -> $state")
            }
            dao.prune(now() - JOURNAL_KEEP_MS)
            if (pending.isNotEmpty()) requestScan()
            pending.size
        }
    }

    private fun isNoSpace(e: IOException) = e.message?.contains("ENOSPC") == true || e.message?.contains("No space", ignoreCase = true) == true

    private fun now() = System.currentTimeMillis()

    companion object {
        private const val TAG = "FileOps"
        private const val BUFFER = 256 * 1024
        /** Keep some room on the target (FAT allocation, journal). */
        const val SPACE_MARGIN = 4L * 1024 * 1024
        private const val JOURNAL_KEEP_MS = 30L * 24 * 3600 * 1000
    }
}
