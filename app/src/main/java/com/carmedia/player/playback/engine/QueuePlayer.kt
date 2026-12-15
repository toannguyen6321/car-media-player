@file:OptIn(UnstableApi::class)

package com.carmedia.player.playback.engine

import androidx.annotation.OptIn
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import java.util.concurrent.CopyOnWriteArraySet

/**
 * The Player the MediaSession exposes (notification, steering-wheel keys, our UI controller).
 *
 * ExoPlayer only ever holds the current item; next/previous/repeat/shuffle are answered by
 * [PlaybackCoordinator] from the queue model, so the queue rules (T08) live in one tested place
 * and very large queues never have to be mirrored into a player timeline.
 *
 * Controllers cannot replace media items: the queue changes only through our custom commands.
 */
class QueuePlayer(
    private val exo: ExoPlayer,
    private val coordinator: PlaybackCoordinator,
) : ForwardingPlayer(exo) {

    private val listeners = CopyOnWriteArraySet<Player.Listener>()
    private val wrapped = java.util.concurrent.ConcurrentHashMap<Player.Listener, Player.Listener>()

    override fun addListener(listener: Player.Listener) {
        listeners += listener
        // ExoPlayer reports ITS commands (one item → no "next"), and ForwardingPlayer passes them on
        // as-is: the session would then tell controllers Next/Previous are unavailable and
        // MediaController silently drops seekToNext(). Report the queue's commands instead.
        val w = CommandsListener(listener) { availableCommands }
        wrapped[listener] = w
        super.addListener(w)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners -= listener
        wrapped.remove(listener)?.let { super.removeListener(it) }
    }

    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
            .addAll(*QUEUE_COMMANDS)
            .removeAll(Player.COMMAND_SET_MEDIA_ITEM, Player.COMMAND_CHANGE_MEDIA_ITEMS)
            .build()

    override fun isCommandAvailable(command: Int): Boolean = getAvailableCommands().contains(command)

    // ---- queue navigation ----

    override fun hasNextMediaItem(): Boolean = coordinator.hasNext()
    override fun hasPreviousMediaItem(): Boolean = coordinator.hasPrevious()

    override fun seekToNext() = coordinator.next()
    override fun seekToNextMediaItem() = coordinator.next()
    // User decision 2026-12-12: Previous always goes to the previous item, even mid-song (no
    // "first press restarts the song"), for the on-screen button and the steering-wheel key alike.
    override fun seekToPrevious() = coordinator.previous(allowRestart = false)
    override fun seekToPreviousMediaItem() = coordinator.previous(allowRestart = false)

    @Deprecated("Deprecated in Media3")
    override fun next() = coordinator.next()

    @Deprecated("Deprecated in Media3")
    override fun seekToNextWindow() = coordinator.next()

    @Deprecated("Deprecated in Media3")
    override fun seekToPreviousWindow() = coordinator.previous(allowRestart = false)

    // ---- modes (kept in the queue, ExoPlayer itself always stays at OFF / no shuffle) ----

    override fun getRepeatMode(): Int = coordinator.repeatMode.media3
    override fun setRepeatMode(repeatMode: Int) = coordinator.setRepeatMode(repeatMode)
    override fun getShuffleModeEnabled(): Boolean = coordinator.shuffleEnabled
    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) = coordinator.setShuffle(shuffleModeEnabled)

    // ---- play: re-prepare after an error stop or when a restored item is not loaded yet ----

    override fun play() = coordinator.play()

    // Pauses from controllers are the user's (UI, notification, steering-wheel key): they clear the
    // "resume on next start" intent; the system's pauses (focus loss, noisy) go to ExoPlayer directly.
    override fun pause() = coordinator.userPause("pause")

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady) coordinator.play() else coordinator.userPause("setPlayWhenReady")
    }

    override fun prepare() = coordinator.prepareCurrent()

    /** Called by the coordinator when repeat/shuffle change, which ExoPlayer never reports. */
    internal fun notifyModesChanged(repeatChanged: Boolean, shuffleChanged: Boolean) {
        val flags = FlagSet.Builder()
        if (repeatChanged) flags.add(Player.EVENT_REPEAT_MODE_CHANGED)
        if (shuffleChanged) flags.add(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)
        val events = Player.Events(flags.build())
        for (l in listeners) {
            if (repeatChanged) l.onRepeatModeChanged(repeatMode)
            if (shuffleChanged) l.onShuffleModeEnabledChanged(shuffleModeEnabled)
            l.onEvents(this, events)
        }
    }

    private companion object {
        val QUEUE_COMMANDS = intArrayOf(
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SET_REPEAT_MODE,
            Player.COMMAND_SET_SHUFFLE_MODE,
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_PREPARE,
        )
    }
}
