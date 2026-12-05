package com.carmedia.player.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.database.dao.FavoriteDao
import com.carmedia.player.data.database.dao.HistoryDao
import com.carmedia.player.data.database.entity.FavoriteEntity
import com.carmedia.player.data.database.entity.MediaItemEntity
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.playback.session.PlaybackSessionState
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.playback.session.PlaybackStatus
import com.carmedia.player.playback.session.PlayerUiState
import com.carmedia.player.playback.session.QueueItemUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NowPlayingUi(
    val player: PlayerUiState = PlayerUiState(),
    val status: PlaybackStatus = PlaybackStatus.Idle,
    val queue: List<QueueItemUi> = emptyList(),
    val currentEntryId: Long? = null,
    /** Full row of the current media (Info panel, art); null before the queue is known. */
    val media: MediaItemEntity? = null,
    val favorite: Boolean = false,
    val storageLabel: String? = null,
) {
    val current: QueueItemUi? get() = currentEntryId?.let { id -> queue.firstOrNull { it.entryId == id } }
    val title: String? get() = player.title ?: current?.title
}

/** P03-03/04/05: state + intents of the Audio, Video and fullscreen players. Never owns a player. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NowPlayingViewModel @Inject constructor(
    private val holder: PlaybackStateHolder,
    session: PlaybackSessionState,
    historyDao: HistoryDao,
    private val favoriteDao: FavoriteDao,
    registry: StorageRegistry,
) : ViewModel() {

    private val media = session.currentMediaId.flatMapLatest { id -> id?.let(historyDao::observeMedia) ?: flowOf(null) }
    private val favorite = session.currentMediaId.flatMapLatest { id -> id?.let(favoriteDao::observeIsFavorite) ?: flowOf(false) }

    private val base = combine(holder.state, session.status, session.queue, session.currentEntryId) { p, s, q, c ->
        NowPlayingUi(player = p, status = s, queue = q, currentEntryId = c)
    }

    val ui: StateFlow<NowPlayingUi> = combine(base, media, favorite, registry.sources) { b, m, f, sources ->
        b.copy(media = m, favorite = f, storageLabel = m?.let { row -> sources.firstOrNull { it.id == row.storageId }?.label })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowPlayingUi())

    val actions = TransportActions(
        playPause = holder::togglePlayPause,
        previous = holder::previous,
        next = holder::next,
        shuffle = holder::toggleShuffle,
        repeat = holder::cycleRepeat,
    )

    fun seekTo(positionMs: Long) = holder.seekTo(positionMs)
    fun seekBy(deltaMs: Long) = holder.seekBy(deltaMs)
    fun setSpeed(speed: Float) = holder.setSpeed(speed)
    fun playEntry(entryId: Long) = holder.playEntry(entryId)
    fun removeEntry(entryId: Long) = holder.removeEntry(entryId)
    fun moveEntry(entryId: Long, toIndex: Int) = holder.moveEntry(entryId, toIndex)
    fun clearQueue() = holder.clearQueue()

    /** Favorites survive USB removal (media rows are never deleted while referenced). */
    fun toggleFavorite() {
        val ui = ui.value
        val id = ui.media?.id ?: return
        viewModelScope.launch {
            if (ui.favorite) favoriteDao.remove(id) else favoriteDao.add(FavoriteEntity(id, System.currentTimeMillis()))
        }
    }
}
