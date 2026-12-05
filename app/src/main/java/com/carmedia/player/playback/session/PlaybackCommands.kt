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

    const val ARG_MEDIA_IDS = "media_ids"
    const val ARG_START_INDEX = "start_index"
    const val ARG_ENTRY_ID = "entry_id"

    val playSnapshot = SessionCommand(PLAY_SNAPSHOT, Bundle.EMPTY)
    val playEntry = SessionCommand(PLAY_ENTRY, Bundle.EMPTY)

    fun snapshotArgs(mediaIds: LongArray, startIndex: Int) = Bundle().apply {
        putLongArray(ARG_MEDIA_IDS, mediaIds)
        putInt(ARG_START_INDEX, startIndex)
    }

    fun entryArgs(entryId: Long) = Bundle().apply { putLong(ARG_ENTRY_ID, entryId) }
}
