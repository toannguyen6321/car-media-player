package com.carmedia.player.data.repository

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.AppDatabase
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.StorageDeviceEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.system.measureTimeMillis

/**
 * P06-04 / T24 (partial): library queries over 10,000 rows on a file-backed DB. Budget from
 * docs/06: search < 300 ms. Timings are logged (tag PerfTest) for the device report.
 */
@RunWith(AndroidJUnit4::class)
class LibrarySearchPerfTest {
    private lateinit var db: AppDatabase
    private val name = "perf-test.db"

    @Before fun setUp(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(name)
        db = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val sid = db.storageDeviceDao().upsert(
            StorageDeviceEntity(stableKey = "perf", volumeUuid = null, label = "perf", mountPath = null, available = true, lastSeen = 0),
        )
        val artists = listOf("Sơn Tùng", "Mỹ Tâm", "Đen Vâu", "Hà Anh Tuấn", "Various")
        val rows = (0 until COUNT).map { i ->
            val video = i % 5 == 0
            val folder = "Folder ${i / 200}"
            val file = "Bài hát số $i đường xa.${if (video) "mp4" else "mp3"}"
            val artist = artists[i % artists.size]
            MediaItemEntity(
                storageId = sid, relativePath = "$folder/$file", contentUri = "file:///x/$i", fileName = file,
                mediaType = if (video) MediaType.VIDEO else MediaType.AUDIO, extension = if (video) "mp4" else "mp3",
                mimeType = null, title = "Bài $i", artist = artist, album = "Album ${i % 300}", genre = null,
                durationMs = 180_000L + i, fileSize = 4_000_000L + i, modifiedAt = i.toLong(), width = null, height = null,
                bitrate = null, sampleRate = null, thumbnailPath = null, fingerprint = null,
                searchText = TextNormalizer.searchText("Bài $i", file, artist, "Album ${i % 300}", folder),
                scanGeneration = 1, createdAt = i.toLong(), updatedAt = 0, folderPath = folder,
            )
        }
        val t = measureTimeMillis { rows.chunked(200).forEach { db.scanDao().insertAll(it) } }
        Log.i(TAG, "Inserted $COUNT rows in ${t}ms")
    }

    @After fun tearDown() {
        db.close()
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(name)
    }

    private fun timed(label: String, filter: LibraryFilter, sort: LibrarySort = LibrarySort()): Long = runBlocking {
        val q = LibraryQueries.rows(filter, sort, System.currentTimeMillis())
        db.libraryDao().observeRows(SimpleSQLiteQuery(q.sql, q.args.toTypedArray())).first() // warm-up
        var size = 0
        val ms = measureTimeMillis {
            size = db.libraryDao().observeRows(SimpleSQLiteQuery(q.sql, q.args.toTypedArray())).first().size
        }
        Log.i(TAG, "$label: $size rows in ${ms}ms")
        ms
    }

    @Test fun searchUnder300ms() {
        val budget = 300L
        assertTrue(timed("search 'duong xa 99'", LibraryFilter(search = "duong xa 99")) < budget)
        assertTrue(timed("search 'den vau'", LibraryFilter(search = "den vau")) < budget)
        assertTrue(timed("search no hit", LibraryFilter(search = "zzzz")) < budget)
        assertTrue(timed("tab video sorted by size", LibraryFilter(tab = LibraryTab.VIDEO), LibrarySort(SortField.SIZE, false)) < budget)
    }

    @Test fun fullListLoadIsLogged() {
        // Whole list into memory (no paging yet): logged, loose budget so regressions show up.
        assertTrue(timed("all rows", LibraryFilter()) < 2_000)
    }

    private companion object {
        const val COUNT = 10_000
        const val TAG = "PerfTest"
    }
}
