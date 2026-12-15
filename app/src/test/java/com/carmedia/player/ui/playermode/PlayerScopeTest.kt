package com.carmedia.player.ui.playermode

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerScopeTest {
    private fun roundTrip(s: PlayerScope) = assertEquals(s, PlayerScope.decode(s.encode()))

    @Test fun tabsRoundTrip() = PlayerTab.entries.forEach { roundTrip(PlayerScope(it)) }

    @Test fun openedFolderPlaylistArtistRoundTrip() {
        roundTrip(PlayerScope(PlayerTab.FOLDERS, folderStorageId = 3, folderPath = "Music/Nhạc trẻ"))
        roundTrip(PlayerScope(PlayerTab.FOLDERS, folderStorageId = 3, folderPath = "")) // volume root
        roundTrip(PlayerScope(PlayerTab.PLAYLISTS, playlistId = 42))
        roundTrip(PlayerScope(PlayerTab.ARTISTS, artist = "Sơn Tùng M-TP"))
        roundTrip(PlayerScope(PlayerTab.ARTISTS, artist = PlayerModeViewModel.UNKNOWN_ARTIST))
    }

    @Test fun openedItemOfAnotherTabIsDropped() {
        assertEquals("VIDEO", PlayerScope(PlayerTab.VIDEO, playlistId = 1).encode())
    }

    @Test fun damagedValuesFallBack() {
        assertEquals(PlayerScope(), PlayerScope.decode(null))
        assertEquals(PlayerScope(), PlayerScope.decode("NOPE\n1"))
        assertEquals(PlayerScope(PlayerTab.FOLDERS), PlayerScope.decode("FOLDERS\nx\nMusic"))
        assertEquals(PlayerScope(PlayerTab.PLAYLISTS), PlayerScope.decode("PLAYLISTS"))
    }
}
