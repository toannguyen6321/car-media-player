package com.carmedia.player.ui.scaffold

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.playback.session.PlaybackSessionState
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.playback.session.PlaybackStatus
import com.carmedia.player.playback.session.PlayerUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MiniPlayerUi(
    val player: PlayerUiState = PlayerUiState(),
    /** Title of the current queue entry even before it is loaded (restore / waiting for source). */
    val title: String? = null,
    val artist: String? = null,
    val status: PlaybackStatus = PlaybackStatus.Idle,
    val hasQueue: Boolean = false,
)

@HiltViewModel
class MiniPlayerViewModel @Inject constructor(
    private val holder: PlaybackStateHolder,
    sessionState: PlaybackSessionState,
) : ViewModel() {

    val ui: StateFlow<MiniPlayerUi> = combine(
        holder.state,
        sessionState.status,
        sessionState.queue,
        sessionState.currentEntryId,
    ) { player, status, queue, currentId ->
        val current = currentId?.let { id -> queue.firstOrNull { it.entryId == id } }
        MiniPlayerUi(
            player = player,
            title = player.title ?: current?.title,
            artist = player.artist ?: current?.subtitle,
            status = status,
            hasQueue = queue.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MiniPlayerUi())

    fun playPause() = holder.togglePlayPause()
    fun next() = holder.next()
    fun previous() = holder.previous()
    fun seekTo(positionMs: Long) = holder.seekTo(positionMs)
    fun toggleShuffle() = holder.toggleShuffle()
    fun cycleRepeat() = holder.cycleRepeat()
}
