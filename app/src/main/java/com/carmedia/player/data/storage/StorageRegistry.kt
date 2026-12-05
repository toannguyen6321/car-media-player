package com.carmedia.player.data.storage

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.dao.StorageDao
import com.carmedia.player.data.database.entity.ExcludedDirectoryEntity
import com.carmedia.player.data.database.entity.ScanDirectoryEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import com.carmedia.player.di.ApplicationScope
import com.carmedia.player.diagnostics.StoragePermissions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class SourceKind { INTERNAL, REMOVABLE, FOLDER }

/** A storage as the UI shows it (top-bar chips, Settings › Storage). */
data class StorageSource(
    val id: Long,
    val stableKey: String,
    val label: String,
    val kind: SourceKind,
    val available: Boolean,
    val mediaCount: Int,
    val lastScanAt: Long?,
)

/**
 * P02-02: keeps storage_devices in step with what is mounted (StorageManager + mount
 * broadcasts + a re-check on foreground) and decides which adapter scans which root.
 *
 * Unmounting only flips storage_devices.available — media rows, favorites and playlists stay
 * (ST-04, T14); the library hides media of unavailable storages.
 */
@Singleton
class StorageRegistry @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: StorageDao,
    private val volumeMonitor: VolumeMonitor,
    private val fileApi: FileApiAdapter,
    private val mediaStore: MediaStoreAdapter,
    private val saf: SafTreeAdapter,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val syncMutex = Mutex()

    private val _becameAvailable = MutableSharedFlow<Long>(extraBufferCapacity = 16)

    /** Storage IDs that just became available (mount, SAF grant) — the scanner listens. */
    val becameAvailable: SharedFlow<Long> = _becameAvailable.asSharedFlow()

    val sources: StateFlow<List<StorageSource>> = combine(
        dao.observeAll(),
        dao.observeMediaCounts(),
        dao.observeScanDirectories(),
    ) { devices, counts, dirs ->
        val countBy = counts.associate { it.storageId to it.count }
        val safOnly = dirs.map { it.storageId }.toSet()
        devices
            .filter { it.stableKey != LEGACY_KEY }
            // Hide never-scanned, unavailable volumes that hold nothing (e.g. an old card slot).
            .filter { it.available || (countBy[it.id] ?: 0) > 0 || it.id in safOnly }
            .map { d ->
                StorageSource(
                    id = d.id,
                    stableKey = d.stableKey,
                    label = d.label,
                    kind = when {
                        d.stableKey == StorageKeys.PRIMARY -> SourceKind.INTERNAL
                        d.stableKey.startsWith("saf:") -> SourceKind.FOLDER
                        else -> SourceKind.REMOVABLE
                    },
                    available = d.available,
                    mediaCount = countBy[d.id] ?: 0,
                    lastScanAt = d.lastScanAt,
                )
            }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val scanDirectories: StateFlow<List<ScanDirectoryEntity>> =
        dao.observeScanDirectories().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val excludedDirectories: StateFlow<List<ExcludedDirectoryEntity>> =
        dao.observeExcluded().stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun start() {
        scope.launch { volumeMonitor.volumes.collect { sync(it) } }
    }

    /** Re-check on foreground (some OEMs mount USB without a broadcast we can see). */
    fun refresh() = volumeMonitor.refresh()

    private suspend fun sync(volumes: List<VolumeInfo>) = syncMutex.withLock {
        val now = System.currentTimeMillis()
        val mounted = volumes.filter { it.isMounted }.associateBy { StorageKeys.forVolume(it.isPrimary, it.uuid, it.path) }
        val treeStorages = dao.scanDirectories().groupBy { it.storageId }
        // Insert newly seen volumes.
        for ((key, v) in mounted) {
            if (dao.byKey(key) == null) {
                val id = dao.insert(
                    StorageDeviceEntity(
                        stableKey = key,
                        volumeUuid = v.uuid,
                        label = v.description.ifBlank { key },
                        mountPath = v.path,
                        available = false, // flipped below, so "became available" fires once
                        lastSeen = now,
                    ),
                )
                AppLog.i(TAG, "New storage $id $key (${v.description})")
            }
        }
        for (d in dao.all()) {
            if (d.stableKey == LEGACY_KEY) continue
            val v = mounted[d.stableKey]
            val available = when {
                v != null -> true
                treeStorages[d.id] != null -> withContext(Dispatchers.IO) { treeStorages.getValue(d.id).any { treeReadable(it) } }
                else -> false
            }
            val updated = d.copy(
                available = available,
                mountPath = v?.path ?: d.mountPath,
                volumeUuid = v?.uuid ?: d.volumeUuid,
                label = v?.description?.takeIf { it.isNotBlank() } ?: d.label,
                lastSeen = if (available) now else d.lastSeen,
            )
            if (updated != d) dao.update(updated)
            if (available && !d.available) {
                AppLog.i(TAG, "Storage available: ${d.id} ${d.stableKey}")
                _becameAvailable.tryEmit(d.id)
            } else if (!available && d.available) {
                AppLog.i(TAG, "Storage unavailable: ${d.id} ${d.stableKey}")
            }
        }
    }

    private fun treeReadable(dir: ScanDirectoryEntity): Boolean {
        val uri = dir.treeUri?.let(Uri::parse) ?: return false
        val root = ScanRoot("", AdapterKind.SAF_TREE, uri.toString(), dir.relativePath)
        if (!saf.capabilities(root).canRead) return false
        return runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
            context.contentResolver.query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)
                ?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
    }

    data class StorageRoots(val storage: StorageDeviceEntity, val roots: List<ScanRoot>, val excluded: List<String>)

    /**
     * Roots to scan per available storage. Whole volumes go through the File API on Android 9/10
     * and MediaStore on 11+; picked SAF folders are used where no whole-volume root exists
     * (typically an OEM head unit that does not expose USB as a volume).
     */
    suspend fun resolveRoots(): List<StorageRoots> = withContext(Dispatchers.IO) {
        val permission = StoragePermissions.granted(context).values.all { it }
        val volumes = volumeMonitor.volumes.value.filter { it.isMounted }
        val msVolumes = mediaStore.volumeNames()
        val trees = dao.scanDirectories().groupBy { it.storageId }
        val excluded = dao.excluded().groupBy({ it.storageId }, { it.relativePath })
        dao.all().filter { it.available && it.stableKey != LEGACY_KEY }.mapNotNull { storage ->
            val volume = volumes.firstOrNull { StorageKeys.forVolume(it.isPrimary, it.uuid, it.path) == storage.stableKey }
            val whole: ScanRoot? = if (permission && volume != null) wholeVolumeRoot(storage.stableKey, volume, msVolumes) else null
            val roots = if (whole != null) {
                listOf(whole)
            } else {
                trees[storage.id].orEmpty().mapNotNull { dir ->
                    dir.treeUri?.let { ScanRoot(storage.stableKey, AdapterKind.SAF_TREE, it, dir.relativePath) }
                }
            }
            if (roots.isEmpty()) null else StorageRoots(storage, roots, excluded[storage.id].orEmpty())
        }
    }

    /** A storage as the file manager sees it (P04-07). */
    data class FileRoots(val storage: StorageDeviceEntity, val mountPath: String?, val whole: ScanRoot?, val trees: List<ScanRoot>)

    /**
     * Like [resolveRoots] but every way in: the whole volume (if any) AND the picked SAF folders.
     * On Android 4.4+ removable volumes are read-only through java.io, so a picked folder is
     * often the only writable root of a USB stick (FM, T20).
     */
    suspend fun fileRoots(): List<FileRoots> = withContext(Dispatchers.IO) {
        val permission = StoragePermissions.granted(context).values.all { it }
        val volumes = volumeMonitor.volumes.value.filter { it.isMounted }
        val msVolumes = mediaStore.volumeNames()
        val trees = dao.scanDirectories().groupBy { it.storageId }
        dao.all().filter { it.available && it.stableKey != LEGACY_KEY }.mapNotNull { storage ->
            val volume = volumes.firstOrNull { StorageKeys.forVolume(it.isPrimary, it.uuid, it.path) == storage.stableKey }
            val whole = if (permission && volume != null) wholeVolumeRoot(storage.stableKey, volume, msVolumes) else null
            val saf = trees[storage.id].orEmpty().mapNotNull { dir ->
                dir.treeUri?.let { ScanRoot(storage.stableKey, AdapterKind.SAF_TREE, it, dir.relativePath) }
            }
            if (whole == null && saf.isEmpty()) null else FileRoots(storage, volume?.path ?: storage.mountPath, whole, saf)
        }
    }

    private fun wholeVolumeRoot(key: String, volume: VolumeInfo, msVolumes: Set<String>): ScanRoot? {
        val path = volume.path
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q && path != null && File(path).canRead()) {
            return ScanRoot(key, AdapterKind.FILE_API, path, "")
        }
        val msName = if (volume.isPrimary) "external_primary" else volume.uuid?.lowercase()
        if (msName != null && msName in msVolumes) return ScanRoot(key, AdapterKind.MEDIA_STORE, msName, "")
        return null
    }

    fun adapterFor(kind: AdapterKind): StorageAdapter = when (kind) {
        AdapterKind.FILE_API -> fileApi
        AdapterKind.MEDIA_STORE -> mediaStore
        AdapterKind.SAF_TREE -> saf
    }

    // ---- manual folders and exclusions (P02-07, ST-08, ST-10) ----

    /** A folder picked with ACTION_OPEN_DOCUMENT_TREE. Returns the storage ID it belongs to. */
    suspend fun addTree(tree: Uri): Long = syncMutex.withLock {
        saf.persist(tree)
        val loc = StorageKeys.forTree(tree.authority, DocumentsContract.getTreeDocumentId(tree))
        val now = System.currentTimeMillis()
        val existing = dao.byKey(loc.storageKey)
        val storageId = existing?.id ?: dao.insert(
            StorageDeviceEntity(
                stableKey = loc.storageKey,
                volumeUuid = loc.storageKey.removePrefix("uuid:").takeIf { loc.storageKey.startsWith("uuid:") },
                label = treeLabel(tree),
                mountPath = null,
                available = false,
                lastSeen = now,
            ),
        )
        if (dao.scanDirectories().none { it.treeUri == tree.toString() }) {
            dao.insertScanDirectory(ScanDirectoryEntity(storageId = storageId, treeUri = tree.toString(), relativePath = loc.relativePath))
        }
        AppLog.i(TAG, "Added folder ${loc.storageKey}/${loc.relativePath}")
        storageId
    }.also { sync(volumeMonitor.volumes.value) }

    suspend fun removeTree(dir: ScanDirectoryEntity) {
        dir.treeUri?.let { saf.release(Uri.parse(it)) }
        dao.deleteScanDirectory(dir.id)
        sync(volumeMonitor.volumes.value)
    }

    /** Exclude a folder picked with the tree picker; its media disappear from the library at once. */
    suspend fun addExcluded(tree: Uri): Boolean {
        val loc = StorageKeys.forTree(tree.authority, DocumentsContract.getTreeDocumentId(tree))
        val storage = dao.byKey(loc.storageKey) ?: return false
        if (loc.relativePath.isEmpty()) return false // never exclude a whole volume this way
        dao.insertExcluded(ExcludedDirectoryEntity(storageId = storage.id, relativePath = loc.relativePath))
        dao.hideExcluded(storage.id, TextNormalizer.escapeLike(loc.relativePath) + "/%")
        return true
    }

    suspend fun removeExcluded(dir: ExcludedDirectoryEntity) {
        dao.deleteExcluded(dir.id)
        _becameAvailable.tryEmit(dir.storageId) // rescan to bring its media back
    }

    private fun treeLabel(tree: Uri): String {
        val docId = DocumentsContract.getTreeDocumentId(tree)
        return docId.substringAfterLast('/').substringAfterLast(':').ifBlank { docId }
    }

    companion object {
        private const val TAG = "Storage"

        /** Phase 01 temporary import; superseded by the scanner (migration 1->2 disables it). */
        const val LEGACY_KEY = "mediastore:external"
    }
}
