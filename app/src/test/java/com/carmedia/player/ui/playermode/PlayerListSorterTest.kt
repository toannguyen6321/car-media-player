package com.carmedia.player.ui.playermode

import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.database.dao.MediaPlays
import com.carmedia.player.data.settings.PlayerListSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerListSorterTest {
    private fun row(id: Long, created: Long, duration: Long? = 1000) = LibraryRow(
        id = id, storageId = 1, contentUri = "u$id", fileName = "f$id.mp3", mediaType = MediaType.AUDIO, extension = "mp3",
        title = "t$id", artist = null, album = null, durationMs = duration, fileSize = 1, folderPath = "", createdAt = created,
        width = null, height = null, available = true,
    )

    // Input order = A→Z from the query: 1, 2, 3, 4.
    private val rows = listOf(row(1, 100, 300), row(2, 200, null), row(3, 100, 100), row(4, 300, 200))
    private fun ids(list: List<LibraryRow>) = list.map { it.id }

    @Test fun nameKeepsQueryOrder() = assertEquals(listOf(1L, 2, 3, 4), ids(PlayerListSorter.sort(rows, PlayerListSort.NAME)))

    @Test fun addedTimeBothWaysTiesStayAToZ() {
        assertEquals(listOf(4L, 2, 1, 3), ids(PlayerListSorter.sort(rows, PlayerListSort.ADDED_NEWEST)))
        assertEquals(listOf(1L, 3, 2, 4), ids(PlayerListSorter.sort(rows, PlayerListSort.ADDED_OLDEST)))
    }

    @Test fun durationBothWaysUnknownLast() {
        assertEquals(listOf(3L, 4, 1, 2), ids(PlayerListSorter.sort(rows, PlayerListSort.SHORTEST)))
        assertEquals(listOf(1L, 4, 3, 2), ids(PlayerListSorter.sort(rows, PlayerListSort.LONGEST)))
    }

    @Test fun playsOrders() {
        val plays = listOf(MediaPlays(3, 5, 10), MediaPlays(2, 5, 50), MediaPlays(4, 1, 90)).associateBy { it.mediaId }
        // Equal counts: last played first; never played last, A→Z.
        assertEquals(listOf(2L, 3, 4, 1), ids(PlayerListSorter.sort(rows, PlayerListSort.MOST_PLAYED, plays)))
        assertEquals(listOf(4L, 2, 3, 1), ids(PlayerListSorter.sort(rows, PlayerListSort.RECENTLY_PLAYED, plays)))
    }

    @Test fun favoritesAndPlaylistsKeepTheirOrder() {
        assertFalse(PlayerListSorter.appliesTo(PlayerTab.FAVORITES))
        assertFalse(PlayerListSorter.appliesTo(PlayerTab.PLAYLISTS))
        assertTrue(PlayerListSorter.appliesTo(PlayerTab.FOLDERS))
        assertTrue(PlayerListSorter.appliesTo(PlayerTab.ARTISTS))
    }
}
