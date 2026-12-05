package com.carmedia.player.data.fileops

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carmedia.player.core.model.FileOperationState
import com.carmedia.player.core.model.FileOperationType
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.AppDatabase
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.FileOperationJournalEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * P04-06 file operation engine on two temp "volumes" through the File API (T16–T19):
 * IDs kept on rename/move, new ID on copy, never overwrite, playing file blocked, references
 * dropped on physical delete, cross-volume move verified, partial copies cleaned, journal
 * reconciled after a crash.
 */
@RunWith(AndroidJUnit4::class)
class FileOpsEngineTest {
    private lateinit var db: AppDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var engine: FileOpsEngine
    private lateinit var volA: File
    private lateinit var volB: File
    private lateinit var fsA: FsRoot
    private lateinit var fsB: FsRoot
    private var sA = 0L
    private var sB = 0L
    private var playing: Long? = null
    private val changed = mutableSetOf<Long>()
    private var scans = 0

    @Before fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        scope = CoroutineScope(SupervisorJob())
        volA = File(context.cacheDir, "volA").apply { deleteRecursively(); mkdirs() }
        volB = File(context.cacheDir, "volB").apply { deleteRecursively(); mkdirs() }
        sA = storage("A")
        sB = storage("B")
        fsA = FileApiFs(sA, volA.path)
        fsB = FileApiFs(sB, volB.path)
        engine = FileOpsEngine(db.fileOpsDao(), { playing }, { changed += it }, { scans++ }, scope)
    }

    @After fun tearDown() {
        scope.cancel()
        db.close()
        volA.deleteRecursively()
        volB.deleteRecursively()
    }

    private suspend fun storage(key: String) = db.storageDeviceDao().upsert(
        StorageDeviceEntity(stableKey = key, volumeUuid = null, label = key, mountPath = null, available = true, lastSeen = 0),
    )

    /** A file on disk plus its library row. */
    private suspend fun file(vol: File, storageId: Long, path: String, size: Int = 4096): Long {
        val f = File(vol, path).apply { parentFile!!.mkdirs(); writeBytes(ByteArray(size) { (it % 251).toByte() }) }
        val name = f.name
        return db.mediaItemDao().insert(
            MediaItemEntity(
                storageId = storageId, relativePath = path, contentUri = "file://${f.path}", fileName = name,
                mediaType = if (name.endsWith(".mp4")) MediaType.VIDEO else MediaType.AUDIO, extension = name.substringAfterLast('.'),
                mimeType = null, title = "T $name", artist = "Artist", album = null, genre = null, durationMs = 1000, fileSize = size.toLong(),
                modifiedAt = 0, width = null, height = null, bitrate = null, sampleRate = null, thumbnailPath = null, fingerprint = null,
                searchText = name, scanGeneration = 1, createdAt = 0, updatedAt = 0, folderPath = path.substringBeforeLast('/', ""),
            ),
        )
    }

    private suspend fun row(id: Long) = db.fileOpsDao().media(id)!!

    private suspend fun journal(): List<FileOperationJournalEntity> =
        db.query("SELECT * FROM file_operation_journal ORDER BY id", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        FileOperationJournalEntity(
                            id = c.getLong(c.getColumnIndexOrThrow("id")),
                            operation = FileOperationType.valueOf(c.getString(c.getColumnIndexOrThrow("operation"))),
                            sourceUri = c.getString(c.getColumnIndexOrThrow("source_uri")),
                            destinationUri = c.getString(c.getColumnIndexOrThrow("destination_uri")),
                            mediaId = null,
                            state = FileOperationState.valueOf(c.getString(c.getColumnIndexOrThrow("state"))),
                            error = c.getString(c.getColumnIndexOrThrow("error")),
                            updatedAt = 0,
                        ),
                    )
                }
            }
        }

    @Test fun renameKeepsIdAndFavorite_T16() = runBlocking {
        val id = file(volA, sA, "Music/a.mp3")
        db.favoriteDao().add(FavoriteEntity(id, 1))
        val r = engine.run(FileOp.Rename(fsA, "Music/a.mp3", "Đường xưa.mp3"))
        assertTrue(r.ok)
        assertFalse(File(volA, "Music/a.mp3").exists())
        assertTrue(File(volA, "Music/Đường xưa.mp3").exists())
        val m = row(id)
        assertEquals("Music/Đường xưa.mp3", m.relativePath)
        assertEquals("Đường xưa.mp3", m.fileName)
        assertTrue("search text refreshed", m.searchText.contains("duong xua"))
        assertTrue(db.favoriteDao().observeIds().first().contains(id))
        assertEquals(setOf(id), changed)
        assertEquals(FileOperationState.COMMITTED, journal().single().state)
    }

    @Test fun renameNeverOverwrites() = runBlocking {
        file(volA, sA, "a.mp3", 10)
        file(volA, sA, "b.mp3", 20)
        val r = engine.run(FileOp.Rename(fsA, "a.mp3", "b.mp3"))
        assertEquals(OpError.EXISTS, r.error)
        assertEquals(10, File(volA, "a.mp3").length())
        assertEquals(20, File(volA, "b.mp3").length())
        assertEquals(FileOperationState.FAILED, journal().single().state)
    }

    @Test fun moveFolderInsideVolumeKeepsIds_T16() = runBlocking {
        val c = file(volA, sA, "Music/Sub/c.mp4")
        File(volA, "Video").mkdirs()
        val r = engine.run(FileOp.Transfer(true, fsA, listOf("Music/Sub"), fsA, "Video", ConflictPolicy.SKIP))
        assertTrue(r.ok)
        assertEquals("Video/Sub/c.mp4", row(c).relativePath)
        assertEquals("Video/Sub", row(c).folderPath)
        assertTrue(File(volA, "Video/Sub/c.mp4").exists())
        assertEquals(0, scans) // nothing new to scan
    }

    @Test fun crossVolumeMoveVerifiesThenDeletesSource_T18() = runBlocking {
        val id = file(volA, sA, "Music/a.mp3", 300_000)
        val r = engine.run(FileOp.Transfer(true, fsA, listOf("Music/a.mp3"), fsB, "", ConflictPolicy.SKIP))
        assertTrue(r.ok)
        assertFalse(File(volA, "Music/a.mp3").exists())
        assertEquals(300_000, File(volB, "a.mp3").length())
        val m = row(id)
        assertEquals(sB, m.storageId)
        assertEquals("a.mp3", m.relativePath)
        assertTrue(m.contentUri.contains("volB"))
    }

    @Test fun copyMakesNewIdAndConflictPolicies_T18() = runBlocking {
        val id = file(volA, sA, "a.mp3", 100)
        File(volB, "a.mp3").writeBytes(ByteArray(7) { 1 })
        // SKIP: destination untouched.
        val skip = engine.run(FileOp.Transfer(false, fsA, listOf("a.mp3"), fsB, "", ConflictPolicy.SKIP))
        assertEquals(1, skip.skipped)
        assertArrayEquals(ByteArray(7) { 1 }, File(volB, "a.mp3").readBytes())
        // KEEP_BOTH: "a (1).mp3", a new media row; the source row is unchanged.
        val keep = engine.run(FileOp.Transfer(false, fsA, listOf("a.mp3"), fsB, "", ConflictPolicy.KEEP_BOTH))
        assertTrue(keep.ok)
        assertEquals("a (1).mp3", keep.resultPath)
        assertEquals(100, File(volB, "a (1).mp3").length())
        val copy = db.fileOpsDao().mediaAt(sB, "a (1).mp3")
        assertNotNull(copy)
        assertNotEquals(id, copy!!.id)
        assertEquals("T a.mp3", copy.title) // tags carried over
        assertEquals("a.mp3", row(id).relativePath)
        assertTrue(scans > 0)
    }

    @Test fun playingFileIsNeverTouched_T17() = runBlocking {
        val id = file(volA, sA, "Music/a.mp3")
        playing = id
        assertEquals(OpError.PLAYING, engine.run(FileOp.Delete(fsA, listOf("Music"))).error)
        assertEquals(OpError.PLAYING, engine.run(FileOp.Rename(fsA, "Music/a.mp3", "z.mp3")).error)
        assertEquals(OpError.PLAYING, engine.run(FileOp.Transfer(true, fsA, listOf("Music/a.mp3"), fsB, "", ConflictPolicy.SKIP)).error)
        assertTrue(File(volA, "Music/a.mp3").exists())
        // Copying it is fine.
        assertTrue(engine.run(FileOp.Transfer(false, fsA, listOf("Music/a.mp3"), fsB, "", ConflictPolicy.SKIP)).ok)
        assertTrue(journal().none { it.operation != FileOperationType.COPY })
    }

    @Test fun deleteDropsReferencesKeepsRow_T17() = runBlocking {
        val id = file(volA, sA, "Music/a.mp3")
        val other = file(volA, sA, "Music2/b.mp3")
        db.favoriteDao().add(FavoriteEntity(id, 1))
        db.favoriteDao().add(FavoriteEntity(other, 1))
        val pl = db.playlistDao().create("P", listOf(id, other, id), 1)
        val r = engine.run(FileOp.Delete(fsA, listOf("Music")))
        assertTrue(r.ok)
        assertFalse(File(volA, "Music").exists())
        val m = row(id)
        assertFalse(m.isAvailable)
        assertEquals("deleted", m.missingReason)
        assertEquals(listOf(other), db.favoriteDao().observeIds().first())
        assertEquals(listOf(other), db.playlistDao().observeEntries(pl).first().map { it.media.id })
        assertTrue(row(other).isAvailable) // "Music2" is not under "Music"
    }

    @Test fun folderIntoItselfRejected() = runBlocking {
        file(volA, sA, "Music/Sub/c.mp4")
        val r = engine.run(FileOp.Transfer(true, fsA, listOf("Music"), fsA, "Music/Sub", ConflictPolicy.SKIP))
        assertEquals(OpError.INTO_ITSELF, r.error)
        assertTrue(File(volA, "Music/Sub/c.mp4").exists())
    }

    @Test fun notEnoughSpaceStartsNothing_T18() = runBlocking {
        file(volA, sA, "a.mp3", 1000)
        val tiny = object : FsRoot by fsB {
            override fun freeBytes(): Long = 10
            override fun sameRootAs(other: FsRoot) = false
        }
        val r = engine.run(FileOp.Transfer(true, fsA, listOf("a.mp3"), tiny, "", ConflictPolicy.SKIP))
        assertEquals(OpError.NO_SPACE, r.error)
        assertTrue(File(volA, "a.mp3").exists())
        assertFalse(File(volB, "a.mp3").exists())
        assertTrue(journal().isEmpty())
    }

    @Test fun cancelRemovesPartialCopy_T18() = runBlocking {
        file(volA, sA, "big.mp4", 64 * 1024 * 1024)
        assertTrue(engine.submit(FileOp.Transfer(false, fsA, listOf("big.mp4"), fsB, "", ConflictPolicy.SKIP)))
        withTimeout(10_000) { engine.progress.first { (it?.doneBytes ?: 0) > 0 } }
        engine.cancel()
        val result = withTimeout(10_000) { engine.results.first() }
        assumeTrue("copy finished before cancel", result.error == OpError.CANCELLED)
        assertFalse(File(volB, "big.mp4").exists())
        assertTrue(File(volA, "big.mp4").exists())
        assertEquals(FileOperationState.FAILED, journal().single().state)
        assertNull(db.fileOpsDao().mediaAt(sB, "big.mp4"))
    }

    @Test fun reconcileAfterCrash_T19() = runBlocking {
        val id = file(volA, sA, "a.mp3", 500)
        file(volA, sA, "b.mp3", 500)
        // 1) Renamed on disk, process died before the library update.
        File(volA, "a.mp3").renameTo(File(volA, "z.mp3"))
        pending(FileOperationType.RENAME, sA, "a.mp3", sA, "z.mp3")
        // 2) Copy cut short: a truncated destination file.
        File(volB, "b.mp3").writeBytes(ByteArray(100))
        pending(FileOperationType.COPY, sA, "b.mp3", sB, "b.mp3")
        val n = engine.reconcile { sid, _ -> if (sid == sA) fsA else fsB }
        assertEquals(2, n)
        assertEquals("z.mp3", row(id).relativePath)
        assertFalse(File(volB, "b.mp3").exists())
        assertTrue(File(volA, "b.mp3").exists())
        val states = journal().map { it.state }
        assertEquals(listOf(FileOperationState.COMMITTED, FileOperationState.FAILED), states)
        assertTrue(db.fileOpsDao().pending().isEmpty())
        assertEquals(1, scans)
    }

    private suspend fun pending(type: FileOperationType, s: Long, src: String, d: Long, dst: String) {
        db.fileOpsDao().insertJournal(
            FileOperationJournalEntity(
                operation = type, sourceUri = FileNames.location(s, src), destinationUri = FileNames.location(d, dst),
                mediaId = null, state = FileOperationState.PENDING, error = null, updatedAt = 0,
            ),
        )
    }
}
