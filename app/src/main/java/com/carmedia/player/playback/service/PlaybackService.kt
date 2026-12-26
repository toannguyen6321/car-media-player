@file:OptIn(UnstableApi::class)

package com.carmedia.player.playback.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.carmedia.player.MainActivity
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.repository.PlaybackRepository
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.playback.engine.PlaybackCoordinator
import com.carmedia.player.playback.engine.QueuePlayer
import com.carmedia.player.playback.engine.SourceAvailability
import com.carmedia.player.playback.session.MediaChanges
import com.carmedia.player.playback.session.PlaybackCommands
import com.carmedia.player.playback.session.PlaybackSessionState
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * P01-01: the single owner of the player, the queue and playback state. Exactly one ExoPlayer
 * exists for the whole app; UI screens only connect a MediaController and attach/detach a
 * video surface, so navigating never recreates the player or resets the position (T10).
 *
 * Foreground + media notification are managed by MediaSessionService while playing (CAR-01..03).
 */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject lateinit var repository: PlaybackRepository
    @Inject lateinit var sessionState: PlaybackSessionState
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var availability: SourceAvailability
    @Inject lateinit var storageRegistry: StorageRegistry
    @Inject lateinit var mediaChanges: MediaChanges

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var exo: ExoPlayer
    private lateinit var coordinator: PlaybackCoordinator
    private lateinit var player: QueuePlayer
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        AppLog.i(TAG, "Service created")
        exo = ExoPlayer.Builder(this, DefaultRenderersFactory(this).setEnableDecoderFallback(true))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                // The ONLY audio focus handling in the app (CAR-05..08): ducks for navigation
                // prompts, pauses on calls / transient loss, never resumes after permanent loss.
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val settings = settingsRepository.settings.stateIn(scope, SharingStarted.Eagerly, AppSettings())
        val availableStorages = storageRegistry.sources
            .map { list -> list.filter { it.available }.map { it.id }.toSet() }
            .stateIn(scope, SharingStarted.Eagerly, emptySet())
        coordinator = PlaybackCoordinator(exo, repository, sessionState, settings, availability, scope, availableStorages, mediaChanges.changed)
        player = QueuePlayer(exo, coordinator)
        coordinator.modesListener = { repeat, shuffle -> player.notifyModesChanged(repeat, shuffle) }

        session = MediaSession.Builder(this, player)
            .setId(SESSION_ID)
            .setCallback(Callback())
            .setSessionActivity(openAppIntent())
            .build()

        coordinator.restore { settingsRepository.settings.first() }

        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /** Car test 2026-12-26: a head unit that sleeps at ACC off turns the screen off/on (resume on wake). */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> coordinator.onScreenOff()
                Intent.ACTION_SCREEN_ON -> coordinator.onScreenOn()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiping the app away keeps audio playing; an idle service goes away (Back never stops playback). */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!exo.playWhenReady || exo.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        AppLog.i(TAG, "Service destroyed")
        runCatching { unregisterReceiver(screenReceiver) }
        coordinator.release()
        session?.release()
        session = null
        exo.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private inner class Callback : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val builder = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            // Queue commands only for our own UI; other controllers get transport controls only.
            if (controller.packageName == packageName) {
                builder.setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .apply { PlaybackCommands.all.forEach { add(it) } }
                        .build(),
                )
            }
            return builder.build()
        }

        /** Set by a media key event; the play/pause it turns into is then not the UI's. */
        private var mediaKeyPending = false

        /** Media keys (steering wheel, head unit) reach the session here before becoming commands. */
        override fun onMediaButtonEvent(session: MediaSession, controllerInfo: MediaSession.ControllerInfo, intent: Intent): Boolean {
            mediaKeyPending = true
            return false // default handling
        }

        /**
         * Tells the coordinator whether a play/pause comes from our own UI or the notification
         * (Media3 controllers of this app) or from a media key / another app, which may be the
         * head unit pausing at power-off (car test 2026-12-26). Media3 delivers media keys under
         * this app's own controller info, hence [onMediaButtonEvent].
         */
        override fun onPlayerCommandRequest(session: MediaSession, controller: MediaSession.ControllerInfo, playerCommand: Int): Int {
            if (playerCommand == Player.COMMAND_PLAY_PAUSE) {
                val fromUi = !mediaKeyPending && controller.packageName == packageName &&
                    controller.controllerVersion != MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION
                if (!fromUi) AppLog.i(TAG, "Play/pause by ${if (mediaKeyPending) "media key" else controller.packageName}")
                coordinator.noteCommandFromUi(fromUi)
            }
            mediaKeyPending = false
            return SessionResult.RESULT_SUCCESS
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customAction: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customAction.customAction) {
                PlaybackCommands.PLAY_SNAPSHOT -> {
                    val ids = args.getLongArray(PlaybackCommands.ARG_MEDIA_IDS)
                        ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                    coordinator.playSnapshot(ids.toList(), args.getInt(PlaybackCommands.ARG_START_INDEX))
                }
                PlaybackCommands.PLAY_ENTRY -> coordinator.playEntry(args.getLong(PlaybackCommands.ARG_ENTRY_ID))
                PlaybackCommands.PLAY_NEXT, PlaybackCommands.ADD_TO_QUEUE -> {
                    val ids = args.getLongArray(PlaybackCommands.ARG_MEDIA_IDS)
                        ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                    coordinator.enqueue(ids.toList(), next = customAction.customAction == PlaybackCommands.PLAY_NEXT)
                }
                PlaybackCommands.REMOVE_ENTRY -> coordinator.removeEntry(args.getLong(PlaybackCommands.ARG_ENTRY_ID))
                PlaybackCommands.CLEAR_QUEUE -> coordinator.clearQueue()
                PlaybackCommands.MOVE_ENTRY ->
                    coordinator.moveEntry(args.getLong(PlaybackCommands.ARG_ENTRY_ID), args.getInt(PlaybackCommands.ARG_TO_INDEX))
                else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private companion object {
        const val TAG = "PlaybackService"
        const val SESSION_ID = "car-media-player"
    }
}
