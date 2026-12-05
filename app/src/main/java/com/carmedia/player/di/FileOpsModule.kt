package com.carmedia.player.di

import com.carmedia.player.data.database.dao.FileOpsDao
import com.carmedia.player.data.fileops.FileOpsEngine
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.playback.session.MediaChanges
import com.carmedia.player.playback.session.PlaybackSessionState
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FileOpsModule {
    /** P04-06: one engine for the app; it outlives the File manager screen (ops keep running). */
    @Provides
    @Singleton
    fun fileOpsEngine(
        dao: FileOpsDao,
        session: PlaybackSessionState,
        changes: MediaChanges,
        scanner: MediaScanner,
        @ApplicationScope scope: CoroutineScope,
    ): FileOpsEngine = FileOpsEngine(dao, { session.currentMediaId.value }, changes::notify, scanner::requestScan, scope)
}
