package com.carmedia.player.diagnostics

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

enum class TestStatus { PENDING, RUNNING, PASS, FAIL }

data class PlaybackTestItem(
    val uri: String,
    val name: String,
    val status: TestStatus = TestStatus.PENDING,
    val detail: String = "",
)

data class PlaybackTestResult(val pass: Boolean, val detail: String)

/**
 * P00-08 codec spike. Throwaway harness for the Diagnostics screen only: the real player lives
 * in PlaybackService from Phase 01. Must be used on the main thread.
 *
 * Also exposes a MediaSession so steering-wheel / media keys can be observed (P00-09).
 */
@OptIn(UnstableApi::class)
class PlaybackTester(context: Context) {

    val player: ExoPlayer = ExoPlayer.Builder(
        context,
        DefaultRenderersFactory(context).setEnableDecoderFallback(true),
    ).build()

    private val session = MediaSession.Builder(context, KeyLoggingPlayer(player))
        .setId("diagnostics-playback-test")
        .build()

    private var audioDecoder: String? = null
    private var videoDecoder: String? = null
    private var lastError: PlaybackException? = null

    init {
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                audioDecoder = decoderName
            }

            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                videoDecoder = decoderName
            }
        })
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                lastError = error
            }
        })
    }

    suspend fun test(uri: Uri, playMs: Long = 3_000): PlaybackTestResult {
        audioDecoder = null
        videoDecoder = null
        lastError = null
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()
        try {
            val ready = withTimeoutOrNull(10_000) { awaitReadyOrError() }
                ?: return PlaybackTestResult(false, "timeout: not ready after 10s")
            if (!ready) return PlaybackTestResult(false, errorText())

            val tracks = describeTracks(player.currentTracks)
            if (tracks.unsupported.isNotEmpty()) {
                return PlaybackTestResult(false, "unsupported ${tracks.unsupported.joinToString()} · ${tracks.text}")
            }
            val start = player.currentPosition
            delay(playMs)
            lastError?.let { return PlaybackTestResult(false, errorText() + " · " + tracks.text) }
            val advanced = player.currentPosition - start
            val vs = player.videoSize
            val video = if (vs.width > 0) "shown ${vs.width}×${vs.height} PAR ${"%.2f".format(Locale.US, vs.pixelWidthHeightRatio)}" else null
            val decoders = listOfNotNull(audioDecoder?.let { "A=$it" }, videoDecoder?.let { "V=$it" }).joinToString(" ")
            val detail = listOf(tracks.text, video, decoders, "advanced ${advanced}ms")
                .filterNot { it.isNullOrBlank() }
                .joinToString(" · ")
            // Short clips may finish inside the window; ENDED also counts as playable.
            val ok = advanced >= playMs / 3 || player.playbackState == Player.STATE_ENDED
            return PlaybackTestResult(ok, if (ok) detail else "position did not advance · $detail")
        } finally {
            player.stop()
            player.clearMediaItems()
        }
    }

    fun release() {
        session.release()
        player.release()
    }

    private fun errorText(): String =
        lastError?.let { "${it.errorCodeName}: ${it.cause?.javaClass?.simpleName ?: ""} ${it.cause?.message ?: it.message ?: ""}".trim() }
            ?: "unknown error"

    private suspend fun awaitReadyOrError(): Boolean = suspendCancellableCoroutine { cont ->
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) finish(true)
            }

            override fun onPlayerError(error: PlaybackException) = finish(false)

            fun finish(value: Boolean) {
                player.removeListener(this)
                if (cont.isActive) cont.resume(value)
            }
        }
        when {
            player.playerError != null -> cont.resume(false)
            player.playbackState == Player.STATE_READY -> cont.resume(true)
            else -> {
                player.addListener(listener)
                cont.invokeOnCancellation { player.removeListener(listener) }
            }
        }
    }

    private data class TrackSummary(val text: String, val unsupported: List<String>)

    private fun describeTracks(tracks: Tracks): TrackSummary {
        val parts = mutableListOf<String>()
        val unsupported = mutableListOf<String>()
        for (group in tracks.groups) {
            val type = when (group.type) {
                C.TRACK_TYPE_AUDIO -> "audio"
                C.TRACK_TYPE_VIDEO -> "video"
                C.TRACK_TYPE_TEXT -> "text"
                else -> continue
            }
            if (!group.isSupported && type != "text") unsupported += "$type(${group.getTrackFormat(0).sampleMimeType})"
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val f = group.getTrackFormat(i)
                parts += when (type) {
                    "video" -> "${f.sampleMimeType} ${f.codecs ?: ""} ${f.width}×${f.height} rot ${f.rotationDegrees}".replace("  ", " ")
                    "audio" -> "${f.sampleMimeType} ${f.sampleRate}Hz ${f.channelCount}ch"
                    else -> "${f.sampleMimeType}"
                }
            }
        }
        return TrackSummary(parts.joinToString(" · "), unsupported)
    }
}

/** Logs the commands the media session receives (steering wheel / media buttons). */
@OptIn(UnstableApi::class)
private class KeyLoggingPlayer(player: Player) : ForwardingPlayer(player) {
    // Advertise next/previous so the session forwards those buttons even with a single item.
    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .build()

    override fun isCommandAvailable(command: Int): Boolean =
        command == Player.COMMAND_SEEK_TO_NEXT || command == Player.COMMAND_SEEK_TO_PREVIOUS ||
            super.isCommandAvailable(command)

    override fun play() {
        DiagnosticEvents.key("Session: play")
        super.play()
    }

    override fun pause() {
        DiagnosticEvents.key("Session: pause")
        super.pause()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        DiagnosticEvents.key("Session: setPlayWhenReady($playWhenReady)")
        super.setPlayWhenReady(playWhenReady)
    }

    override fun seekToNext() = DiagnosticEvents.key("Session: next")
    override fun seekToNextMediaItem() = DiagnosticEvents.key("Session: next item")
    override fun seekToPrevious() = DiagnosticEvents.key("Session: previous")
    override fun seekToPreviousMediaItem() = DiagnosticEvents.key("Session: previous item")

    override fun stop() {
        DiagnosticEvents.key("Session: stop")
        super.stop()
    }
}
