package com.carmedia.player.data.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.entity.ExcludedDirectoryEntity
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlayHistoryEntity
import com.carmedia.player.data.database.entity.PlaylistEntity
import com.carmedia.player.data.database.entity.PlaylistItemEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import com.carmedia.player.data.database.entity.VideoBookmarkEntity

data class BackupMediaRow(
    val id: Long,
    @ColumnInfo(name = "stable_key") val storageKey: String,
    @ColumnInfo(name = "relative_path") val path: String,
    @ColumnInfo(name = "media_type") val type: MediaType,
    val title: String?,
)

data class BackupExcludedRow(
    @ColumnInfo(name = "stable_key") val storageKey: String,
    @ColumnInfo(name = "relative_path") val path: String,
)

/** P06-02: reads for export and the replace step of a restore (run inside one transaction). */
@Dao
interface BackupDao {
    /** Only media that personal data points at. */
    @Query(
        "SELECT m.id, s.stable_key, m.relative_path, m.media_type, m.title FROM media_items m $STORAGE_JOIN WHERE m.id IN (" +
            "SELECT media_id FROM favorites UNION SELECT media_id FROM playlist_items " +
            "UNION SELECT media_id FROM play_history UNION SELECT media_id FROM video_bookmarks) ORDER BY m.id",
    )
    suspend fun referencedMedia(): List<BackupMediaRow>

    @Query("SELECT * FROM favorites ORDER BY added_at, media_id") suspend fun favorites(): List<FavoriteEntity>
    @Query("SELECT * FROM playlists ORDER BY id") suspend fun playlists(): List<PlaylistEntity>
    @Query("SELECT * FROM playlist_items ORDER BY playlist_id, position, id") suspend fun playlistItems(): List<PlaylistItemEntity>
    @Query("SELECT * FROM play_history ORDER BY played_at, id") suspend fun history(): List<PlayHistoryEntity>
    @Query("SELECT * FROM video_bookmarks ORDER BY media_id") suspend fun bookmarks(): List<VideoBookmarkEntity>

    @Query("SELECT s.stable_key, e.relative_path FROM excluded_directories e JOIN storage_devices s ON s.id = e.storage_id ORDER BY e.id")
    suspend fun excluded(): List<BackupExcludedRow>

    // ---- restore ----
    @Query("SELECT * FROM storage_devices WHERE stable_key = :key") suspend fun storageByKey(key: String): StorageDeviceEntity?
    @Insert suspend fun insertStorage(device: StorageDeviceEntity): Long
    @Query("SELECT id FROM media_items WHERE storage_id = :storageId AND relative_path = :path") suspend fun mediaId(storageId: Long, path: String): Long?
    @Insert suspend fun insertMedia(item: MediaItemEntity): Long

    @Query("DELETE FROM favorites") suspend fun clearFavorites()
    @Query("DELETE FROM playlists") suspend fun clearPlaylists() // entries CASCADE
    @Query("DELETE FROM play_history") suspend fun clearHistory()
    @Query("DELETE FROM video_bookmarks") suspend fun clearBookmarks()
    @Query("DELETE FROM excluded_directories") suspend fun clearExcluded()

    @Insert suspend fun insertFavorites(rows: List<FavoriteEntity>)
    @Insert suspend fun insertPlaylist(row: PlaylistEntity): Long
    @Insert suspend fun insertPlaylistItems(rows: List<PlaylistItemEntity>)
    @Insert suspend fun insertHistory(rows: List<PlayHistoryEntity>)
    @Insert suspend fun insertBookmarks(rows: List<VideoBookmarkEntity>)
    @Insert suspend fun insertExcluded(row: ExcludedDirectoryEntity): Long

    @Query(
        "UPDATE media_items SET is_available = 0, missing_reason = 'excluded' WHERE storage_id = :storageId " +
            "AND (relative_path LIKE :prefixLike ESCAPE '\\')",
    )
    suspend fun hideExcluded(storageId: Long, prefixLike: String)
}
