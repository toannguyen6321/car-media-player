package com.carmedia.player.data.scanner

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.dao.MediaItemDao
import com.carmedia.player.data.database.dao.StorageDeviceDao
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TEMPORARY (P01-09): fills media_items from what MediaStore already indexed, so Phase 01 can
 * play real rows (queue entries reference media_items). It upserts by (storage, path) to keep
 * media IDs stable, but does no missing-detection, no SAF and no USB identity — the real
 * scanner + storage adapters replace it in Phase 02 (P02-01..04).
 */
@Singleton
class MediaStoreQuickImport @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageDao: StorageDeviceDao,
    private val mediaDao: MediaItemDao,
) {
    suspend fun import(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val storageId = storageId()
            var count = 0
            count += importCollection(storageId, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, MediaType.AUDIO)
            count += importCollection(storageId, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaType.VIDEO)
            AppLog.i(TAG, "Imported $count MediaStore items")
            count
        }.onFailure { AppLog.e(TAG, "MediaStore import failed", it) }
    }

    private suspend fun storageId(): Long {
        val now = System.currentTimeMillis()
        val existing = storageDao.findByKey(STABLE_KEY)
        if (existing != null) {
            storageDao.upsert(existing.copy(available = true, lastSeen = now))
            return existing.id
        }
        return storageDao.upsert(
            StorageDeviceEntity(
                stableKey = STABLE_KEY,
                volumeUuid = null,
                label = "MediaStore",
                mountPath = null,
                available = true,
                lastSeen = now,
            ),
        )
    }

    @Suppress("DEPRECATION") // DATA is still the only stable path column on API 28.
    private suspend fun importCollection(storageId: Long, collection: Uri, type: MediaType): Int {
        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.TITLE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.Audio.AudioColumns.DURATION,
        )
        if (type == MediaType.AUDIO) {
            projection += MediaStore.Audio.AudioColumns.ARTIST
            projection += MediaStore.Audio.AudioColumns.ALBUM
        } else {
            projection += MediaStore.Video.VideoColumns.WIDTH
            projection += MediaStore.Video.VideoColumns.HEIGHT
        }
        val now = System.currentTimeMillis()
        var count = 0
        context.contentResolver.query(collection, projection.toTypedArray(), null, null, null)?.use { c ->
            fun str(col: String) = c.getColumnIndex(col).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getString)
            fun long(col: String) = c.getColumnIndex(col).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getLong)
            while (c.moveToNext()) {
                val id = long(MediaStore.MediaColumns._ID) ?: continue
                val path = str(MediaStore.MediaColumns.DATA) ?: continue
                val name = str(MediaStore.MediaColumns.DISPLAY_NAME) ?: path.substringAfterLast('/')
                val title = str(MediaStore.MediaColumns.TITLE)
                val artist = if (type == MediaType.AUDIO) str(MediaStore.Audio.AudioColumns.ARTIST)?.takeUnless { it == "<unknown>" } else null
                val album = if (type == MediaType.AUDIO) str(MediaStore.Audio.AudioColumns.ALBUM) else null
                val row = MediaItemEntity(
                    storageId = storageId,
                    relativePath = path,
                    contentUri = ContentUris.withAppendedId(collection, id).toString(),
                    fileName = name,
                    mediaType = type,
                    extension = name.substringAfterLast('.', "").lowercase(),
                    mimeType = str(MediaStore.MediaColumns.MIME_TYPE),
                    title = title,
                    artist = artist,
                    album = album,
                    genre = null,
                    durationMs = long(MediaStore.Audio.AudioColumns.DURATION),
                    fileSize = long(MediaStore.MediaColumns.SIZE) ?: 0,
                    modifiedAt = (long(MediaStore.MediaColumns.DATE_MODIFIED) ?: 0) * 1000,
                    width = if (type == MediaType.VIDEO) long(MediaStore.Video.VideoColumns.WIDTH)?.toInt() else null,
                    height = if (type == MediaType.VIDEO) long(MediaStore.Video.VideoColumns.HEIGHT)?.toInt() else null,
                    bitrate = null,
                    sampleRate = null,
                    thumbnailPath = null,
                    fingerprint = null,
                    searchText = TextNormalizer.searchText(title, name, artist, album),
                    scanGeneration = 0,
                    createdAt = now,
                    updatedAt = now,
                )
                val existing = mediaDao.findByPath(storageId, path)
                if (existing == null) {
                    mediaDao.insert(row)
                } else {
                    // Keep the media ID (favorites/queue/history point at it).
                    mediaDao.update(row.copy(id = existing.id, createdAt = existing.createdAt, isAvailable = true))
                }
                count++
            }
        }
        return count
    }

    private companion object {
        const val TAG = "QuickImport"
        const val STABLE_KEY = "mediastore:external"
    }
}
