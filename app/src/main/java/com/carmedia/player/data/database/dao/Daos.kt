package com.carmedia.player.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
}
