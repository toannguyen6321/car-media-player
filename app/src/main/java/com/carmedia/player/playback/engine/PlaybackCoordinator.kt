@file:OptIn(UnstableApi::class)

package com.carmedia.player.playback.engine

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.repository.PlaybackRepository
import com.carmedia.player.data.repository.QueueMedia
import com.carmedia.player.data.repository.SavedQueue
import com.carmedia.player.data.repository.SavedState
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.playback.queue.ErrorSkipPolicy
import com.carmedia.player.playback.queue.PlaybackQueue
import com.carmedia.player.playback.queue.QueueEntry
import com.carmedia.player.playback.queue.RepeatMode
import com.carmedia.player.playback.session.PlaybackSessionState
import com.carmedia.player.playback.session.PlaybackStatus
import com.carmedia.player.playback.session.QueueItemUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the queue and drives the single ExoPlayer (P01-01..08). Main thread only.
 *
 * - Exactly one current item is loaded into ExoPlayer; transitions are decided by [PlaybackQueue].
 * - Failed items are skipped with a bounded [ErrorSkipPolicy] (PB-12, T09).
 * - Queue changes persist queue + state in one transaction; position is checkpointed every 5s
 *   and on pause / track change (AR-01..05).
 * - Restore waits up to 30s for the source to become readable and auto-plays (setting on) when
 *   the user had left it playing (AR-06..09). What is saved is the user's intent ([resumeIntent]),
 *   not ExoPlayer's playWhenReady: the pause the system does when the car / app shuts down
 *   (focus loss, audio becoming noisy) must not count as "the user paused" (car test 2026-12-15).
 *
 * Audio focus is handled only by ExoPlayer (handleAudioFocus = true), never here.
 */
class PlaybackCoordinator(
    private val exo: ExoPlayer,
    private val repository: PlaybackRepository,
    private val sessionState: PlaybackSessionState,
    private val settings: StateFlow<AppSettings>,
    private val availability: SourceAvailability,
    private val scope: CoroutineScope,
    /** IDs of mounted/readable storages (P02-02). */
    private val availableStorages: StateFlow<Set<Long>>,
    /** Media rows changed by file operations (P04-06). */
    private val mediaChanged: Flow<Set<Long>>,
) {
    private val queue = PlaybackQueue()
    private val media = HashMap<Long, QueueMedia>()
    private val errors = ErrorSkipPolicy()
    private var restoreJob: Job? = null
    private var publishedRevision = -1L

    /**
     * P04-04: when the current play counts in play_history. Restarted on every load / repeat-one
     * restart from the start position (2026-12-18: a restore past 30s used to add a play on every
     * app start); 30s of continuous playback, a seek restarts the count (2026-12-26).
     */
    private val playCount = PlayCountRule(HISTORY_MIN_MS)

    /** Car test 2026-12-26: pauses not from our UI keep "it was playing" for a while ([AutoPauseRule]). */
    private val autoPause = AutoPauseRule(AUTO_PAUSE_GRACE_MS)

    /** The next PLAY_PAUSE command comes from our own UI / notification ([noteCommandFromUi]). */
    private var uiCommandPending = false

    /** Re-tries auto-play for a few seconds after a restore or wake ([ensureStarted]). */
    private var startJob: Job? = null

    /** Uptime when the screen went off, or -1. */
    private var screenOffAt = -1L

    /**
     * Car test 2026-12-15 (user decision): "it was playing" for the next start. True once the user
     * plays; false only when the USER pauses (UI, notification, steering-wheel key via
     * [userPause]), the queue ends, playback stops on errors or the queue is cleared. Pauses by
     * the system (audio focus loss, becoming noisy at power-off, USB removed) keep it, so turning
     * the car off while playing resumes on the next start.
     */
    private var resumeIntent = false

    /** Set by the service once the session player exists (repeat/shuffle events). */
    var modesListener: ((repeatChanged: Boolean, shuffleChanged: Boolean) -> Unit)? = null

    val repeatMode: RepeatMode get() = queue.repeatMode
    val shuffleEnabled: Boolean get() = queue.shuffleEnabled

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_READY -> {
                    errors.onSuccess()
                    if (sessionState.status.value !is PlaybackStatus.Idle) sessionState.publishStatus(PlaybackStatus.Idle)
                }
                Player.STATE_ENDED -> onCompletion()
            }
        }

        override fun onPlayerError(error: PlaybackException) = onError(error)

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) saveState()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // P05-01 / T12: focus loss/duck shows up here (reason 2 = focus loss) — kept in the log for the car test.
            AppLog.i(TAG, "playWhenReady=$playWhenReady reason=$reason")
            // Paused by the system (focus loss, noisy) while the user wants it playing.
            if (!playWhenReady && resumeIntent) autoPause.onAutoPause(SystemClock.uptimeMillis())
            saveState()
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT) {
                playCount.onSeek(newPosition.positionMs)
            }
        }

        override fun onPlaybackSuppressionReasonChanged(reason: Int) {
            AppLog.i(TAG, "Playback suppression reason=$reason")
        }

        /** P05-02: shows whether Driving Mode really turned the video track off. */
        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            AppLog.i(TAG, "Tracks: video=${tracks.isTypeSelected(androidx.media3.common.C.TRACK_TYPE_VIDEO)} audio=${tracks.isTypeSelected(androidx.media3.common.C.TRACK_TYPE_AUDIO)}")
        }
    }

    init {
        exo.addListener(listener)
        scope.launch {
            var previous: Set<Long>? = null
            availableStorages.collect { now ->
                val lost = previous?.minus(now).orEmpty()
                previous = now
                if (lost.isNotEmpty()) onStoragesLost(lost)
            }
        }
        scope.launch {
            mediaChanged.collect { ids -> refreshMedia(ids) }
        }
        scope.launch {
            while (isActive) {
                delay(CHECKPOINT_MS)
                if (exo.isPlaying) saveState()
            }
        }
        // Deep sleep (head unit "off" without losing power): uptime stops, elapsed realtime does not.
        scope.launch {
            var lastUptime = SystemClock.uptimeMillis()
            var lastGap = SystemClock.elapsedRealtime() - lastUptime
            while (isActive) {
                delay(SLEEP_TICK_MS)
                val uptime = SystemClock.uptimeMillis()
                val gap = SystemClock.elapsedRealtime() - uptime
                if (gap - lastGap > SLEEP_MIN_MS) onWake("deep sleep ${(gap - lastGap) / 1000}s", lastUptime)
                lastUptime = uptime
                lastGap = gap
            }
        }
    }

    // ---- commands from controllers ----

    fun playSnapshot(mediaIds: List<Long>, startIndex: Int) {
        cancelRestore()
        errors.reset()
        scope.launch {
            media.putAll(repository.media(mediaIds.filterNot(media::containsKey)))
            val entry = queue.replace(mediaIds, startIndex)
            publishQueue()
            persistQueue()
            load(entry, 0, playWhenReady = true)
        }
    }

    fun playEntry(entryId: Long) {
        cancelRestore()
        errors.reset()
        val entry = queue.select(entryId) ?: return
        load(entry, 0, playWhenReady = true)
    }

    /** PQ-04/05: insert after the current entry or append. An empty queue starts playing them. */
    fun enqueue(mediaIds: List<Long>, next: Boolean) {
        if (mediaIds.isEmpty()) return
        scope.launch {
            media.putAll(repository.media(mediaIds.filterNot(media::containsKey)))
            val wasEmpty = queue.isEmpty
            if (next) queue.playNext(mediaIds) else queue.addToEnd(mediaIds)
            publishQueue()
            persistQueue()
            if (wasEmpty) load(queue.current, 0, playWhenReady = true)
        }
    }

    /** PQ-06: removing the current entry continues with the following one (same play state). */
    fun removeEntry(entryId: Long) {
        val wasCurrent = queue.remove(entryId)
        if (wasCurrent) {
            errors.reset()
            if (queue.current == null) {
                // Removed the last entry in play order: stop on the first one (like reaching the end).
                queue.first()?.let { queue.select(it.entryId) }
                load(queue.current, 0, playWhenReady = false)
            } else {
                load(queue.current, 0, playWhenReady = exo.playWhenReady, intent = resumeIntent)
            }
        }
        publishQueue()
        persistQueue()
    }

    /** PQ-08: empty queue, nothing loaded. */
    fun clearQueue() {
        cancelRestore()
        queue.clear()
        resumeIntent = false
        autoPause.clear()
        exo.stop()
        exo.clearMediaItems()
        publishQueue()
        repository.saveQueue(SavedQueue(emptyList(), emptyList(), currentState()), queue.revision)
    }

    /** PQ-07: reorder in the natural order (the shuffle permutation is unaffected). */
    fun moveEntry(entryId: Long, toIndex: Int) {
        val from = queue.entries.indexOfFirst { it.entryId == entryId }
        if (from < 0) return
        queue.move(from, toIndex.coerceIn(0, queue.size - 1))
        publishQueue()
        persistQueue()
    }

    /** Rows renamed/moved by the file manager: new URI/title for queued items (never the current one). */
    private suspend fun refreshMedia(ids: Set<Long>) {
        val relevant = ids.filter(media::containsKey)
        if (relevant.isEmpty()) return
        media.putAll(repository.media(relevant))
        publishedRevision = -1
        publishQueue()
    }

    fun hasNext() = queue.hasNext()
    fun hasPrevious() = queue.hasPrevious()

    fun next() {
        errors.reset()
        val entry = queue.skipToNext() ?: return
        cancelRestore()
        load(entry, 0, playWhenReady = exo.playWhenReady, intent = resumeIntent)
    }

    /**
     * [allowRestart]: restart the current item when more than 3s in. No longer used by the player
     * (Previous always changes item since 2026-12-12); with no previous item it restarts this one.
     */
    fun previous(allowRestart: Boolean) {
        errors.reset()
        val loaded = exo.currentMediaItem != null
        if (allowRestart && loaded && exo.currentPosition > RESTART_THRESHOLD_MS || !queue.hasPrevious()) {
            if (loaded) exo.seekTo(0)
            return
        }
        cancelRestore()
        load(queue.skipToPrevious(), 0, playWhenReady = exo.playWhenReady, intent = resumeIntent)
    }

    fun play() {
        errors.reset()
        uiCommandPending = false
        resumeIntent = true
        autoPause.clear()
        if (needsLoad()) {
            cancelRestore()
            load(queue.current, lastKnownPosition(), playWhenReady = true)
        } else {
            when (exo.playbackState) {
                Player.STATE_IDLE -> exo.prepare()
                Player.STATE_ENDED -> exo.seekTo(0)
            }
            exo.play()
        }
    }

    /** Called by the session before a PLAY_PAUSE command: whether our own UI / notification sent it. */
    fun noteCommandFromUi(fromUi: Boolean) {
        uiCommandPending = fromUi
    }

    /**
     * A pause asked for by a controller. From our UI or the notification it is the user's: the
     * next start stays paused. From a media key or another app's controller it may be the head
     * unit pausing at power-off (car test 2026-12-26): the saved state keeps "playing" for
     * [AUTO_PAUSE_GRACE_MS], then becomes paused. A steering-wheel Pause followed by turning the car
     * off within that time therefore resumes on the next start.
     */
    fun userPause(source: String) {
        val fromUi = uiCommandPending
        uiCommandPending = false
        AppLog.i(TAG, "User pause ($source, ${if (fromUi) "app" else "key/external"})")
        startJob?.cancel()
        if (!fromUi && resumeIntent) {
            autoPause.onAutoPause(SystemClock.uptimeMillis())
            scope.launch {
                delay(AUTO_PAUSE_GRACE_MS + 500)
                saveState()
            }
        } else if (fromUi) {
            autoPause.clear()
        }
        resumeIntent = false
        exo.playWhenReady = false
    }

    fun onScreenOff() {
        screenOffAt = SystemClock.uptimeMillis()
        AppLog.i(TAG, "Screen off (playing=${exo.isPlaying})")
    }

    fun onScreenOn() {
        val off = screenOffAt
        screenOffAt = -1
        AppLog.i(TAG, "Screen on")
        if (off >= 0) onWake("screen on", off)
    }

    /**
     * The head unit woke up (screen on after off, or a deep sleep ended) without restarting the
     * app: resume if it was paused by the system / a key around the time it went to sleep.
     */
    private fun onWake(what: String, sleptAtUptime: Long) {
        val resume = autoPause.resumeAfterSleep(sleptAtUptime)
        AppLog.i(TAG, "Wake ($what): playWhenReady=${exo.playWhenReady} resumeIntent=$resumeIntent autoPausedAt=${autoPause.pausedAt} sleptAt=$sleptAtUptime -> resume=$resume")
        if (!resume || exo.playWhenReady || queue.isEmpty || restoring()) return
        if (!settings.value.autoPlayOnStart) return
        play()
        ensureStarted(what)
    }

    /**
     * Car test 2026-12-26: right after power-on the head unit's own apps may hold audio focus, so
     * ExoPlayer's first request can be denied (it then sets playWhenReady false) or another app
     * may take focus away. Re-try a few times while the user still wants it playing.
     */
    private fun ensureStarted(why: String) {
        startJob?.cancel()
        startJob = scope.launch {
            repeat(START_RETRIES) { attempt ->
                delay(START_RETRY_MS)
                if (!resumeIntent || exo.currentMediaItem == null || exo.playerError != null) return@launch
                if (!exo.playWhenReady) {
                    AppLog.i(TAG, "Auto-play not running after $why; retry ${attempt + 1}/$START_RETRIES")
                    exo.play()
                }
            }
        }
    }

    fun prepareCurrent() {
        if (needsLoad()) {
            cancelRestore()
            load(queue.current, lastKnownPosition(), playWhenReady = exo.playWhenReady, intent = resumeIntent)
        } else if (exo.playbackState == Player.STATE_IDLE) {
            exo.prepare()
        }
    }

    fun setRepeatMode(mode: Int) {
        val m = RepeatMode.fromMedia3(mode)
        if (m == queue.repeatMode) return
        queue.repeatMode = m
        saveState()
        modesListener?.invoke(true, false)
    }

    fun setShuffle(enabled: Boolean) {
        if (enabled == queue.shuffleEnabled) return
        queue.setShuffle(enabled)
        persistQueue()
        modesListener?.invoke(false, true)
    }

    // ---- restore (AR-06..09) ----

    /** [loadSettings] must return the persisted settings, not the StateFlow's default (auto-play is on by default). */
    fun restore(loadSettings: suspend () -> AppSettings = { settings.value }) {
        restoreJob = scope.launch {
            sessionState.publishStatus(PlaybackStatus.Restoring)
            val prefs = loadSettings()
            val saved = runCatching { repository.load() }
                .onFailure { AppLog.e(TAG, "Restore failed", it) }
                .getOrNull()
            if (saved == null || saved.entries.isEmpty()) {
                sessionState.publishStatus(PlaybackStatus.Idle)
                return@launch
            }
            media.putAll(repository.media(saved.entries.map { it.mediaId }))
            queue.restore(
                saved.entries,
                saved.shuffleOrder,
                saved.state.currentEntryId,
                saved.state.shuffleEnabled,
                saved.state.repeatMode,
            )
            restoredPositionMs = if (prefs.exactResume) saved.state.positionMs else 0
            publishQueue()
            modesListener?.invoke(true, true)

            var entry = queue.current ?: return@launch
            val item = media[entry.mediaId]
            AppLog.i(TAG, "Restoring entry ${entry.entryId} (${item?.title}) at ${restoredPositionMs}ms, saved playWhenReady=${saved.state.playWhenReady}")
            when (if (item == null) SourceWait.MISSING else waitForSource(item)) {
                SourceWait.READY -> Unit
                SourceWait.CANCELLED -> return@launch
                SourceWait.MISSING -> {
                    // The file was deleted (its volume is mounted) or its row is gone: continue with
                    // the next readable entry from the start, instead of waiting forever.
                    val next = nextReadableEntry()
                    AppLog.i(TAG, "Restored item missing; continuing with ${next?.let { media[it.mediaId]?.title }}")
                    if (next == null) {
                        sessionState.publishStatus(PlaybackStatus.Error(item?.title ?: "", allFailed = true))
                        restoreJob = null
                        return@launch
                    }
                    queue.select(next.entryId)
                    publishQueue()
                    entry = next
                    restoredPositionMs = 0
                }
            }

            // Resume playing only if it was playing when the app/car stopped (never after a pause or a
            // permanent focus loss, AR) and the setting is on (default on since 2026-12-11).
            val autoPlay = prefs.autoPlayOnStart && saved.state.playWhenReady
            sessionState.publishStatus(PlaybackStatus.Idle)
            restoreJob = null
            load(entry, restoredPositionMs, autoPlay, intent = saved.state.playWhenReady)
            if (autoPlay) ensureStarted("restore")
        }
    }

    private var restoredPositionMs = 0L

    private enum class SourceWait { READY, MISSING, CANCELLED }

    /** Entries after the current one (play order) whose file can be read now. */
    private suspend fun nextReadableEntry(): QueueEntry? {
        val candidates = ArrayList<QueueEntry>()
        queue.nextMatching { candidates += it; false }
        return candidates.firstOrNull { e -> media[e.mediaId]?.let { availability.isReadable(it.uri) } == true }
    }

    /**
     * READY once readable. While the volume is not mounted keep waiting (slower after the 30s
     * budget, AR-08/09). If the volume IS mounted but the file stays unreadable, it was deleted:
     * MISSING (checked twice, a just-mounted volume may need a moment).
     */
    private suspend fun waitForSource(item: QueueMedia): SourceWait {
        val started = System.currentTimeMillis()
        var timedOut = false
        var missingChecks = 0
        while (scope.isActive) {
            if (availability.isReadable(item.uri)) return SourceWait.READY
            if (item.storageId in availableStorages.value) {
                if (++missingChecks >= 2) return SourceWait.MISSING
            } else {
                missingChecks = 0
            }
            val elapsed = System.currentTimeMillis() - started
            if (!timedOut && elapsed >= MOUNT_WAIT_MS) {
                timedOut = true
                AppLog.w(TAG, "Source still unavailable after ${MOUNT_WAIT_MS / 1000}s: ${item.uri}")
            }
            sessionState.publishStatus(PlaybackStatus.WaitingForSource(item.title, timedOut))
            delay(if (timedOut) 5_000 else 1_000)
        }
        return SourceWait.CANCELLED
    }

    private fun restoring() = restoreJob?.isActive == true

    private fun cancelRestore() {
        if (restoring()) {
            restoreJob?.cancel()
            sessionState.publishStatus(PlaybackStatus.Idle)
        }
        restoreJob = null
    }

    // ---- transitions ----

    /**
     * The current item's USB/SD was removed (ST, T14): continue with the next item whose source is
     * still there, or pause. Nothing auto-resumes when the stick comes back.
     */
    private fun onStoragesLost(lost: Set<Long>) {
        val entry = queue.current ?: return
        val item = media[entry.mediaId] ?: return
        if (item.storageId !in lost || exo.currentMediaItem == null) return
        val available = availableStorages.value
        val next = queue.nextMatching { e -> media[e.mediaId]?.storageId?.let { it in available } == true }
        AppLog.i(TAG, "Source of '${item.title}' removed; next available: ${next?.let { media[it.mediaId]?.title }}")
        if (next != null && exo.playWhenReady) {
            queue.select(next.entryId)
            load(next, 0, playWhenReady = true)
        } else {
            exo.pause()
            sessionState.publishStatus(PlaybackStatus.WaitingForSource(item.title, timedOut = true))
        }
    }

    private fun onCompletion() {
        if (exo.currentMediaItem == null) return // ENDED because the player was emptied
        recordHistory(finished = true)
        val before = queue.currentEntryId
        val next = queue.onCompletion()
        when {
            next == null -> {
                // End of the queue (repeat off): back to the first item, paused.
                val first = queue.first()
                if (first != null) queue.select(first.entryId)
                load(first, 0, playWhenReady = false)
            }
            next.entryId == before -> { // repeat one
                playCount.start(0)
                exo.seekTo(0)
                exo.play()
            }
            else -> load(next, 0, playWhenReady = true)
        }
    }

    private fun onError(error: PlaybackException) {
        val entry = queue.current
        val title = entry?.let { media[it.mediaId]?.title } ?: "?"
        // Expected for missing/unsupported files: one line, no stack trace.
        val cause = generateSequence(error.cause) { it.cause }.lastOrNull()?.message ?: error.message
        AppLog.w(TAG, "Playback error on entry ${entry?.entryId} ($title): ${error.errorCodeName} $cause")
        val message = "$title: ${error.errorCodeName}"
        when {
            !settings.value.skipErrors -> stopWithError(message, allFailed = false)
            !errors.onError(queue.size) -> stopWithError(message, allFailed = true)
            else -> {
                val next = queue.skipToNext()
                if (next == null) stopWithError(message, allFailed = false) else load(next, 0, playWhenReady = true)
            }
        }
    }

    private fun stopWithError(message: String, allFailed: Boolean) {
        AppLog.w(TAG, "Stopped on error (allFailed=$allFailed): $message")
        exo.playWhenReady = false
        resumeIntent = false
        autoPause.clear()
        publishCurrent()
        sessionState.publishStatus(PlaybackStatus.Error(message, allFailed))
        saveState()
    }

    /** [intent]: the saved "keep playing" intent; by default what was asked here. */
    private fun load(entry: QueueEntry?, positionMs: Long, playWhenReady: Boolean, intent: Boolean = playWhenReady) {
        resumeIntent = intent
        if (playWhenReady || !intent) autoPause.clear()
        if (entry == null) {
            exo.stop()
            exo.clearMediaItems()
            publishCurrent()
            saveState()
            return
        }
        val item = media[entry.mediaId]
        playCount.start(positionMs)
        // 2026-12-13 car test (user decision): Next/Previous/picking an item ALWAYS starts at 0 —
        // the per-video bookmark (PB-19) is no longer applied. Only the restore after an app
        // restart passes a saved position (AR, `exactResume`).
        exo.setMediaItem(entry.toMediaItem(item), positionMs.coerceAtLeast(0))
        // The fallback position for this item while nothing is loaded (error, before restore):
        // never let a restored position leak onto another item.
        restoredPositionMs = positionMs.coerceAtLeast(0)
        exo.playWhenReady = playWhenReady
        exo.prepare()
        if (sessionState.status.value is PlaybackStatus.Error) sessionState.publishStatus(PlaybackStatus.Idle)
        publishCurrent()
        saveState()
    }

    private fun needsLoad(): Boolean {
        val cur = queue.current ?: return false
        return exo.currentMediaItem?.mediaId != mediaIdOf(cur) || exo.playerError != null
    }

    private fun lastKnownPosition(): Long =
        if (exo.currentMediaItem != null && exo.playerError == null) exo.currentPosition else restoredPositionMs

    // ---- publishing / persistence ----

    private fun publishQueue() {
        if (queue.revision != publishedRevision) {
            publishedRevision = queue.revision
            sessionState.publishQueue(
                queue.entries.map { e ->
                    val m = media[e.mediaId]
                    QueueItemUi(e.entryId, e.mediaId, m?.title ?: "#${e.mediaId}", m?.artist, m?.type, m?.durationMs, m?.uri)
                },
            )
        }
        publishCurrent()
    }

    private fun publishCurrent() = sessionState.publishCurrent(queue.currentEntryId, queue.current?.mediaId)

    private fun recordHistory(finished: Boolean) {
        val entry = queue.current ?: return
        if (exo.currentMediaItem == null) return
        if (!playCount.shouldRecord(exo.currentPosition, finished)) return
        repository.recordPlay(entry.mediaId)
    }

    private fun currentState() = SavedState(
        currentEntryId = queue.currentEntryId,
        positionMs = if (exo.currentMediaItem != null) exo.currentPosition else restoredPositionMs,
        playWhenReady = autoPause.savedIntent(resumeIntent, SystemClock.uptimeMillis()),
        repeatMode = queue.repeatMode,
        shuffleEnabled = queue.shuffleEnabled,
    )

    private fun persistQueue() {
        repository.saveQueue(SavedQueue(queue.entries.toList(), queue.shuffleOrder(), currentState()), queue.revision)
    }

    /** Never overwrite the saved state with an empty one while the restore is still pending. */
    fun saveState() {
        if (restoring() || queue.isEmpty) return
        repository.saveState(currentState())
        val entry = queue.current ?: return
        if (exo.currentMediaItem == null || exo.playerError != null) return
        val position = exo.currentPosition
        recordHistory(finished = false)
        if (playCount.recorded) repository.recordListened(entry.mediaId, position)
    }

    fun release() {
        saveState()
        exo.removeListener(listener)
    }

    private fun mediaIdOf(entry: QueueEntry) = "entry:${entry.entryId}"

    private fun QueueEntry.toMediaItem(item: QueueMedia?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(item?.title)
            .setArtist(item?.artist)
            .setAlbumTitle(item?.album)
            .setMediaType(if (item?.type == MediaType.VIDEO) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaIdOf(this))
            .setUri(item?.uri?.let(Uri::parse) ?: Uri.EMPTY)
            .setMediaMetadata(metadata)
            .build()
    }

    private companion object {
        const val TAG = "Playback"
        const val CHECKPOINT_MS = 5_000L
        const val RESTART_THRESHOLD_MS = 3_000L
        const val MOUNT_WAIT_MS = 30_000L
        const val HISTORY_MIN_MS = 30_000L
        const val AUTO_PAUSE_GRACE_MS = 30_000L
        const val START_RETRIES = 5
        const val START_RETRY_MS = 3_000L
        const val SLEEP_TICK_MS = 2_000L
        const val SLEEP_MIN_MS = 10_000L
    }
}
