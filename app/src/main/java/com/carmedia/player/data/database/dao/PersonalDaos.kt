package com.carmedia.player.data.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.PlaylistEntity
import com.carmedia.player.data.database.entity.PlaylistItemEntity
import com.carmedia.player.data.database.entity.VideoBookmarkEntity
import kotlinx.coroutines.flow.Flow

/*
 * Phase 04: favorites, playlists, bookmarks. Personal lists keep pointing at media while its USB
 * is out (FV-06, T15): rows are listed with `available = 0` instead of disappearing.
 */

/** Columns of [LibraryRow] for queries over `media_items m JOIN storage_devices s`. */
internal const val ROW_COLUMNS =
    "m.id, m.storage_id, m.content_uri, m.file_name, m.media_type, m.extension, m.title, m.artist, m.album, " +
        "m.duration_ms, m.file_size, m.folder_path, m.created_at, m.width, m.height, " +
        "(m.is_available AND s.available) AS available"
internal const val STORAGE_JOIN = "JOIN storage_devices s ON s.id = m.storage_id"

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(favorite: FavoriteEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addAll(favorites: List<FavoriteEntity>)
    @Query("DELETE FROM favorites WHERE media_id = :mediaId") suspend fun remove(mediaId: Long)
    @Query("DELETE FROM favorites WHERE media_id IN (:mediaIds)") suspend fun removeAll(mediaIds: List<Long>)
    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE media_id = :mediaId)") fun observeIsFavorite(mediaId: Long): Flow<Boolean>
    @Query("SELECT media_id FROM favorites") fun observeIds(): Flow<List<Long>>

    /** FV-03: newest first; missing media stay listed (greyed). */
    @Query("SELECT $ROW_COLUMNS FROM favorites f JOIN media_items m ON m.id = f.media_id $STORAGE_JOIN ORDER BY f.added_at DESC, m.id DESC")
    fun observeRows(): Flow<List<LibraryRow>>
}

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val count: Int,
    @ColumnInfo(name = "audio_count") val audioCount: Int,
    @ColumnInfo(name = "video_count") val videoCount: Int,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "cover_uri") val coverUri: String?,
    @ColumnInfo(name = "cover_type") val coverType: MediaType?,
    @ColumnInfo(name = "cover_size") val coverSize: Long?,
)

data class PlaylistEntryRow(
    @ColumnInfo(name = "item_id") val itemId: Long,
    val position: Int,
    @Embedded val media: LibraryRow,
)

@Dao
interface PlaylistDao {
    @Insert suspend fun insert(playlist: PlaylistEntity): Long
    @Query("UPDATE playlists SET name = :name, updated_at = :now WHERE id = :id") suspend fun rename(id: Long, name: String, now: Long)
    /** Entries go with it (CASCADE); media never (docs/04). */
    @Query("DELETE FROM playlists WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM playlists WHERE id = :id") suspend fun get(id: Long): PlaylistEntity?
    @Query("SELECT COUNT(*) FROM playlists WHERE name = :name COLLATE NOCASE") suspend fun countNamed(name: String): Int

    @Query(
        "SELECT p.id, p.name, COUNT(i.id) AS count, " +
            "COALESCE(SUM(CASE WHEN m.media_type = 'AUDIO' THEN 1 ELSE 0 END), 0) AS audio_count, " +
            "COALESCE(SUM(CASE WHEN m.media_type = 'VIDEO' THEN 1 ELSE 0 END), 0) AS video_count, " +
            "COALESCE(SUM(m.duration_ms), 0) AS duration_ms, " +
            "(SELECT cm.content_uri FROM playlist_items ci JOIN media_items cm ON cm.id = ci.media_id WHERE ci.playlist_id = p.id ORDER BY ci.position LIMIT 1) AS cover_uri, " +
            "(SELECT cm.media_type FROM playlist_items ci JOIN media_items cm ON cm.id = ci.media_id WHERE ci.playlist_id = p.id ORDER BY ci.position LIMIT 1) AS cover_type, " +
            "(SELECT cm.file_size FROM playlist_items ci JOIN media_items cm ON cm.id = ci.media_id WHERE ci.playlist_id = p.id ORDER BY ci.position LIMIT 1) AS cover_size " +
            "FROM playlists p LEFT JOIN playlist_items i ON i.playlist_id = p.id LEFT JOIN media_items m ON m.id = i.media_id " +
            "GROUP BY p.id ORDER BY p.name COLLATE NOCASE, p.id",
    )
    fun observeSummaries(): Flow<List<PlaylistSummary>>

    @Query(
        "SELECT i.id AS item_id, i.position, $ROW_COLUMNS FROM playlist_items i JOIN media_items m ON m.id = i.media_id $STORAGE_JOIN " +
            "WHERE i.playlist_id = :playlistId ORDER BY i.position, i.id",
    )
    fun observeEntries(playlistId: Long): Flow<List<PlaylistEntryRow>>

    @Query("SELECT * FROM playlist_items WHERE playlist_id = :playlistId ORDER BY position, id")
    suspend fun items(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_items WHERE playlist_id = :playlistId")
    suspend fun maxPosition(playlistId: Long): Int

    @Insert suspend fun insertItems(items: List<PlaylistItemEntity>)
    @Query("DELETE FROM playlist_items WHERE id IN (:itemIds)") suspend fun deleteItems(itemIds: List<Long>)
    @Query("UPDATE playlist_items SET position = :position WHERE id = :itemId") suspend fun setPosition(itemId: Long, position: Int)
    @Query("UPDATE playlists SET updated_at = :now WHERE id = :id") suspend fun touch(id: Long, now: Long)

    /** PL-02: duplicates are allowed (same as the queue). */
    @Transaction
    suspend fun append(playlistId: Long, mediaIds: List<Long>, now: Long) {
        var pos = maxPosition(playlistId)
        insertItems(mediaIds.map { PlaylistItemEntity(playlistId = playlistId, mediaId = it, position = ++pos) })
        touch(playlistId, now)
    }

    @Transaction
    suspend fun create(name: String, mediaIds: List<Long>, now: Long): Long {
        val id = insert(PlaylistEntity(name = name, createdAt = now, updatedAt = now))
        if (mediaIds.isNotEmpty()) append(id, mediaIds, now)
        return id
    }

    @Transaction
    suspend fun removeItems(playlistId: Long, itemIds: List<Long>, now: Long) {
        itemIds.chunked(900).forEach { deleteItems(it) }
        renumber(playlistId)
        touch(playlistId, now)
    }

    /** PL-05: move one entry to [toIndex] (0-based, in the current order). */
    @Transaction
    suspend fun move(playlistId: Long, itemId: Long, toIndex: Int, now: Long) {
        val ids = items(playlistId).map { it.id }.toMutableList()
        val from = ids.indexOf(itemId)
        if (from < 0) return
        ids.add(toIndex.coerceIn(0, ids.size - 1), ids.removeAt(from))
        ids.forEachIndexed { i, id -> setPosition(id, i) }
        touch(playlistId, now)
    }

    private suspend fun renumber(playlistId: Long) {
        items(playlistId).forEachIndexed { i, item -> if (item.position != i) setPosition(item.id, i) }
    }
}

@Dao
interface BookmarkDao {
    @Upsert suspend fun save(bookmark: VideoBookmarkEntity)
    @Query("DELETE FROM video_bookmarks WHERE media_id = :mediaId") suspend fun delete(mediaId: Long)
    @Query("SELECT * FROM video_bookmarks") fun observeAll(): Flow<List<VideoBookmarkEntity>>
}
