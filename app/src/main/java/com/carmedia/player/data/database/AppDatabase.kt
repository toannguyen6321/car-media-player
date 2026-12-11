package com.carmedia.player.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.carmedia.player.data.database.dao.BackupDao
import com.carmedia.player.data.database.dao.BookmarkDao
import com.carmedia.player.data.database.dao.FavoriteDao
import com.carmedia.player.data.database.dao.FileOpsDao
import com.carmedia.player.data.database.dao.PlaylistDao
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.dao.MediaItemDao
import com.carmedia.player.data.database.dao.LibraryDao
import com.carmedia.player.data.database.dao.PlaybackDao
import com.carmedia.player.data.database.dao.ScanDao
import com.carmedia.player.data.database.dao.StorageDao
import com.carmedia.player.data.database.dao.StorageDeviceDao
import com.carmedia.player.data.database.entity.ExcludedDirectoryEntity
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.FileOperationJournalEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlayHistoryEntity
import com.carmedia.player.data.database.entity.PlaybackQueueEntity
import com.carmedia.player.data.database.entity.PlaybackStateEntity
import com.carmedia.player.data.database.entity.PlaylistEntity
import com.carmedia.player.data.database.entity.PlaylistItemEntity
import com.carmedia.player.data.database.entity.ScanDirectoryEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import com.carmedia.player.data.database.entity.VideoBookmarkEntity

/**
 * Schema JSON is exported to app/schemas and committed. Never use destructive migration;
 * every version bump needs a Migration plus a MigrationTestHelper test (docs/04).
 */
@Database(
    version = 2,
    exportSchema = true,
    entities = [
        StorageDeviceEntity::class,
        ScanDirectoryEntity::class,
        ExcludedDirectoryEntity::class,
        MediaItemEntity::class,
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        PlaybackQueueEntity::class,
        PlaybackStateEntity::class,
        PlayHistoryEntity::class,
        VideoBookmarkEntity::class,
        FileOperationJournalEntity::class,
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storageDeviceDao(): StorageDeviceDao
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playbackDao(): PlaybackDao
    abstract fun scanDao(): ScanDao
    abstract fun storageDao(): StorageDao
    abstract fun libraryDao(): LibraryDao
    abstract fun historyDao(): HistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun fileOpsDao(): FileOpsDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "car_media.db"
    }
}
