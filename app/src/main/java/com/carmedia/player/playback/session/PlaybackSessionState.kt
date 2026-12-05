package com.carmedia.player.playback.session

import com.carmedia.player.core.model.MediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class QueueItemUi(
    val entryId: Long,
    val mediaId: Long,
    val title: String,
    val subtitle: String?,
    val type: MediaType?,
    val durationMs: Long?,
    /** Content URI for the thumbnail; null if the media row is unknown. */
    val uri: String? = null,
)

sealed interface PlaybackStatus {
    data object Idle : PlaybackStatus
    data object Restoring : PlaybackStatus

    /** AR-08/09: the restored item's source is not readable yet (USB mounts late after ACC on). */
    data class WaitingForSource(val title: String, val timedOut: Boolean) : PlaybackStatus

    /** PB-12/T09: every item failed (or skipping is off) — playback stopped. */
    data class Error(val message: String, val allFailed: Boolean) : PlaybackStatus
}

/**
 * Read-only view of the queue published by the playback service for the UI (same process).
 * The service is the only writer; the player itself only holds the current item, so the queue
 * is not visible through MediaController.
 */
@Singleton
class PlaybackSessionState @Inject constructor() {
    private val _queue = MutableStateFlow<List<QueueItemUi>>(emptyList())
    val queue: StateFlow<List<QueueItemUi>> = _queue.asStateFlow()

    private val _currentEntryId = MutableStateFlow<Long?>(null)
    val currentEntryId: StateFlow<Long?> = _currentEntryId.asStateFlow()

    private val _currentMediaId = MutableStateFlow<Long?>(null)

    /** Media ID of the current entry (favorite / info of what is playing). */
    val currentMediaId: StateFlow<Long?> = _currentMediaId.asStateFlow()

    private val _status = MutableStateFlow<PlaybackStatus>(PlaybackStatus.Idle)
    val status: StateFlow<PlaybackStatus> = _status.asStateFlow()

    internal fun publishQueue(items: List<QueueItemUi>) {
        _queue.value = items
    }

    internal fun publishCurrent(entryId: Long?, mediaId: Long?) {
        _currentEntryId.value = entryId
        _currentMediaId.value = mediaId
    }

    internal fun publishStatus(status: PlaybackStatus) {
        _status.value = status
    }
}
