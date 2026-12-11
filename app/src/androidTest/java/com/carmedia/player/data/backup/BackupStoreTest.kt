package com.carmedia.player.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.AppDatabase
import com.carmedia.player.data.database.entity.ExcludedDirectoryEntity
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlayHistoryEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import com.carmedia.player.data.database.entity.VideoBookmarkEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** P06-02 / T21: export → fresh install → restore, ID remapping, placeholders, atomic failure. */
@RunWith(AndroidJUnit4::class)
class BackupStoreTest {
    private lateinit var context: Context
    private val dbs = mutableListOf<AppDatabase>()

    @Before fun setUp() { context = ApplicationProvider.getApplicationContext() }
    @After fun tearDown() = dbs.forEach { it.close() }

    private fun newDb() = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build().also { dbs += it }
    private fun store(db: AppDatabase) = BackupStore(db, db.backupDao())

    private suspend fun storage(db: AppDatabase, key: String) = db.storageDeviceDao().upsert(
        StorageDeviceEntity(stableKey = key, volumeUuid = null, label = key, mountPath = null, available = true, lastSeen = 0),
    )

    private suspend fun media(db: AppDatabase, storageId: Long, path: String): Long {
        val name = path.substringAfterLast('/')
        return db.mediaItemDao().insert(
            MediaItemEntity(
                storageId = storageId, relativePath = path, contentUri = "file:///$path", fileName = name,
                mediaType = if (name.endsWith(".mp4")) MediaType.VIDEO else MediaType.AUDIO, extension = name.substringAfterLast('.'),
                mimeType = null, title = "T $name", artist = null, album = null, genre = null, durationMs = 1000, fileSize = 10,
                modifiedAt = 1, width = null, height = null, bitrate = null, sampleRate = null, thumbnailPath = null, fingerprint = null,
                searchText = name, scanGeneration = 1, createdAt = 0, updatedAt = 0, folderPath = path.substringBeforeLast('/', ""),
            ),
        )
    }

    /** Source device: 2 storages, favorites, a playlist with a duplicate, history, a bookmark, an excluded folder. */
    private suspend fun populated(): AppDatabase {
        val db = newDb()
        val usb = storage(db, "uuid:AAAA-BBBB")
        val internal = storage(db, "primary")
        val a = media(db, usb, "Music/a.mp3")
        val b = media(db, usb, "Music/b.mp3")
        val v = media(db, internal, "Movies/v.mp4")
        media(db, internal, "Music/unreferenced.mp3")
        db.favoriteDao().addAll(listOf(FavoriteEntity(a, 100), FavoriteEntity(v, 200)))
        db.playlistDao().create("Trip", listOf(b, a, b), 50)
        db.playlistDao().create("Empty", emptyList(), 60)
        db.backupDao().insertHistory(listOf(PlayHistoryEntity(mediaId = v, playedAt = 300, listenedMs = 40_000)))
        db.backupDao().insertBookmarks(listOf(VideoBookmarkEntity(v, 12_000, 301)))
        db.backupDao().insertExcluded(ExcludedDirectoryEntity(storageId = internal, relativePath = "Ringtones"))
        return db
    }

    @Test fun exportOnlyReferencedMedia() = runBlocking {
        val b = store(populated()).create(emptyMap(), "vi")
        assertEquals(setOf("Music/a.mp3", "Music/b.mp3", "Movies/v.mp4"), b.media.map { it.path }.toSet())
        assertEquals(2, b.playlists.size)
        assertEquals(3, b.playlists.first { it.name == "Trip" }.items.size)
    }

    @Test fun restoreOnFreshInstallCreatesPlaceholdersThatTheScannerKeyMatches() = runBlocking {
        val backup = BackupCodec.decode(BackupCodec.encode(store(populated()).create(emptyMap(), "")))
        val target = newDb()
        // Fresh install: only internal storage scanned so far, with different row IDs.
        val internal = storage(target, "primary")
        media(target, internal, "Other/first.mp3")
        val v = media(target, internal, "Movies/v.mp4")

        val result = store(target).restore(backup)
        assertEquals(2, result.favorites)
        assertEquals(2, result.playlists)
        assertEquals(2, result.pendingMedia) // a.mp3, b.mp3 on the absent USB

        // Video maps onto the existing row; USB media are unavailable placeholders on a new storage row.
        val favIds = target.favoriteDao().observeIds().first().toSet()
        assertTrue(v in favIds)
        val usb = target.backupDao().storageByKey("uuid:AAAA-BBBB")!!
        assertFalse(usb.available)
        val a = target.backupDao().mediaId(usb.id, "Music/a.mp3")!!
        assertTrue(a in favIds)
        val rows = target.favoriteDao().observeRows().first()
        assertFalse(rows.first { it.id == a }.available)

        // Playlist order and duplicates survive.
        val trip = target.playlistDao().observeSummaries().first().first { it.name == "Trip" }
        val entries = target.playlistDao().items(trip.id).map { it.mediaId }
        val b = target.backupDao().mediaId(usb.id, "Music/b.mp3")!!
        assertEquals(listOf(b, a, b), entries)
        assertEquals(listOf(12_000L), target.bookmarkDao().observeAll().first().map { it.positionMs })
        assertEquals(listOf("Ringtones"), target.storageDao().excluded().map { it.relativePath })
    }

    @Test fun restoreReplacesPersonalDataButKeepsMediaRows() = runBlocking {
        val source = populated()
        val backup = store(source).create(emptyMap(), "")
        // Change things after the backup, then restore on the same device.
        val internal = source.backupDao().storageByKey("primary")!!.id
        val extra = media(source, internal, "Music/new.mp3")
        source.favoriteDao().add(FavoriteEntity(extra, 999))
        source.playlistDao().create("After", listOf(extra), 70)

        store(source).restore(backup)
        val favs = source.favoriteDao().observeIds().first().toSet()
        assertFalse(extra in favs)
        assertEquals(setOf("Trip", "Empty"), source.playlistDao().observeSummaries().first().map { it.name }.toSet())
        assertEquals(extra, source.backupDao().mediaId(internal, "Music/new.mp3")) // media row kept
    }

    @Test fun failedRestoreChangesNothing() = runBlocking {
        val db = populated()
        val before = db.favoriteDao().observeIds().first().toSet()
        val bad = store(db).create(emptyMap(), "").let { b ->
            // Bypasses the codec's validation on purpose: an index the transaction cannot resolve.
            b.copy(history = b.history + BackupHistory(media = 99, playedAt = 1, listenedMs = 1))
        }
        try {
            store(db).restore(bad)
            fail("Expected failure")
        } catch (_: IndexOutOfBoundsException) {
        }
        assertEquals(before, db.favoriteDao().observeIds().first().toSet())
        assertEquals(2, db.playlistDao().observeSummaries().first().size)
    }
}
