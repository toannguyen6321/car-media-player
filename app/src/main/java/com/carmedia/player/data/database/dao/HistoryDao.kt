package com.carmedia.player.data.database.dao

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlayHistoryEntity
import kotlinx.coroutines.flow.Flow

/** One recently played media (latest play), for Home › "Phát gần đây" (P03-01). */
data class RecentRow(
    val id: Long,
    @ColumnInfo(name = "content_uri") val contentUri: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "media_type") val mediaType: MediaType,
    val title: String?,
    val artist: String?,
    @ColumnInfo(name = "duration_ms") val durationMs: Long?,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "last_played") val lastPlayed: Long,
)

/** P04-04: one line per media in the History screen. */
data class HistoryRow(
    @Embedded val media: LibraryRow,
    @ColumnInfo(name = "last_played") val lastPlayed: Long,
    val plays: Int,
)

@Dao
interface HistoryDao {
    @Insert suspend fun insert(row: PlayHistoryEntity): Long

    /** Listened time of the latest history row of [mediaId] (updated on pause / track change). */
    @Query(
        "UPDATE play_history SET listened_ms = MAX(listened_ms, :listenedMs) " +
            "WHERE id = (SELECT MAX(id) FROM play_history WHERE media_id = :mediaId)",
    )
    suspend fun updateListened(mediaId: Long, listenedMs: Long)

    /** Latest play per media, newest first; only media that can be played now. */
    @Query(
        "SELECT m.id, m.content_uri, m.file_name, m.media_type, m.title, m.artist, m.duration_ms, m.file_size, " +
            "h.last_played FROM (SELECT media_id, MAX(played_at) AS last_played FROM play_history GROUP BY media_id) h " +
            "JOIN media_items m ON m.id = h.media_id JOIN storage_devices s ON s.id = m.storage_id " +
            "WHERE m.is_available = 1 AND s.available = 1 ORDER BY h.last_played DESC, m.id DESC LIMIT :limit",
    )
    fun observeRecent(limit: Int): Flow<List<RecentRow>>

    @Query("SELECT * FROM media_items WHERE id = :id")
    fun observeMedia(id: Long): Flow<MediaItemEntity?>

    /** Recent (by last play) or most played (by count); missing media stay listed, greyed. */
    @Query(
        "SELECT $ROW_COLUMNS, h.last_played, h.plays FROM " +
            "(SELECT media_id, MAX(played_at) AS last_played, COUNT(*) AS plays FROM play_history GROUP BY media_id) h " +
            "JOIN media_items m ON m.id = h.media_id $STORAGE_JOIN " +
            "ORDER BY CASE WHEN :byPlays THEN h.plays ELSE 0 END DESC, h.last_played DESC, m.id DESC LIMIT :limit",
    )
    fun observeHistory(byPlays: Boolean, limit: Int): Flow<List<HistoryRow>>

    @Query("DELETE FROM play_history") suspend fun clear()
}
