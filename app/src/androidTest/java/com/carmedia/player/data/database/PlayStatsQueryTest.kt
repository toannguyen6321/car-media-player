package com.carmedia.player.data.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlayHistoryEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Stats screen query (2026-12-18): 0-play media listed, order, filters, unavailable media hidden. */
@RunWith(AndroidJUnit4::class)
class PlayStatsQueryTest {
    private lateinit var db: AppDatabase
    private var storageId = 0L

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        storageId = db.storageDeviceDao().upsert(
            StorageDeviceEntity(stableKey = "k", volumeUuid = null, label = "L", mountPath = null, available = true, lastSeen = 0),
        )
    }

    @After fun tearDown() = db.close()

    private suspend fun media(name: String, type: MediaType = MediaType.AUDIO, createdAt: Long = 0, available: Boolean = true): Long =
        db.mediaItemDao().insert(
            MediaItemEntity(
                storageId = storageId, relativePath = "Music/$name", contentUri = "file:///x/$name", fileName = name,
                mediaType = type, extension = "mp3", mimeType = null, title = null, artist = null,
                album = null, genre = null, durationMs = null, fileSize = 1, modifiedAt = 0, width = null, height = null,
                bitrate = null, sampleRate = null, thumbnailPath = null, fingerprint = null, searchText = name,
                scanGeneration = 0, createdAt = createdAt, updatedAt = 0, isAvailable = available,
            ),
        )

    private suspend fun played(id: Long, vararg at: Long) = at.forEach { db.historyDao().insert(PlayHistoryEntity(mediaId = id, playedAt = it, listenedMs = 60_000)) }

    private suspend fun names(type: String? = null, addedBefore: Long = 0, neverOnly: Boolean = false, most: Boolean = false) =
        db.historyDao().observePlayStats(type, addedBefore, neverOnly, most).first().map { it.media.fileName to it.plays }

    @Test fun leastPlayedFirstIncludingNeverPlayed() = runTest {
        val a = media("a.mp3")
        val b = media("b.mp3")
        media("never.mp3")
        val c = media("c.mp3")
        played(a, 10, 20, 30)
        played(b, 100)
        played(c, 50)
        // 0 plays first; equal counts: longest since last play first.
        assertEquals(listOf("never.mp3" to 0, "c.mp3" to 1, "b.mp3" to 1, "a.mp3" to 3), names())
        assertEquals(listOf("a.mp3" to 3, "b.mp3" to 1, "c.mp3" to 1, "never.mp3" to 0), names(most = true))
        assertEquals(listOf("never.mp3" to 0), names(neverOnly = true))
    }

    @Test fun filtersTypeNewAndUnavailable() = runTest {
        media("old.mp3", createdAt = 1_000)
        media("new.mp3", createdAt = 9_000)
        media("clip.mp4", type = MediaType.VIDEO, createdAt = 1_000)
        played(media("gone.mp3", available = false), 5)
        assertEquals(listOf("clip.mp4"), names(type = "VIDEO").map { it.first })
        assertEquals(setOf("old.mp3", "clip.mp4"), names(addedBefore = 5_000).map { it.first }.toSet())
        assertEquals(setOf("old.mp3", "new.mp3", "clip.mp4"), names().map { it.first }.toSet())
    }
}
