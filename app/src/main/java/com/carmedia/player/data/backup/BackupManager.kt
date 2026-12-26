package com.carmedia.player.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.carmedia.player.BuildConfig
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.AppDatabase
import com.carmedia.player.data.database.dao.BackupDao
import com.carmedia.player.data.database.entity.ExcludedDirectoryEntity
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.MetadataState
import com.carmedia.player.data.database.entity.PlayHistoryEntity
import com.carmedia.player.data.database.entity.PlaylistEntity
import com.carmedia.player.data.database.entity.PlaylistItemEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import com.carmedia.player.data.database.entity.VideoBookmarkEntity
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.data.storage.MediaFormats
import com.carmedia.player.data.storage.StorageKeys
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class RestoreResult(
    val favorites: Int,
    val playlists: Int,
    val history: Int,
    /** References to files this device has not seen yet; they match up when the scanner finds them. */
    val pendingMedia: Int,
)

/**
 * P06-02 (T21), database half: builds a [Backup] from the personal tables and restores one. The
 * restore REPLACES favorites, playlists, history, bookmarks and excluded folders in one Room
 * transaction, so a failure leaves the database as it was. Media are matched by (storage key,
 * path); unknown ones become unavailable placeholder rows that the scanner later fills in by the
 * same (storage, path) key, keeping their ID. The queue, existing media rows and SAF grants
 * (scan_directories) are never touched.
 */
class BackupStore @Inject constructor(
    private val db: AppDatabase,
    private val dao: BackupDao,
) {
    suspend fun create(settings: Map<String, String>, language: String): Backup = db.withTransaction {
        val rows = dao.referencedMedia()
        val index = rows.withIndex().associate { (i, r) -> r.id to i }
        val playlistItems = dao.playlistItems().groupBy { it.playlistId }
        Backup(
            createdAt = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            media = rows.map { BackupMedia(it.storageKey, it.path, it.type, it.title) },
            favorites = dao.favorites().mapNotNull { f -> index[f.mediaId]?.let { BackupFavorite(it, f.addedAt) } },
            playlists = dao.playlists().map { p ->
                BackupPlaylist(p.name, p.createdAt, p.updatedAt, playlistItems[p.id].orEmpty().mapNotNull { index[it.mediaId] })
            },
            history = dao.history().mapNotNull { h -> index[h.mediaId]?.let { BackupHistory(it, h.playedAt, h.listenedMs) } },
            bookmarks = dao.bookmarks().mapNotNull { b -> index[b.mediaId]?.let { BackupBookmark(it, b.positionMs, b.updatedAt) } },
            excluded = dao.excluded().map { BackupExcluded(it.storageKey, it.path) },
            settings = settings,
            language = language,
        )
    }

    suspend fun restore(backup: Backup, now: Long = System.currentTimeMillis()): RestoreResult = db.withTransaction {
        val storages = HashMap<String, Long>()
        suspend fun storageId(key: String): Long = storages.getOrPut(key) {
            dao.storageByKey(key)?.id ?: dao.insertStorage(
                StorageDeviceEntity(
                    stableKey = key,
                    volumeUuid = key.removePrefix("uuid:").takeIf { key.startsWith("uuid:") },
                    label = key.substringAfterLast(':'),
                    mountPath = null,
                    available = false,
                    lastSeen = 0,
                ),
            )
        }
        var pending = 0
        val ids = backup.media.map { m ->
            val sid = storageId(m.storageKey)
            dao.mediaId(sid, m.path) ?: dao.insertMedia(placeholder(sid, m, now)).also { pending++ }
        }

        dao.clearFavorites()
        dao.clearPlaylists()
        dao.clearHistory()
        dao.clearBookmarks()
        dao.clearExcluded()

        if (backup.favorites.isNotEmpty()) dao.insertFavorites(backup.favorites.map { FavoriteEntity(ids[it.media], it.addedAt) })
        backup.playlists.forEach { p ->
            val pid = dao.insertPlaylist(PlaylistEntity(name = p.name, createdAt = p.createdAt, updatedAt = p.updatedAt))
            if (p.items.isNotEmpty()) {
                dao.insertPlaylistItems(p.items.mapIndexed { i, m -> PlaylistItemEntity(playlistId = pid, mediaId = ids[m], position = i) })
            }
        }
        backup.history.chunked(500).forEach { chunk ->
            dao.insertHistory(chunk.map { PlayHistoryEntity(mediaId = ids[it.media], playedAt = it.playedAt, listenedMs = it.listenedMs) })
        }
        if (backup.bookmarks.isNotEmpty()) {
            dao.insertBookmarks(backup.bookmarks.map { VideoBookmarkEntity(ids[it.media], it.positionMs, it.updatedAt) })
        }
        backup.excluded.forEach { e ->
            val sid = storageId(e.storageKey)
            dao.insertExcluded(ExcludedDirectoryEntity(storageId = sid, relativePath = e.path))
            dao.hideExcluded(sid, TextNormalizer.escapeLike(e.path) + "/%")
        }
        RestoreResult(backup.favorites.size, backup.playlists.size, backup.history.size, pending)
    }

    private fun placeholder(storageId: Long, m: BackupMedia, now: Long): MediaItemEntity {
        val name = m.path.substringAfterLast('/')
        val folder = StorageKeys.parent(m.path)
        return MediaItemEntity(
            storageId = storageId,
            relativePath = m.path,
            contentUri = "",
            fileName = name,
            mediaType = m.type,
            extension = MediaFormats.extension(name),
            mimeType = null,
            title = m.title,
            artist = null,
            album = null,
            genre = null,
            durationMs = null,
            // -1: never equal to a real file, so the scanner refreshes every field on first sight.
            fileSize = -1,
            modifiedAt = -1,
            width = null,
            height = null,
            bitrate = null,
            sampleRate = null,
            thumbnailPath = null,
            fingerprint = null,
            isAvailable = false,
            missingReason = "restored",
            searchText = MediaScanner.searchText(m.title, name, null, null, folder),
            scanGeneration = 0,
            createdAt = now,
            updatedAt = now,
            folderPath = folder,
            metadataState = MetadataState.PENDING,
        )
    }
}

/** P06-02: backup file I/O + settings + rescan around [BackupStore]. */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: BackupStore,
    private val settings: SettingsRepository,
    private val scanner: MediaScanner,
) {
    suspend fun export(uri: Uri, language: String): Backup = withContext(Dispatchers.IO) {
        val backup = store.create(SettingsBackup.toMap(settings.settings.first()), language)
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open $uri")
        out.bufferedWriter(Charsets.UTF_8).use { it.write(BackupCodec.encode(backup)) }
        AppLog.i(TAG, "Exported backup: ${backup.media.size} media, ${backup.playlists.size} playlists")
        backup
    }

    /** Reads and validates; throws [BackupFormatException] (or an IO error). Writes nothing. */
    suspend fun read(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open $uri")
        val text = input.use { stream ->
            val bytes = stream.readLimited(MAX_FILE_BYTES + 1)
            if (bytes.size > MAX_FILE_BYTES) {
                throw BackupFormatException(BackupFormatException.Reason.NOT_A_BACKUP, "File too large")
            }
            String(bytes, Charsets.UTF_8)
        }
        BackupCodec.decode(text)
    }

    suspend fun restore(backup: Backup): RestoreResult = withContext(Dispatchers.IO) {
        val result = store.restore(backup)
        // Settings after the DB commit: a DB failure must not leave half-restored preferences.
        settings.update { current -> SettingsBackup.fromMap(backup.settings).copy(
                lastRoute = current.lastRoute,
                lastMode = current.lastMode,
                lastNowPlayingOpen = current.lastNowPlayingOpen,
                playerListStyle = current.playerListStyle,
                playerListSort = current.playerListSort,
                lastPlayerScope = current.lastPlayerScope,
            ) }
        // Folders no longer excluded come back, placeholders get matched.
        scanner.requestScan()
        AppLog.i(TAG, "Restored backup v${backup.version}: $result")
        result
    }

    private fun java.io.InputStream.readLimited(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (out.size() < limit) {
            val n = read(buf, 0, minOf(buf.size, limit - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    companion object {
        private const val TAG = "Backup"
        private const val MAX_FILE_BYTES = 64 * 1024 * 1024
    }
}
