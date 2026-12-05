package com.carmedia.player.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.AppDatabase
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import com.carmedia.player.playback.queue.QueueEntry
import com.carmedia.player.playback.queue.RepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** P01-06 (AR-01..05, T13): queue + state round trip, checkpoint only touches the state row. */
@RunWith(AndroidJUnit4::class)
class PlaybackRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var repo: PlaybackRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        scope = CoroutineScope(SupervisorJob())
        repo = PlaybackRepository(db.playbackDao(), db.mediaItemDao(), db.historyDao(), db.bookmarkDao(), scope)
    }

    @After fun tearDown() {
        scope.cancel()
        db.close()
    }

    private suspend fun media(vararg names: String): List<Long> {
        val storageId = db.storageDeviceDao().upsert(
            StorageDeviceEntity(stableKey = "k", volumeUuid = null, label = "L", mountPath = null, available = true, lastSeen = 0),
        )
        return names.map { n ->
            db.mediaItemDao().insert(
                MediaItemEntity(
                    storageId = storageId, relativePath = n, contentUri = "file:///x/$n", fileName = n,
                    mediaType = MediaType.AUDIO, extension = "mp3", mimeType = null, title = null, artist = null,
                    album = null, genre = null, durationMs = null, fileSize = 1, modifiedAt = 0, width = null, height = null,
                    bitrate = null, sampleRate = null, thumbnailPath = null, fingerprint = null, searchText = n,
                    scanGeneration = 0, createdAt = 0, updatedAt = 0,
                ),
            )
        }
    }

    private suspend fun awaitLoad(predicate: (SavedQueue) -> Boolean): SavedQueue = withTimeout(5_000) {
        while (true) {
            repo.load()?.takeIf(predicate)?.let { return@withTimeout it }
            delay(20)
        }
        @Suppress("UNREACHABLE_CODE") error("unreachable")
    }

    @Test fun queueStateAndShufflePermutationRoundTrip() = runBlocking {
        val (a, b) = media("a.mp3", "b.mp3")
        val entries = listOf(QueueEntry(10, a), QueueEntry(11, b), QueueEntry(12, a)) // duplicate media
        val state = SavedState(currentEntryId = 11, positionMs = 1234, playWhenReady = false, repeatMode = RepeatMode.ALL, shuffleEnabled = true)
        repo.saveQueue(SavedQueue(entries, shuffleOrder = listOf(11, 12, 10), state = state), revision = 3)

        val loaded = awaitLoad { it.entries.size == 3 }
        assertEquals(entries, loaded.entries)
        assertEquals(listOf(11L, 12L, 10L), loaded.shuffleOrder)
        assertEquals(state, loaded.state)
        assertEquals(setOf(a, b), repo.media(listOf(a, b, a)).keys)
    }

    @Test fun checkpointUpdatesStateWithoutTouchingQueue() = runBlocking {
        val (a) = media("a.mp3")
        val entries = listOf(QueueEntry(1, a), QueueEntry(2, a))
        val initial = SavedState(1, 0, true, RepeatMode.OFF, false)
        repo.saveQueue(SavedQueue(entries, emptyList(), initial), revision = 1)
        repo.saveState(initial.copy(currentEntryId = 2, positionMs = 5_000, playWhenReady = false))

        val loaded = awaitLoad { it.state.positionMs == 5_000L }
        assertEquals(entries, loaded.entries)
        assertEquals(2L, loaded.state.currentEntryId)
        assertEquals(false, loaded.state.playWhenReady)
        assertEquals(emptyList<Long>(), loaded.shuffleOrder)
    }

    @Test fun replacingQueueDropsOldEntries() = runBlocking {
        val (a, b) = media("a.mp3", "b.mp3")
        repo.saveQueue(SavedQueue(listOf(QueueEntry(1, a), QueueEntry(2, b)), emptyList(), SavedState(2, 0, false, RepeatMode.OFF, false)), 1)
        repo.saveQueue(SavedQueue(listOf(QueueEntry(3, b)), emptyList(), SavedState(3, 0, false, RepeatMode.ONE, false)), 2)

        val loaded = awaitLoad { it.state.repeatMode == RepeatMode.ONE }
        assertEquals(listOf(QueueEntry(3, b)), loaded.entries)
        assertEquals(3L, loaded.state.currentEntryId)
    }

    /** P03-01: one history row per play, recent list = latest play per media, newest first. */
    @Test fun historyRecordsPlaysAndListenedTime() = runBlocking {
        val (a, b) = media("a.mp3", "b.mp3")
        repo.recordPlay(a)
        delay(5)
        repo.recordPlay(b)
        delay(5)
        repo.recordPlay(a)
        repo.recordListened(a, 42_000)
        repo.recordListened(a, 1_000) // never lowers

        val recent = withTimeout(5_000) {
            while (true) {
                val rows = db.historyDao().observeRecent(10).first()
                if (rows.size == 2 && rows.first().id == a) return@withTimeout rows
                delay(20)
            }
            @Suppress("UNREACHABLE_CODE") error("unreachable")
        }
        assertEquals(listOf(a, b), recent.map { it.id })
        withTimeout(5_000) {
            while (db.query("SELECT listened_ms FROM play_history WHERE media_id = $a ORDER BY id DESC LIMIT 1", null)
                    .use { it.moveToFirst(); it.getLong(0) } != 42_000L
            ) delay(20)
        }
        assertEquals(3, db.query("SELECT COUNT(*) FROM play_history", null).use { it.moveToFirst(); it.getInt(0) })
    }
}
