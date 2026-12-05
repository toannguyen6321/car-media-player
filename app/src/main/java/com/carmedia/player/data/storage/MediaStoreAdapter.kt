package com.carmedia.player.data.storage

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.carmedia.player.core.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Scoped-storage adapter (Android 11+): reads what MediaStore indexed on each external volume,
 * including tags it already parsed. Writes need per-item user consent, so it is read-only here.
 */
@Singleton
class MediaStoreAdapter @Inject constructor(
    @ApplicationContext private val context: Context,
) : StorageAdapter {
    override val kind = AdapterKind.MEDIA_STORE

    override fun capabilities(root: ScanRoot) = StorageCapabilities.READ_ONLY

    fun volumeNames(): Set<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.getExternalVolumeNames(context) else emptySet()

    override suspend fun enumerate(root: ScanRoot, excluded: List<String>, onBatch: suspend (List<FoundFile>) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw IOException("MediaStore volumes need API 29")
        query(root, excluded, MediaType.AUDIO, onBatch)
        query(root, excluded, MediaType.VIDEO, onBatch)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun query(root: ScanRoot, excluded: List<String>, type: MediaType, onBatch: suspend (List<FoundFile>) -> Unit) {
        val collection: Uri = if (type == MediaType.AUDIO) {
            MediaStore.Audio.Media.getContentUri(root.location)
        } else {
            MediaStore.Video.Media.getContentUri(root.location)
        }
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.RELATIVE_PATH)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.TITLE)
            add(MediaStore.MediaColumns.DURATION)
            if (type == MediaType.AUDIO) {
                add(MediaStore.Audio.AudioColumns.ARTIST)
                add(MediaStore.Audio.AudioColumns.ALBUM)
            }
        }.toTypedArray()
        val cursor = withContext(Dispatchers.IO) { context.contentResolver.query(collection, projection, null, null, null) }
            ?: throw IOException("MediaStore query returned null for ${root.location}")
        cursor.use { c ->
            fun str(col: String) = c.getColumnIndex(col).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getString)
            fun long(col: String) = c.getColumnIndex(col).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getLong)
            val batch = ArrayList<FoundFile>(StorageAdapter.BATCH)
            while (c.moveToNext()) {
                val id = long(MediaStore.MediaColumns._ID) ?: continue
                val name = str(MediaStore.MediaColumns.DISPLAY_NAME) ?: continue
                val rel = StorageKeys.join(StorageKeys.normalize(str(MediaStore.MediaColumns.RELATIVE_PATH) ?: ""), name)
                if (!StorageKeys.isUnder(rel, root.basePath)) continue
                val folder = StorageKeys.parent(rel)
                if (excluded.any { StorageKeys.isUnder(folder, it) }) continue
                if (folder.split('/').any { it.startsWith('.') }) continue
                batch += FoundFile(
                    relativePath = rel,
                    uri = ContentUris.withAppendedId(collection, id).toString(),
                    name = name,
                    type = type,
                    size = long(MediaStore.MediaColumns.SIZE) ?: 0,
                    modifiedAt = (long(MediaStore.MediaColumns.DATE_MODIFIED) ?: 0) * 1000,
                    mimeType = str(MediaStore.MediaColumns.MIME_TYPE),
                    title = str(MediaStore.MediaColumns.TITLE),
                    artist = str(MediaStore.Audio.AudioColumns.ARTIST)?.takeUnless { it == "<unknown>" },
                    album = str(MediaStore.Audio.AudioColumns.ALBUM),
                    durationMs = long(MediaStore.MediaColumns.DURATION),
                )
                if (batch.size >= StorageAdapter.BATCH) {
                    coroutineContext.ensureActive()
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
            if (batch.isNotEmpty()) onBatch(batch.toList())
        }
    }
}
