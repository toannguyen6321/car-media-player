package com.carmedia.player.data.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.entity.ExcludedDirectoryEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.ScanDirectoryEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import kotlinx.coroutines.flow.Flow

/** What the scanner needs to decide insert / touch / update without loading whole rows. */
data class ScanIndexRow(
    val id: Long,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "modified_at") val modifiedAt: Long,
    @ColumnInfo(name = "content_uri") val contentUri: String,
    @ColumnInfo(name = "is_available") val isAvailable: Boolean,
)

/** Light projection for library lists (no search_text/fingerprint…). */
data class LibraryRow(
    val id: Long,
    @ColumnInfo(name = "storage_id") val storageId: Long,
    @ColumnInfo(name = "content_uri") val contentUri: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "media_type") val mediaType: MediaType,
    val extension: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    @ColumnInfo(name = "duration_ms") val durationMs: Long?,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "folder_path") val folderPath: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val width: Int?,
    val height: Int?,
    /** Media and its storage are present now; favorites/playlists/history also list missing media. */
    val available: Boolean,
)

data class GroupRow(
    /** Null = Unknown album / artist. */
    val name: String?,
    val count: Int,
    @ColumnInfo(name = "storage_id") val storageId: Long?,
    /** One member, used for the group's artwork. */
    @ColumnInfo(name = "sample_id") val sampleId: Long,
)

data class TypeCount(@ColumnInfo(name = "media_type") val mediaType: MediaType, val count: Int)

data class StorageMediaCount(@ColumnInfo(name = "storage_id") val storageId: Long, val count: Int)

/** Rows the metadata extractor still has to read (P02-04). */
data class PendingMetadataRow(
    val id: Long,
    @ColumnInfo(name = "content_uri") val contentUri: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "media_type") val mediaType: MediaType,
    val title: String?,
    val artist: String?,
    val album: String?,
    @ColumnInfo(name = "duration_ms") val durationMs: Long?,
    @ColumnInfo(name = "relative_path") val relativePath: String,
)

@Dao
interface ScanDao {
    @Query("SELECT id, relative_path, file_size, modified_at, content_uri, is_available FROM media_items WHERE storage_id = :storageId")
    suspend fun index(storageId: Long): List<ScanIndexRow>

    @Query("SELECT COALESCE(MAX(scan_generation), 0) FROM media_items")
    suspend fun maxGeneration(): Long

    @Insert suspend fun insertAll(items: List<MediaItemEntity>)

    @Update suspend fun updateAll(items: List<MediaItemEntity>)

    @Query("SELECT * FROM media_items WHERE id IN (:ids)")
    suspend fun getMany(ids: List<Long>): List<MediaItemEntity>

    /** Unchanged file seen again: bump generation, (re)mark available, refresh the URI. */
    @Query(
        "UPDATE media_items SET scan_generation = :generation, is_available = 1, missing_reason = NULL, " +
            "content_uri = :uri, updated_at = CASE WHEN is_available = 0 THEN :now ELSE updated_at END WHERE id = :id",
    )
    suspend fun touch(id: Long, uri: String, generation: Long, now: Long)

    @Transaction
    suspend fun applyBatch(
        inserts: List<MediaItemEntity>,
        updates: List<MediaItemEntity>,
        touches: List<Pair<Long, String>>,
        generation: Long,
        now: Long,
    ) {
        if (inserts.isNotEmpty()) insertAll(inserts)
        if (updates.isNotEmpty()) updateAll(updates)
        touches.forEach { (id, uri) -> touch(id, uri, generation, now) }
    }

    /**
     * After a COMPLETE, successful scan of [prefix] on a storage: everything there not seen in this
     * generation is missing (ST-07, T03). Rows are kept — favorites/history still point at them.
     */
    @Query(
        "UPDATE media_items SET is_available = 0, missing_reason = 'not_found', updated_at = :now " +
            "WHERE storage_id = :storageId AND scan_generation < :generation AND is_available = 1 " +
            "AND (:prefix = '' OR relative_path LIKE :prefixLike ESCAPE '\\')",
    )
    suspend fun markMissing(storageId: Long, generation: Long, prefix: String, prefixLike: String, now: Long): Int

    // ---- metadata (P02-04) ----

    @Query(
        "SELECT m.id, m.content_uri, m.file_name, m.media_type, m.title, m.artist, m.album, m.duration_ms, m.relative_path " +
            "FROM media_items m JOIN storage_devices s ON s.id = m.storage_id " +
            "WHERE m.metadata_state = 0 AND m.is_available = 1 AND s.available = 1 ORDER BY m.id LIMIT :limit",
    )
    suspend fun pendingMetadata(limit: Int): List<PendingMetadataRow>

    @Query(
        "UPDATE media_items SET title = :title, artist = :artist, album = :album, genre = :genre, " +
            "duration_ms = :durationMs, width = :width, height = :height, rotation_degrees = :rotation, " +
            "bitrate = :bitrate, sample_rate = :sampleRate, search_text = :searchText, metadata_state = :state, " +
            "updated_at = :now WHERE id = :id",
    )
    suspend fun updateMetadata(
        id: Long,
        title: String?,
        artist: String?,
        album: String?,
        genre: String?,
        durationMs: Long?,
        width: Int?,
        height: Int?,
        rotation: Int,
        bitrate: Int?,
        sampleRate: Int?,
        searchText: String,
        state: Int,
        now: Long,
    )

    @Query("UPDATE media_items SET metadata_state = :state WHERE id = :id")
    suspend fun setMetadataState(id: Long, state: Int)
}

@Dao
interface StorageDao {
    @Query("SELECT * FROM storage_devices ORDER BY id") fun observeAll(): Flow<List<StorageDeviceEntity>>
    @Query("SELECT * FROM storage_devices ORDER BY id") suspend fun all(): List<StorageDeviceEntity>
    @Query("SELECT * FROM storage_devices WHERE stable_key = :key") suspend fun byKey(key: String): StorageDeviceEntity?
    @Query("SELECT * FROM storage_devices WHERE id = :id") suspend fun byId(id: Long): StorageDeviceEntity?
    @Insert suspend fun insert(device: StorageDeviceEntity): Long
    @Update suspend fun update(device: StorageDeviceEntity)
    @Query("UPDATE storage_devices SET last_scan_at = :at WHERE id = :id") suspend fun setLastScan(id: Long, at: Long)

    @Query("SELECT * FROM scan_directories") fun observeScanDirectories(): Flow<List<ScanDirectoryEntity>>
    @Query("SELECT * FROM scan_directories WHERE enabled = 1") suspend fun scanDirectories(): List<ScanDirectoryEntity>
    @Insert suspend fun insertScanDirectory(dir: ScanDirectoryEntity): Long
    @Query("DELETE FROM scan_directories WHERE id = :id") suspend fun deleteScanDirectory(id: Long)

    @Query("SELECT * FROM excluded_directories") fun observeExcluded(): Flow<List<ExcludedDirectoryEntity>>
    @Query("SELECT * FROM excluded_directories") suspend fun excluded(): List<ExcludedDirectoryEntity>
    @Insert suspend fun insertExcluded(dir: ExcludedDirectoryEntity): Long
    @Query("DELETE FROM excluded_directories WHERE id = :id") suspend fun deleteExcluded(id: Long)

    /** Hide media inside a newly excluded folder at once (ST-10); rows are kept. */
    @Query(
        "UPDATE media_items SET is_available = 0, missing_reason = 'excluded' WHERE storage_id = :storageId " +
            "AND (relative_path LIKE :prefixLike ESCAPE '\\')",
    )
    suspend fun hideExcluded(storageId: Long, prefixLike: String)

    @Query("SELECT storage_id, COUNT(*) AS count FROM media_items WHERE is_available = 1 GROUP BY storage_id")
    fun observeMediaCounts(): Flow<List<StorageMediaCount>>
}

data class FolderCount(val storageId: Long, val path: String, val count: Int)

@Dao
interface LibraryDao {
    /** P04-05: media count per folder of the mounted storages (the Folders tree is built from it). */
    @Query("SELECT m.storage_id AS storageId, m.folder_path AS path, COUNT(*) AS count FROM media_items m $STORAGE_JOIN WHERE m.is_available = 1 AND s.available = 1 GROUP BY m.storage_id, m.folder_path")
    fun observeFolderCounts(): Flow<List<FolderCount>>

    /** P04-05: the media directly in one folder. */
    @Query("SELECT $ROW_COLUMNS FROM media_items m $STORAGE_JOIN WHERE m.storage_id = :storageId AND m.folder_path = :path AND m.is_available = 1 AND s.available = 1 ORDER BY m.file_name COLLATE NOCASE, m.id")
    fun observeFolder(storageId: Long, path: String): Flow<List<LibraryRow>>

    /** Picker for "Add songs" (P04-02): everything playable now, by title. */
    @Query("SELECT $ROW_COLUMNS FROM media_items m $STORAGE_JOIN WHERE m.is_available = 1 AND s.available = 1 ORDER BY COALESCE(m.title, m.file_name) COLLATE NOCASE, m.id")
    fun observeAvailableRows(): Flow<List<LibraryRow>>

    @RawQuery(observedEntities = [MediaItemEntity::class, StorageDeviceEntity::class])
    fun observeRows(query: SupportSQLiteQuery): Flow<List<LibraryRow>>

    @RawQuery(observedEntities = [MediaItemEntity::class, StorageDeviceEntity::class])
    fun observeGroups(query: SupportSQLiteQuery): Flow<List<GroupRow>>

    @RawQuery(observedEntities = [MediaItemEntity::class, StorageDeviceEntity::class])
    fun observeTypeCounts(query: SupportSQLiteQuery): Flow<List<TypeCount>>

    @RawQuery(observedEntities = [MediaItemEntity::class, StorageDeviceEntity::class])
    fun observeCount(query: SupportSQLiteQuery): Flow<Int>
}
