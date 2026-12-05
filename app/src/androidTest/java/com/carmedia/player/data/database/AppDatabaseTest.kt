package com.carmedia.player.data.database

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlaybackQueueEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Phase 00: proves FK enforcement and key constraints from docs/04. */
@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    }

    @After fun tearDown() = db.close()

    private suspend fun insertMedia(path: String = "Music/a.mp3"): Long {
        val storageId = db.storageDeviceDao().upsert(
            StorageDeviceEntity(stableKey = "uuid:ABCD", volumeUuid = "ABCD", label = "USB", mountPath = "/storage/ABCD", available = true, lastSeen = 0),
        )
        return db.mediaItemDao().insert(
            MediaItemEntity(
                storageId = storageId, relativePath = path, contentUri = "file:///storage/ABCD/$path", fileName = "a.mp3",
                mediaType = MediaType.AUDIO, extension = "mp3", mimeType = "audio/mpeg", title = null, artist = null,
                album = null, genre = null, durationMs = 1000, fileSize = 10, modifiedAt = 0, width = null, height = null,
                bitrate = null, sampleRate = null, thumbnailPath = null, fingerprint = null, searchText = "a",
                scanGeneration = 1, createdAt = 0, updatedAt = 0,
            ),
        )
    }

    @Test(expected = SQLiteConstraintException::class)
    fun favoritedMediaCannotBeHardDeleted() = runTest {
        val id = insertMedia()
        db.favoriteDao().add(FavoriteEntity(id, 0))
        db.mediaItemDao().delete(id)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun samePathOnSameStorageIsUnique() = runTest {
        insertMedia("Music/a.mp3")
        insertMedia("Music/a.mp3")
    }

    @Test fun queueAllowsDuplicateMediaAsSeparateEntries() = runTest {
        val id = insertMedia()
        val ids = db.playbackDao().insertEntries(
            listOf(PlaybackQueueEntity(mediaId = id, position = 0, shuffleOrder = null), PlaybackQueueEntity(mediaId = id, position = 1, shuffleOrder = null)),
        )
        assertEquals(2, ids.size)
        assertEquals(2, db.playbackDao().queue().size)
        assertNotNull(db.mediaItemDao().get(id))
    }

    @Test(expected = SQLiteConstraintException::class)
    fun queuePositionsAreUnique() = runTest {
        val id = insertMedia()
        db.playbackDao().insertEntries(
            listOf(PlaybackQueueEntity(mediaId = id, position = 0, shuffleOrder = null), PlaybackQueueEntity(mediaId = id, position = 0, shuffleOrder = null)),
        )
    }
}
