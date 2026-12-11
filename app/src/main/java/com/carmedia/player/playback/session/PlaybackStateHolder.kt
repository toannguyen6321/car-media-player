package com.carmedia.player.playback.session

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.playback.queue.RepeatMode
import com.carmedia.player.playback.service.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class PlayerUiState(
    val connected: Boolean = false,
    val hasMedia: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val isVideo: Boolean = false,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val speed: Float = 1f,
    /** Display size of the video (pixel aspect ratio applied), 0 if unknown / audio. */
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
)

/**
 * P01-02: the UI's only way to playback. Connects a MediaController to [PlaybackService]
 * asynchronously and exposes state as StateFlow; it never owns a player. Main thread only.
 */
@Singleton
class PlaybackStateHolder @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var future: ListenableFuture<MediaController>? = null
    private val pending = ArrayList<(MediaController) -> Unit>()
    private var ticker: Job? = null

    private val _controller = MutableStateFlow<Player?>(null)

    /** For attaching a video surface only (PlayerView). Never cache it beyond composition. */
    val player: StateFlow<Player?> = _controller.asStateFlow()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(player)
    }

    /** Idempotent; called when the activity starts. Binding also starts the service and its restore. */
    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            val controller = runCatching { f.get() }.getOrElse {
                AppLog.e(TAG, "MediaController connection failed", it)
                future = null
                return@addListener
            }
            controller.addListener(listener)
            _controller.value = controller
            refresh(controller)
            pending.forEach { it(controller) }
            pending.clear()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun withController(action: (MediaController) -> Unit) {
        val c = _controller.value as? MediaController
        if (c != null) action(c) else {
            pending += action
            connect()
        }
    }

    fun playSnapshot(mediaIds: List<Long>, startIndex: Int) = withController {
        it.sendCustomCommand(PlaybackCommands.playSnapshot, PlaybackCommands.snapshotArgs(mediaIds.toLongArray(), startIndex))
    }

    /** "Shuffle" buttons (PL): shuffle on first, so the snapshot is permuted from a random start. */
    fun playShuffled(mediaIds: List<Long>) {
        if (mediaIds.isEmpty()) return
        withController { it.shuffleModeEnabled = true }
        playSnapshot(mediaIds, mediaIds.indices.random())
    }

    fun playEntry(entryId: Long) = withController {
        it.sendCustomCommand(PlaybackCommands.playEntry, PlaybackCommands.entryArgs(entryId))
    }

    fun playNext(mediaIds: List<Long>) = withController {
        it.sendCustomCommand(PlaybackCommands.playNext, PlaybackCommands.mediaArgs(mediaIds.toLongArray()))
    }

    fun addToQueue(mediaIds: List<Long>) = withController {
        it.sendCustomCommand(PlaybackCommands.addToQueue, PlaybackCommands.mediaArgs(mediaIds.toLongArray()))
    }

    fun removeEntry(entryId: Long) = withController {
        it.sendCustomCommand(PlaybackCommands.removeEntry, PlaybackCommands.entryArgs(entryId))
    }

    fun moveEntry(entryId: Long, toIndex: Int) = withController {
        it.sendCustomCommand(PlaybackCommands.moveEntry, PlaybackCommands.moveArgs(entryId, toIndex))
    }

    fun clearQueue() = withController { it.sendCustomCommand(PlaybackCommands.clearQueue, android.os.Bundle.EMPTY) }

    /** PB-15: 0.5x–2x; resets to 1x on app restart (not persisted). */
    fun setSpeed(speed: Float) = withController { it.setPlaybackSpeed(speed) }

    fun seekBy(deltaMs: Long) = withController {
        val dur = it.duration.takeIf { d -> d > 0 } ?: Long.MAX_VALUE
        it.seekTo((it.currentPosition + deltaMs).coerceIn(0, dur))
    }

    /**
     * P05-02: Driving Mode plays video files as audio only. The video track is disabled on the
     * service's one player (not a second player, not a layout change), so position never resets.
     */
    fun setVideoTrackEnabled(enabled: Boolean) = withController {
        val params = it.trackSelectionParameters
        if (params.disabledTrackTypes.contains(androidx.media3.common.C.TRACK_TYPE_VIDEO) == !enabled) return@withController
        it.trackSelectionParameters = params.buildUpon().setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, !enabled).build()
    }

    fun togglePlayPause() = withController { if (it.playWhenReady) it.pause() else it.play() }
    fun next() = withController { it.seekToNext() }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(positionMs: Long) = withController { it.seekTo(positionMs) }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    /**
     * P06-01 (A5): Settings › Phát media › Chế độ phát. It is the queue's own repeat/shuffle (saved in
     * playback_state and kept for the next queue), not a second setting that could disagree with it.
     */
    fun setPlayMode(repeatMode: Int, shuffle: Boolean) = withController {
        it.shuffleModeEnabled = shuffle
        it.repeatMode = repeatMode
    }

    /** OFF -> ALL -> ONE -> OFF, like the mockup's repeat button. */
    fun cycleRepeat() = withController {
        it.repeatMode = when (RepeatMode.fromMedia3(it.repeatMode)) {
            RepeatMode.OFF -> Player.REPEAT_MODE_ALL
            RepeatMode.ALL -> Player.REPEAT_MODE_ONE
            RepeatMode.ONE -> Player.REPEAT_MODE_OFF
        }
    }

    private fun refresh(p: Player) {
        val md = p.mediaMetadata
        _state.value = PlayerUiState(
            connected = true,
            hasMedia = p.currentMediaItem != null,
            title = md.title?.toString(),
            artist = md.artist?.toString(),
            isVideo = md.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO,
            isPlaying = p.isPlaying,
            playWhenReady = p.playWhenReady,
            buffering = p.playbackState == Player.STATE_BUFFERING,
            positionMs = p.currentPosition.coerceAtLeast(0),
            durationMs = p.duration.takeIf { it > 0 } ?: 0,
            repeatMode = RepeatMode.fromMedia3(p.repeatMode),
            shuffleEnabled = p.shuffleModeEnabled,
            speed = p.playbackParameters.speed,
            videoWidth = p.videoSize.let { (it.width * it.pixelWidthHeightRatio).toInt() },
            videoHeight = p.videoSize.height,
        )
        if (p.isPlaying) startTicker(p) else stopTicker()
    }

    private fun startTicker(p: Player) {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                delay(500)
                _state.update { it.copy(positionMs = p.currentPosition.coerceAtLeast(0)) }
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private companion object {
        const val TAG = "PlaybackHolder"
    }
}
