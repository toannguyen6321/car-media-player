package com.carmedia.player.playback.session

import android.os.Bundle
import androidx.media3.session.SessionCommand

/**
 * Custom session commands used by our own UI (accepted only from this package). Queue changes go
 * through the service so it stays the single owner of the queue; the player never receives
 * setMediaItems from controllers.
 */
object PlaybackCommands {
    /** Replace the queue with a snapshot and start at [ARG_START_INDEX] (ML-13, T07). */
    const val PLAY_SNAPSHOT = "com.carmedia.player.PLAY_SNAPSHOT"

    /** Play an entry already in the queue, without rebuilding it (PQ-03). */
    const val PLAY_ENTRY = "com.carmedia.player.PLAY_ENTRY"

    /** Insert media right after the current entry (PQ-04). */
    const val PLAY_NEXT = "com.carmedia.player.PLAY_NEXT"

    /** Append media to the end of the queue (PQ-05). */
    const val ADD_TO_QUEUE = "com.carmedia.player.ADD_TO_QUEUE"

    /** Remove one entry (PQ-06); removing the current one continues with the following entry. */
    const val REMOVE_ENTRY = "com.carmedia.player.REMOVE_ENTRY"

    /** Empty the queue and stop (PQ-08). */
    const val CLEAR_QUEUE = "com.carmedia.player.CLEAR_QUEUE"

    /** Move an entry to [ARG_TO_INDEX] in the natural order (PQ-07). */
    const val MOVE_ENTRY = "com.carmedia.player.MOVE_ENTRY"

    const val ARG_MEDIA_IDS = "media_ids"
    const val ARG_TO_INDEX = "to_index"
    const val ARG_START_INDEX = "start_index"
    const val ARG_ENTRY_ID = "entry_id"

    val playSnapshot = SessionCommand(PLAY_SNAPSHOT, Bundle.EMPTY)
    val playEntry = SessionCommand(PLAY_ENTRY, Bundle.EMPTY)
    val playNext = SessionCommand(PLAY_NEXT, Bundle.EMPTY)
    val addToQueue = SessionCommand(ADD_TO_QUEUE, Bundle.EMPTY)
    val removeEntry = SessionCommand(REMOVE_ENTRY, Bundle.EMPTY)
    val clearQueue = SessionCommand(CLEAR_QUEUE, Bundle.EMPTY)

    val moveEntry = SessionCommand(MOVE_ENTRY, Bundle.EMPTY)

    val all = listOf(playSnapshot, playEntry, playNext, addToQueue, removeEntry, clearQueue, moveEntry)

    fun mediaArgs(mediaIds: LongArray) = Bundle().apply { putLongArray(ARG_MEDIA_IDS, mediaIds) }

    fun snapshotArgs(mediaIds: LongArray, startIndex: Int) = Bundle().apply {
        putLongArray(ARG_MEDIA_IDS, mediaIds)
        putInt(ARG_START_INDEX, startIndex)
    }

    fun entryArgs(entryId: Long) = Bundle().apply { putLong(ARG_ENTRY_ID, entryId) }

    fun moveArgs(entryId: Long, toIndex: Int) = Bundle().apply {
        putLong(ARG_ENTRY_ID, entryId)
        putInt(ARG_TO_INDEX, toIndex)
    }
}
