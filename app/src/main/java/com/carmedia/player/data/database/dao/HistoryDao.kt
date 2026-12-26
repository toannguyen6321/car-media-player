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

/** Stats screen: one playable media with its play count (0 = never played). */
data class PlayStatRow(
    @Embedded val media: LibraryRow,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    val plays: Int,
    /** Null = never played. */
    @ColumnInfo(name = "last_played") val lastPlayed: Long?,
)

/** Plays of one media (play_history rows = counted plays), for the song-list sort. */
data class MediaPlays(
    @ColumnInfo(name = "media_id") val mediaId: Long,
    val plays: Int,
    @ColumnInfo(name = "last_played") val lastPlayed: Long,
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

    /**
     * Stats screen (2026-12-18): every media present now, with its plays from play_history
     * (a play = ≥30s or completed). [type] null = all; [addedBefore] 0 = no limit (skip media
     * added to the library later, they had no time to be played); [neverOnly] = 0 plays only.
     * Least played first: fewest plays, then longest since last play, then oldest in the library.
     */
    @Query(
        "SELECT $ROW_COLUMNS, m.relative_path, COALESCE(h.plays, 0) AS plays, h.last_played FROM media_items m $STORAGE_JOIN " +
            "LEFT JOIN (SELECT media_id, COUNT(*) AS plays, MAX(played_at) AS last_played FROM play_history GROUP BY media_id) h " +
            "ON h.media_id = m.id " +
            "WHERE m.is_available = 1 AND s.available = 1 AND (:type IS NULL OR m.media_type = :type) " +
            "AND (:addedBefore = 0 OR m.created_at < :addedBefore) AND (NOT :neverOnly OR h.plays IS NULL) " +
            "ORDER BY CASE WHEN :mostPlayed THEN -COALESCE(h.plays, 0) ELSE COALESCE(h.plays, 0) END, " +
            "CASE WHEN :mostPlayed THEN -COALESCE(h.last_played, 0) ELSE COALESCE(h.last_played, 0) END, m.created_at, m.id",
    )
    fun observePlayStats(type: String?, addedBefore: Long, neverOnly: Boolean, mostPlayed: Boolean): Flow<List<PlayStatRow>>

    @Query("SELECT media_id, COUNT(*) AS plays, MAX(played_at) AS last_played FROM play_history GROUP BY media_id")
    suspend fun playsPerMedia(): List<MediaPlays>

    @Query("DELETE FROM play_history") suspend fun clear()
}
