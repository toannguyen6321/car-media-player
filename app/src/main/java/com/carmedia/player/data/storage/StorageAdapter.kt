package com.carmedia.player.data.storage

import com.carmedia.player.core.model.MediaType

/** Which adapter reads a root (P02-01). */
enum class AdapterKind { FILE_API, MEDIA_STORE, SAF_TREE }

/** What can be done on a root. File operations (Phase 04) must check these first (FM, T20). */
data class StorageCapabilities(
    val canRead: Boolean,
    val canWrite: Boolean,
    val canRename: Boolean,
    val canDelete: Boolean,
) {
    companion object {
        val NONE = StorageCapabilities(false, false, false, false)
        val READ_ONLY = StorageCapabilities(true, false, false, false)
        val FULL = StorageCapabilities(true, true, true, true)
    }
}

/** One place to scan: a whole volume (File API / MediaStore) or a picked folder (SAF). */
data class ScanRoot(
    val storageKey: String,
    val kind: AdapterKind,
    /** File API: mount path. MediaStore: volume name. SAF: tree URI. */
    val location: String,
    /** Relative path this root covers ("" = whole volume). Missing detection is limited to it. */
    val basePath: String,
)

/** A media file found by an adapter. Optional tags come for free from MediaStore. */
data class FoundFile(
    val relativePath: String,
    val uri: String,
    val name: String,
    val type: MediaType,
    val size: Long,
    val modifiedAt: Long,
    val mimeType: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long? = null,
)

/**
 * Enumerates media under a root in batches (bounded memory, cancellable between batches).
 * Implementations skip hidden folders, folders with `.nomedia` and the excluded prefixes.
 */
interface StorageAdapter {
    val kind: AdapterKind

    fun capabilities(root: ScanRoot): StorageCapabilities

    /** Throws on I/O failure so the scanner never treats a partial listing as complete. */
    suspend fun enumerate(root: ScanRoot, excluded: List<String>, onBatch: suspend (List<FoundFile>) -> Unit)

    companion object {
        const val BATCH = 200
    }
}

/** Shared folder filtering rules (ST-10). */
internal object FolderRules {
    fun skipDirectory(relativePath: String, name: String, excluded: List<String>): Boolean =
        name.startsWith('.') ||
            // App-private data and Android system folders never contain the user's media.
            (relativePath == "Android" || relativePath == "LOST.DIR") ||
            excluded.any { StorageKeys.isUnder(relativePath, it) }
}
