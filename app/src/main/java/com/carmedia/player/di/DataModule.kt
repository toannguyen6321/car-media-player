package com.carmedia.player.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import com.carmedia.player.core.util.AppLog
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.carmedia.player.data.database.AppDatabase
import com.carmedia.player.data.database.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addMigrations(*Migrations.ALL)
            .build()

    @Provides fun storageDeviceDao(db: AppDatabase) = db.storageDeviceDao()
    @Provides fun mediaItemDao(db: AppDatabase) = db.mediaItemDao()
    @Provides fun favoriteDao(db: AppDatabase) = db.favoriteDao()
    @Provides fun playbackDao(db: AppDatabase) = db.playbackDao()
    @Provides fun scanDao(db: AppDatabase) = db.scanDao()
    @Provides fun storageDao(db: AppDatabase) = db.storageDao()
    @Provides fun libraryDao(db: AppDatabase) = db.libraryDao()
    @Provides fun historyDao(db: AppDatabase) = db.historyDao()
    @Provides fun playlistDao(db: AppDatabase) = db.playlistDao()
    @Provides fun bookmarkDao(db: AppDatabase) = db.bookmarkDao()
    @Provides fun fileOpsDao(db: AppDatabase) = db.fileOpsDao()
    @Provides fun backupDao(db: AppDatabase) = db.backupDao()

    @Provides
    @Singleton
    fun settingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            // A power cut mid-write (car ACC off, 2026-12-13: seen on the emulator after a host
            // crash) can leave the file unreadable; without this every start crashed. Fall back to
            // default settings instead (the queue/library live in Room and are not affected).
            corruptionHandler = ReplaceFileCorruptionHandler { e ->
                AppLog.w("Settings", "settings DataStore corrupt, reset to defaults", e)
                emptyPreferences()
            },
        ) { context.preferencesDataStoreFile("settings") }
}
