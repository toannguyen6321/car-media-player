package com.carmedia.player.data.scanner

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.database.dao.PendingMetadataRow
import com.carmedia.player.data.database.dao.ScanDao
import com.carmedia.player.data.database.entity.MetadataState
import com.carmedia.player.data.storage.StorageKeys
import com.carmedia.player.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject
import javax.inject.Singleton

/** Tags/size/rotation read from one file. Display width/height are already rotated (PB-20). */
data class ExtractedMetadata(
    val title: String?,
    val artist: String?,
    val album: String?,
    val genre: String?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val rotation: Int,
    val bitrate: Int?,
    val sampleRate: Int?,
)

/**
 * P02-04: lazy metadata after the scan, with bounded parallelism so a 10k-file USB never
 * starves playback I/O. Missing tags fall back to the file name in the UI (ML).
 */
@Singleton
class MetadataExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanDao: ScanDao,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val trigger = Channel<Unit>(Channel.CONFLATED)
    private val parallel = Semaphore(PARALLELISM)

    fun start() {
        scope.launch(Dispatchers.IO) {
            for (t in trigger) drain()
        }
        kick()
    }

    fun kick() {
        trigger.trySend(Unit)
    }

    private suspend fun drain() {
        var total = 0
        while (true) {
            val rows = scanDao.pendingMetadata(BATCH)
            if (rows.isEmpty()) break
            coroutineScope {
                rows.map { row -> async { parallel.withPermit { process(row) } } }.awaitAll()
            }
            total += rows.size
        }
        if (total > 0) AppLog.i(TAG, "Metadata read for $total items")
    }

    private suspend fun process(row: PendingMetadataRow) {
        val now = System.currentTimeMillis()
        val m = runCatching { read(row) }.getOrElse {
            AppLog.w(TAG, "No metadata for ${row.fileName}: ${it.message}")
            scanDao.setMetadataState(row.id, MetadataState.FAILED)
            return
        }
        val title = m.title?.takeIf { it.isNotBlank() } ?: row.title
        val artist = m.artist?.takeIf { it.isNotBlank() } ?: row.artist
        val album = m.album?.takeIf { it.isNotBlank() } ?: row.album
        scanDao.updateMetadata(
            id = row.id,
            title = title,
            artist = artist,
            album = album,
            genre = m.genre,
            durationMs = m.durationMs ?: row.durationMs,
            width = m.width,
            height = m.height,
            rotation = m.rotation,
            bitrate = m.bitrate,
            sampleRate = m.sampleRate,
            searchText = MediaScanner.searchText(title, row.fileName, artist, album, StorageKeys.parent(row.relativePath)),
            state = MetadataState.DONE,
            now = now,
        )
    }

    private fun read(row: PendingMetadataRow): ExtractedMetadata {
        val r = MediaMetadataRetriever()
        try {
            val uri = Uri.parse(row.contentUri)
            if (uri.scheme == "file") r.setDataSource(uri.path) else r.setDataSource(context, uri)
            fun key(k: Int) = r.extractMetadata(k)?.trim()?.takeIf { it.isNotEmpty() }
            val rotation = if (row.mediaType == MediaType.VIDEO) key(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0 else 0
            val rawW = if (row.mediaType == MediaType.VIDEO) key(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() else null
            val rawH = if (row.mediaType == MediaType.VIDEO) key(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() else null
            val (w, h) = displaySize(rawW, rawH, rotation)
            return ExtractedMetadata(
                title = key(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = key(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: key(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = key(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                genre = key(MediaMetadataRetriever.METADATA_KEY_GENRE),
                durationMs = key(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                width = w,
                height = h,
                rotation = rotation,
                bitrate = key(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull(),
                sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) key(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() else null,
            )
        } finally {
            runCatching { r.release() }
        }
    }

    companion object {
        private const val TAG = "Metadata"
        private const val BATCH = 50
        private const val PARALLELISM = 2

        /** Display size after rotation metadata: phone videos stored landscape + rotation 90/270 (PB-20). */
        fun displaySize(width: Int?, height: Int?, rotation: Int): Pair<Int?, Int?> =
            if (rotation % 180 != 0) height to width else width to height
    }
}
