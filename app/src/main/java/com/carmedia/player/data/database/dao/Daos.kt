package com.carmedia.player.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlaybackQueueEntity
import com.carmedia.player.data.database.entity.PlaybackStateEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import kotlinx.coroutines.flow.Flow

/*
 * Phase 00 skeleton DAOs: just enough to prove the schema and constraints.
 * Real queries arrive with their phases (queue/state P01, library P02, playlists P04).
 */

@Dao
interface StorageDeviceDao {
    @Upsert suspend fun upsert(device: StorageDeviceEntity): Long
    @Query("SELECT * FROM storage_devices ORDER BY id") fun observeAll(): Flow<List<StorageDeviceEntity>>
    @Query("SELECT * FROM storage_devices WHERE stable_key = :key") suspend fun findByKey(key: String): StorageDeviceEntity?
}

@Dao
interface MediaItemDao {
    @Insert suspend fun insert(item: MediaItemEntity): Long
    @Update suspend fun update(item: MediaItemEntity)
    @Query("SELECT * FROM media_items WHERE storage_id = :storageId AND relative_path = :relativePath")
    suspend fun findByPath(storageId: Long, relativePath: String): MediaItemEntity?
    /** Callers chunk [ids] below SQLite's 999 bound-variable limit. */
    @Query("SELECT * FROM media_items WHERE id IN (:ids)") suspend fun getMany(ids: List<Long>): List<MediaItemEntity>
    @Query("SELECT * FROM media_items WHERE is_available = 1 ORDER BY title COLLATE NOCASE, file_name, id")
    suspend fun availableByTitle(): List<MediaItemEntity>
    @Query("SELECT * FROM media_items WHERE id = :id") suspend fun get(id: Long): MediaItemEntity?
    @Query("SELECT COUNT(*) FROM media_items WHERE is_available = 1") fun observeAvailableCount(): Flow<Int>
    @Query("DELETE FROM media_items WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(favorite: FavoriteEntity)
    @Query("DELETE FROM favorites WHERE media_id = :mediaId") suspend fun remove(mediaId: Long)
    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE media_id = :mediaId)") fun observeIsFavorite(mediaId: Long): Flow<Boolean>
}

@Dao
interface PlaybackDao {
    @Insert suspend fun insertEntries(entries: List<PlaybackQueueEntity>): List<Long>
    @Query("SELECT * FROM playback_queue ORDER BY position") suspend fun queue(): List<PlaybackQueueEntity>
    @Query("DELETE FROM playback_queue") suspend fun clearQueue()
    @Upsert suspend fun saveState(state: PlaybackStateEntity)
    @Query("SELECT * FROM playback_state WHERE id = 1") suspend fun state(): PlaybackStateEntity?

    /**
     * AR: queue + state are committed together, so a crash never leaves a state pointing at a
     * queue it does not belong to. Rows are rewritten with their in-memory entry IDs.
     */
    @Transaction
    suspend fun replaceQueueAndState(entries: List<PlaybackQueueEntity>, state: PlaybackStateEntity) {
        clearQueue()
        entries.chunked(500).forEach { insertEntries(it) }
        saveState(state)
    }

    /** 5s checkpoint: state row only, never the whole queue (docs/04). */
    @Query(
        "UPDATE playback_state SET current_entry_id = :currentEntryId, position_ms = :positionMs, " +
            "play_when_ready = :playWhenReady, repeat_mode = :repeatMode, shuffle_enabled = :shuffle, " +
            "updated_at = :updatedAt WHERE id = 1",
    )
    suspend fun checkpoint(
        currentEntryId: Long?,
        positionMs: Long,
        playWhenReady: Boolean,
        repeatMode: Int,
        shuffle: Boolean,
        updatedAt: Long,
    ): Int
}
