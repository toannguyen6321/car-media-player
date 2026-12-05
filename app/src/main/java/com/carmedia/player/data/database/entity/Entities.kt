package com.carmedia.player.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.carmedia.player.core.model.FileOperationState
import com.carmedia.player.core.model.FileOperationType
import com.carmedia.player.core.model.MediaType

/*
 * Logical schema V1.0 (docs/04-DATABASE-DESIGN.md). Timestamps are epoch ms.
 * Media rows are never hard-deleted while referenced: references use RESTRICT, so cleanup of
 * missing media has to remove favorites/playlist entries/history explicitly first.
 */

@Entity(
    tableName = "storage_devices",
    indices = [Index(value = ["stable_key"], unique = true)],
)
data class StorageDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "stable_key") val stableKey: String,
    @ColumnInfo(name = "volume_uuid") val volumeUuid: String?,
    val label: String,
    @ColumnInfo(name = "mount_path") val mountPath: String?,
    val available: Boolean,
    @ColumnInfo(name = "last_seen") val lastSeen: Long,
    /** End of the last complete, successful scan of this storage (v2). */
    @ColumnInfo(name = "last_scan_at") val lastScanAt: Long? = null,
)

@Entity(
    tableName = "scan_directories",
    foreignKeys = [
        ForeignKey(StorageDeviceEntity::class, ["id"], ["storage_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("storage_id")],
)
data class ScanDirectoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "storage_id") val storageId: Long,
    @ColumnInfo(name = "tree_uri") val treeUri: String?,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    val enabled: Boolean = true,
)

@Entity(
    tableName = "excluded_directories",
    foreignKeys = [
        ForeignKey(StorageDeviceEntity::class, ["id"], ["storage_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("storage_id")],
)
data class ExcludedDirectoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "storage_id") val storageId: Long,
    @ColumnInfo(name = "relative_path") val relativePath: String,
)

@Entity(
    tableName = "media_items",
    foreignKeys = [
        ForeignKey(StorageDeviceEntity::class, ["id"], ["storage_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(value = ["storage_id", "relative_path"], unique = true),
        Index(value = ["media_type", "is_available"]),
        Index(value = ["storage_id", "is_available"]),
        Index("artist"),
        Index("album"),
        Index("title"),
        Index("created_at"),
        Index(value = ["storage_id", "folder_path"]),
    ],
)
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "storage_id") val storageId: Long,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    @ColumnInfo(name = "content_uri") val contentUri: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "media_type") val mediaType: MediaType,
    val extension: String,
    @ColumnInfo(name = "mime_type") val mimeType: String?,
    val title: String?,
    val artist: String?,
    val album: String?,
    val genre: String?,
    @ColumnInfo(name = "duration_ms") val durationMs: Long?,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "modified_at") val modifiedAt: Long,
    /** Display size after applying [rotationDegrees] (PB-20). */
    val width: Int?,
    val height: Int?,
    @ColumnInfo(name = "rotation_degrees") val rotationDegrees: Int = 0,
    val bitrate: Int?,
    @ColumnInfo(name = "sample_rate") val sampleRate: Int?,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String?,
    val fingerprint: String?,
    @ColumnInfo(name = "is_available") val isAvailable: Boolean = true,
    @ColumnInfo(name = "missing_reason") val missingReason: String? = null,
    /** Lower-case, diacritics and đ folded; matched with escaped LIKE (docs/04). */
    @ColumnInfo(name = "search_text") val searchText: String,
    @ColumnInfo(name = "scan_generation") val scanGeneration: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** Parent directory of [relativePath] ("" at the volume root), for folder grouping (v2). */
    @ColumnInfo(name = "folder_path", defaultValue = "''") val folderPath: String = "",
    /** [MetadataState] value: tags/size/rotation are read lazily after the scan (P02-04, v2). */
    @ColumnInfo(name = "metadata_state", defaultValue = "0") val metadataState: Int = MetadataState.PENDING,
)

object MetadataState {
    const val PENDING = 0
    const val DONE = 1
    const val FAILED = 2
}

@Entity(
    tableName = "favorites",
    foreignKeys = [
        ForeignKey(MediaItemEntity::class, ["id"], ["media_id"], onDelete = ForeignKey.RESTRICT),
    ],
)
data class FavoriteEntity(
    @PrimaryKey @ColumnInfo(name = "media_id") val mediaId: Long,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        // Deleting a playlist removes its entries, never the media (docs/04).
        ForeignKey(PlaylistEntity::class, ["id"], ["playlist_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(MediaItemEntity::class, ["id"], ["media_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["playlist_id", "position"]), Index("media_id")],
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "playlist_id") val playlistId: Long,
    @ColumnInfo(name = "media_id") val mediaId: Long,
    val position: Int,
)

@Entity(
    tableName = "playback_queue",
    foreignKeys = [
        ForeignKey(MediaItemEntity::class, ["id"], ["media_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(value = ["position"], unique = true),
        Index(value = ["shuffle_order"], unique = true),
        Index("media_id"),
    ],
)
data class PlaybackQueueEntity(
    /** Entry id: the same media may appear several times (PQ). */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "media_id") val mediaId: Long,
    val position: Int,
    /** Position in the shuffle permutation; null while shuffle is off. */
    @ColumnInfo(name = "shuffle_order") val shuffleOrder: Int?,
)

@Entity(
    tableName = "playback_state",
    foreignKeys = [
        ForeignKey(PlaybackQueueEntity::class, ["id"], ["current_entry_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("current_entry_id")],
)
data class PlaybackStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "current_entry_id") val currentEntryId: Long?,
    @ColumnInfo(name = "position_ms") val positionMs: Long,
    @ColumnInfo(name = "play_when_ready") val playWhenReady: Boolean,
    /** Media3 Player.REPEAT_MODE_* value. */
    @ColumnInfo(name = "repeat_mode") val repeatMode: Int,
    @ColumnInfo(name = "shuffle_enabled") val shuffleEnabled: Boolean,
    @ColumnInfo(name = "queue_revision") val queueRevision: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(
    tableName = "play_history",
    foreignKeys = [
        ForeignKey(MediaItemEntity::class, ["id"], ["media_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["media_id", "played_at"])],
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "media_id") val mediaId: Long,
    @ColumnInfo(name = "played_at") val playedAt: Long,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long,
)

@Entity(
    tableName = "video_bookmarks",
    foreignKeys = [
        ForeignKey(MediaItemEntity::class, ["id"], ["media_id"], onDelete = ForeignKey.RESTRICT),
    ],
)
data class VideoBookmarkEntity(
    @PrimaryKey @ColumnInfo(name = "media_id") val mediaId: Long,
    @ColumnInfo(name = "position_ms") val positionMs: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "file_operation_journal",
    foreignKeys = [
        ForeignKey(MediaItemEntity::class, ["id"], ["media_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("media_id"), Index("state")],
)
data class FileOperationJournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operation: FileOperationType,
    @ColumnInfo(name = "source_uri") val sourceUri: String,
    @ColumnInfo(name = "destination_uri") val destinationUri: String?,
    @ColumnInfo(name = "media_id") val mediaId: Long?,
    val state: FileOperationState,
    val error: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
