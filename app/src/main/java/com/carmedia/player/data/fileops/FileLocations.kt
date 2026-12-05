package com.carmedia.player.data.fileops

import android.content.Context
import android.net.Uri
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import com.carmedia.player.data.storage.AdapterKind
import com.carmedia.player.data.storage.SafTreeAdapter
import com.carmedia.player.data.storage.StorageRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Why a location can be browsed but not changed (T20): the UI turns this into guidance. */
enum class ReadOnlyReason {
    /** Android 11+: only MediaStore access; pick the folder to edit it. */
    MEDIA_STORE,
    /** Removable volume through java.io (Android 4.4+): pick the folder to edit it. */
    VOLUME,
    /** The picked folder was granted read-only or the grant was revoked. */
    SAF_GRANT,
}

/** One top-level entry of the file manager tree: a whole volume or a picked folder. */
data class FsLocation(
    val key: String,
    val storage: StorageDeviceEntity,
    /** Null when the location can't be listed at all (MediaStore-only). */
    val fs: FsRoot?,
    val readOnly: ReadOnlyReason?,
) {
    val basePath: String get() = fs?.basePath.orEmpty()
}

/** Builds the file manager locations from the registry (P04-07). */
@Singleton
class FileLocations @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: StorageRegistry,
    private val saf: SafTreeAdapter,
) {
    suspend fun load(): List<FsLocation> = registry.fileRoots().flatMap { r ->
        buildList {
            r.whole?.let { whole ->
                when (whole.kind) {
                    AdapterKind.FILE_API -> {
                        val fs = FileApiFs(r.storage.id, whole.location)
                        add(FsLocation("w${r.storage.id}", r.storage, fs, if (fs.writable) null else ReadOnlyReason.VOLUME))
                    }
                    else -> add(FsLocation("w${r.storage.id}", r.storage, null, ReadOnlyReason.MEDIA_STORE))
                }
            }
            r.trees.forEach { t ->
                val caps = saf.capabilities(t)
                if (!caps.canRead) return@forEach
                val fs = SafFs(context, r.storage.id, Uri.parse(t.location), t.basePath, caps.canWrite, r.mountPath)
                add(FsLocation("t${r.storage.id}:${t.location}", r.storage, fs, if (caps.canWrite) null else ReadOnlyReason.SAF_GRANT))
            }
        }
    }

    /** For journal reconciliation: a writable root of [storageId] that covers [path]. */
    suspend fun rootFor(storageId: Long, path: String, cached: List<FsLocation>? = null): FsRoot? =
        (cached ?: load()).filter { it.storage.id == storageId && it.fs != null && it.fs.contains(path) }
            .sortedByDescending { it.basePath.length }
            .firstOrNull { it.readOnly == null }?.fs
}
