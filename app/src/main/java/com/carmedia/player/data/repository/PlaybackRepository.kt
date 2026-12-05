package com.carmedia.player.data.repository

import com.carmedia.player.core.model.MediaType
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.database.dao.BookmarkDao
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.entity.VideoBookmarkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.carmedia.player.data.database.dao.MediaItemDao
import com.carmedia.player.data.database.entity.PlayHistoryEntity
import com.carmedia.player.data.database.dao.PlaybackDao
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.database.entity.PlaybackQueueEntity
import com.carmedia.player.data.database.entity.PlaybackStateEntity
import com.carmedia.player.di.ApplicationScope
import com.carmedia.player.playback.queue.QueueEntry
import com.carmedia.player.playback.queue.RepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** What the player needs to know about a media row. */
data class QueueMedia(
    val mediaId: Long,
    val uri: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val type: MediaType,
    val durationMs: Long?,
    val storageId: Long,
)

fun MediaItemEntity.toQueueMedia() = QueueMedia(
    mediaId = id,
    uri = contentUri,
    title = title?.takeIf { it.isNotBlank() } ?: fileName,
    artist = artist,
    album = album,
    type = mediaType,
    durationMs = durationMs,
    storageId = storageId,
)

data class SavedState(
    val currentEntryId: Long?,
    val positionMs: Long,
    val playWhenReady: Boolean,
    val repeatMode: RepeatMode,
    val shuffleEnabled: Boolean,
)

data class SavedQueue(
    val entries: List<QueueEntry>,
    /** Entry IDs in shuffle play order; empty when shuffle was off. */
    val shuffleOrder: List<Long>,
    val state: SavedState,
)

/**
 * Queue + playback_state persistence (AR-01..05, P01-06). Writes are applied strictly in the order
 * they are submitted, on one IO consumer in the application scope, so they survive the service
 * being destroyed and a checkpoint can never land before the queue it refers to.
 */
@Singleton
class PlaybackRepository @Inject constructor(
    private val playbackDao: PlaybackDao,
    private val mediaDao: MediaItemDao,
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao,
    @ApplicationScope appScope: CoroutineScope,
) {
    private val writes = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        appScope.launch(Dispatchers.IO) {
            for (write in writes) {
                runCatching { write() }.onFailure { AppLog.e(TAG, "Persisting playback failed", it) }
            }
        }
    }

    /** Whole queue + state in one transaction (queue changed). */
    fun saveQueue(queue: SavedQueue, revision: Long) {
        val shufflePos = queue.shuffleOrder.withIndex().associate { (i, id) -> id to i }
        val rows = queue.entries.mapIndexed { i, e ->
            PlaybackQueueEntity(id = e.entryId, mediaId = e.mediaId, position = i, shuffleOrder = shufflePos[e.entryId])
        }
        val state = queue.state.toEntity(revision)
        writes.trySend { playbackDao.replaceQueueAndState(rows, state) }
    }

    /** State only (5s checkpoint, pause, track change). */
    fun saveState(state: SavedState) {
        val now = System.currentTimeMillis()
        writes.trySend {
            val updated = playbackDao.checkpoint(
                state.currentEntryId,
                state.positionMs,
                state.playWhenReady,
                state.repeatMode.media3,
                state.shuffleEnabled,
                now,
            )
            if (updated == 0) playbackDao.saveState(state.toEntity(0))
        }
    }

    /** PB-19: per-video resume positions (small table, kept in memory by the coordinator). */
    fun observeBookmarks(): Flow<Map<Long, Long>> =
        bookmarkDao.observeAll().map { rows -> rows.associate { it.mediaId to it.positionMs } }

    fun saveBookmark(mediaId: Long, positionMs: Long) {
        val now = System.currentTimeMillis()
        writes.trySend { bookmarkDao.save(VideoBookmarkEntity(mediaId, positionMs, now)) }
    }

    fun clearBookmark(mediaId: Long) {
        writes.trySend { bookmarkDao.delete(mediaId) }
    }

    /** P04-04: one play of a media (listened ≥30s or finished); Home › Recent, History. */
    fun recordPlay(mediaId: Long) {
        val now = System.currentTimeMillis()
        writes.trySend { historyDao.insert(PlayHistoryEntity(mediaId = mediaId, playedAt = now, listenedMs = 0)) }
    }

    fun recordListened(mediaId: Long, listenedMs: Long) {
        writes.trySend { historyDao.updateListened(mediaId, listenedMs) }
    }

    suspend fun load(): SavedQueue? = withContext(Dispatchers.IO) {
        val state = playbackDao.state() ?: return@withContext null
        val rows = playbackDao.queue()
        SavedQueue(
            entries = rows.map { QueueEntry(it.id, it.mediaId) },
            shuffleOrder = rows.filter { it.shuffleOrder != null }.sortedBy { it.shuffleOrder }.map { it.id },
            state = SavedState(
                currentEntryId = state.currentEntryId,
                positionMs = state.positionMs,
                playWhenReady = state.playWhenReady,
                repeatMode = RepeatMode.fromMedia3(state.repeatMode),
                shuffleEnabled = state.shuffleEnabled,
            ),
        )
    }

    suspend fun media(ids: Collection<Long>): Map<Long, QueueMedia> = withContext(Dispatchers.IO) {
        ids.distinct().chunked(900).flatMap { mediaDao.getMany(it) }.associate { it.id to it.toQueueMedia() }
    }

    private fun SavedState.toEntity(revision: Long) = PlaybackStateEntity(
        currentEntryId = currentEntryId,
        positionMs = positionMs,
        playWhenReady = playWhenReady,
        repeatMode = repeatMode.media3,
        shuffleEnabled = shuffleEnabled,
        queueRevision = revision,
        updatedAt = System.currentTimeMillis(),
    )

    private companion object {
        const val TAG = "PlaybackRepo"
    }
}
