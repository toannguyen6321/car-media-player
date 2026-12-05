package com.carmedia.player.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.carmedia.player.core.model.FileOperationState
import com.carmedia.player.data.database.entity.FileOperationJournalEntity
import com.carmedia.player.data.database.entity.MediaItemEntity

/**
 * P04-06: journal + the library changes a file operation implies. A row is only changed after
 * the file system change succeeded (FM, T17–T19); rename/move keep the media ID, copy inserts a
 * new one (docs/04).
 */
/** New place of a media row after rename/move (ID kept, T16). */
data class Relocation(val id: Long, val storageId: Long, val path: String, val name: String, val uri: String, val search: String)

@Dao
interface FileOpsDao {
    @Query("SELECT * FROM media_items WHERE id = :id") suspend fun media(id: Long): MediaItemEntity?

    @Insert suspend fun insertJournal(row: FileOperationJournalEntity): Long

    @Query("UPDATE file_operation_journal SET state = :state, error = :error, destination_uri = COALESCE(:destination, destination_uri), updated_at = :now WHERE id = :id")
    suspend fun finishJournal(id: Long, state: FileOperationState, error: String?, destination: String?, now: Long)

    @Query("SELECT * FROM file_operation_journal WHERE state = 'PENDING' ORDER BY id")
    suspend fun pending(): List<FileOperationJournalEntity>

    /** Keep the journal bounded: finished rows older than [before]. */
    @Query("DELETE FROM file_operation_journal WHERE state != 'PENDING' AND updated_at < :before")
    suspend fun prune(before: Long)

    @Query("SELECT * FROM media_items WHERE storage_id = :storageId AND relative_path = :path")
    suspend fun mediaAt(storageId: Long, path: String): MediaItemEntity?

    /** The file itself or everything below a folder ([prefixLike] = escaped "dir/%"). */
    @Query(
        "SELECT * FROM media_items WHERE storage_id = :storageId AND " +
            "(relative_path = :path OR relative_path LIKE :prefixLike ESCAPE '\\')",
    )
    suspend fun mediaUnder(storageId: Long, path: String, prefixLike: String): List<MediaItemEntity>

    @Query(
        "UPDATE media_items SET storage_id = :storageId, relative_path = :path, folder_path = :folder, file_name = :name, " +
            "content_uri = :uri, search_text = :search, is_available = 1, missing_reason = NULL, updated_at = :now WHERE id = :id",
    )
    suspend fun relocate(id: Long, storageId: Long, path: String, folder: String, name: String, uri: String, search: String, now: Long)

    /** A stale (missing) row sitting on a path we now write to: park it so the unique index holds. */
    @Query("UPDATE media_items SET relative_path = relative_path || '#stale' || id, is_available = 0, updated_at = :now WHERE id = :id")
    suspend fun park(id: Long, now: Long)

    @Insert suspend fun insertMedia(item: MediaItemEntity): Long

    /** Rename/move: rows follow their files; a stale row on a target path is parked first. */
    @Transaction
    suspend fun applyRelocations(items: List<Relocation>, now: Long) {
        for (r in items) {
            mediaAt(r.storageId, r.path)?.takeIf { it.id != r.id }?.let { park(it.id, now) }
            relocate(r.id, r.storageId, r.path, r.path.substringBeforeLast('/', ""), r.name, r.uri, r.search, now)
        }
    }

    /** Copy: new rows (new IDs) for the copied media; a stale row on the path is parked first. */
    @Transaction
    suspend fun insertCopies(items: List<MediaItemEntity>, now: Long): List<Long> = items.map { m ->
        mediaAt(m.storageId, m.relativePath)?.let { park(it.id, now) }
        insertMedia(m)
    }

    @Query("UPDATE media_items SET is_available = 0, missing_reason = 'deleted', updated_at = :now WHERE id IN (:ids)")
    suspend fun markDeleted(ids: List<Long>, now: Long)

    @Query("DELETE FROM favorites WHERE media_id IN (:ids)") suspend fun dropFavorites(ids: List<Long>)
    @Query("DELETE FROM playlist_items WHERE media_id IN (:ids)") suspend fun dropPlaylistItems(ids: List<Long>)
    @Query("DELETE FROM video_bookmarks WHERE media_id IN (:ids)") suspend fun dropBookmarks(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM favorites WHERE media_id IN (:ids)") suspend fun favoriteCount(ids: List<Long>): Int
    @Query("SELECT COUNT(DISTINCT playlist_id) FROM playlist_items WHERE media_id IN (:ids)") suspend fun playlistCount(ids: List<Long>): Int

    /**
     * Physical delete (T17): the user confirmed losing the file, so personal lists drop it too.
     * The row stays (history/queue may reference it) and comes back if the file reappears.
     */
    @Transaction
    suspend fun applyDelete(ids: List<Long>, now: Long) {
        ids.chunked(900).forEach {
            dropFavorites(it)
            dropPlaylistItems(it)
            dropBookmarks(it)
            markDeleted(it, now)
        }
    }
}
