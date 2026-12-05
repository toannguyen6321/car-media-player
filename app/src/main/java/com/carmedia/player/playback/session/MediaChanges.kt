package com.carmedia.player.playback.session

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-process signal that media rows changed outside the scanner (rename/move/delete in the file
 * manager, P04-06). The playback coordinator reloads those IDs so queued items keep a valid URI.
 */
@Singleton
class MediaChanges @Inject constructor() {
    private val _changed = MutableSharedFlow<Set<Long>>(extraBufferCapacity = 16)
    val changed: SharedFlow<Set<Long>> = _changed.asSharedFlow()

    fun notify(ids: Set<Long>) {
        if (ids.isNotEmpty()) _changed.tryEmit(ids)
    }
}
