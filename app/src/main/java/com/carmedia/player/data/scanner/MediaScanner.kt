package com.carmedia.player.data.scanner

import com.carmedia.player.core.util.AppLog
import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.dao.ScanDao
import com.carmedia.player.data.database.dao.ScanIndexRow
import com.carmedia.player.data.database.dao.StorageDao
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.MetadataState
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.data.storage.FoundFile
import com.carmedia.player.data.storage.StorageKeys
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.di.ApplicationScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class ScanProgress(
    val running: Boolean = false,
    /** Label of the storage being scanned. */
    val storage: String? = null,
    val filesFound: Int = 0,
    val lastFinishedAt: Long? = null,
    /** Storages whose last scan did not complete (I/O error); missing-marking was skipped for them. */
    val failedStorages: List<String> = emptyList(),
    val cancelled: Boolean = false,
)

/**
 * P02-03: background scanner. Enumerates each root in batches through its adapter, upserts by
 * (storage, relative path) so media IDs are stable and 10k files never duplicate, and only after
 * a root was listed COMPLETELY marks what was not seen as missing (ST-05..09, T03).
 * A cancelled or failed scan never marks anything missing.
 */
@Singleton
class MediaScanner @Inject constructor(
    private val registry: StorageRegistry,
    private val scanDao: ScanDao,
    private val storageDao: StorageDao,
    private val metadata: MetadataExtractor,
    private val settings: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _progress = MutableStateFlow(ScanProgress())
    val progress: StateFlow<ScanProgress> = _progress.asStateFlow()

    private val requests = Channel<Unit>(Channel.CONFLATED)
    private var current: Job? = null

    fun start() {
        scope.launch(Dispatchers.IO) {
            for (r in requests) {
                val job = launch { runScan() }
                current = job
                job.join()
                current = null
            }
        }
        // Subscribe before the registry starts so no "became available" event is missed.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            registry.becameAvailable.collect { if (settings.settings.first().autoScan) requestScan() }
        }
        scope.launch { if (settings.settings.first().autoScan) requestScan() }
    }

    /** Coalesced: a request while scanning runs one more pass afterwards. */
    fun requestScan() {
        requests.trySend(Unit)
    }

    fun cancel() {
        current?.cancel()
    }

    private suspend fun runScan() {
        val started = System.currentTimeMillis()
        _progress.update { it.copy(running = true, filesFound = 0, storage = null, cancelled = false) }
        val failed = mutableListOf<String>()
        try {
            val storages = registry.resolveRoots()
            AppLog.i(TAG, "Scan start: ${storages.joinToString { "${it.storage.stableKey}${it.roots.map { r -> r.kind }}" }}")
            for (s in storages) {
                _progress.update { it.copy(storage = s.storage.label) }
                if (!scanStorage(s)) failed += s.storage.label
            }
            AppLog.i(TAG, "Scan done in ${System.currentTimeMillis() - started}ms, ${_progress.value.filesFound} files, failed=$failed")
            _progress.update { it.copy(running = false, storage = null, lastFinishedAt = System.currentTimeMillis(), failedStorages = failed) }
        } catch (e: CancellationException) {
            AppLog.w(TAG, "Scan cancelled")
            _progress.update { it.copy(running = false, storage = null, cancelled = true) }
            throw e
        } finally {
            metadata.kick()
        }
    }

    /** Returns true if every root of the storage was listed completely. */
    private suspend fun scanStorage(s: StorageRegistry.StorageRoots): Boolean {
        val storageId = s.storage.id
        val generation = scanDao.maxGeneration() + 1
        val index = HashMap<String, ScanIndexRow?>().apply { scanDao.index(storageId).forEach { put(it.relativePath, it) } }
        var allOk = true
        for (root in s.roots) {
            val adapter = registry.adapterFor(root.kind)
            try {
                adapter.enumerate(root, s.excluded) { batch -> apply(storageId, generation, batch, index) }
                // Complete listing of this root: whatever was not seen there is gone.
                val like = TextNormalizer.escapeLike(root.basePath) + "/%"
                val missing = scanDao.markMissing(storageId, generation, root.basePath, like, System.currentTimeMillis())
                if (missing > 0) AppLog.i(TAG, "${s.storage.stableKey}/${root.basePath}: $missing missing")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allOk = false
                AppLog.e(TAG, "Scan of ${root.kind} ${root.location} failed; nothing marked missing", e)
            }
        }
        if (allOk) storageDao.setLastScan(storageId, System.currentTimeMillis())
        return allOk
    }

    private suspend fun apply(storageId: Long, generation: Long, batch: List<FoundFile>, index: HashMap<String, ScanIndexRow?>) {
        val now = System.currentTimeMillis()
        val inserts = ArrayList<MediaItemEntity>()
        val changed = ArrayList<Pair<ScanIndexRow, FoundFile>>()
        val touches = ArrayList<Pair<Long, String>>()
        for (f in batch) {
            if (!index.containsKey(f.relativePath)) {
                inserts += newEntity(storageId, generation, f, now)
                index[f.relativePath] = null // seen in this scan (overlapping roots must not insert twice)
                continue
            }
            val row = index[f.relativePath] ?: continue
            if (row.fileSize == f.size && row.modifiedAt == f.modifiedAt) touches += row.id to f.uri else changed += row to f
        }
        val updates = if (changed.isEmpty()) emptyList() else {
            val current = scanDao.getMany(changed.map { it.first.id }).associateBy { it.id }
            changed.mapNotNull { (row, f) ->
                // File content changed: refresh basic fields, re-read tags; the media ID stays.
                current[row.id]?.let { old ->
                    newEntity(storageId, generation, f, now).copy(id = old.id, createdAt = old.createdAt)
                }
            }
        }
        scanDao.applyBatch(inserts, updates, touches, generation, now)
        _progress.update { it.copy(filesFound = it.filesFound + batch.size) }
    }

    private fun newEntity(storageId: Long, generation: Long, f: FoundFile, now: Long): MediaItemEntity {
        val folder = StorageKeys.parent(f.relativePath)
        return MediaItemEntity(
            storageId = storageId,
            relativePath = f.relativePath,
            contentUri = f.uri,
            fileName = f.name,
            mediaType = f.type,
            extension = com.carmedia.player.data.storage.MediaFormats.extension(f.name),
            mimeType = f.mimeType,
            title = f.title,
            artist = f.artist,
            album = f.album,
            genre = null,
            durationMs = f.durationMs,
            fileSize = f.size,
            modifiedAt = f.modifiedAt,
            width = null,
            height = null,
            bitrate = null,
            sampleRate = null,
            thumbnailPath = null,
            fingerprint = null,
            searchText = searchText(f.title, f.name, f.artist, f.album, folder),
            scanGeneration = generation,
            createdAt = now,
            updatedAt = now,
            folderPath = folder,
            metadataState = MetadataState.PENDING,
        )
    }

    companion object {
        private const val TAG = "Scanner"

        /** title, file name, artist, album, folder name — normalized (ML-05). */
        fun searchText(title: String?, fileName: String, artist: String?, album: String?, folder: String): String =
            TextNormalizer.searchText(title, fileName, artist, album, folder.substringAfterLast('/'))
    }
}
