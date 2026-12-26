package com.carmedia.player.ui.playermode

import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.database.dao.MediaPlays
import com.carmedia.player.data.settings.PlayerListSort

/**
 * Orders the player-mode song list (2026-12-26, user request). The input is already A→Z (the
 * source query order); every other order is a stable sort on top of it, so ties (e.g. everything
 * the first scan added at once, or songs never played) stay A→Z.
 */
object PlayerListSorter {
    /** Tabs whose list follows the chosen order; Favorites (newest first) and Playlists (user order) keep theirs. */
    fun appliesTo(tab: PlayerTab) = tab != PlayerTab.FAVORITES && tab != PlayerTab.PLAYLISTS

    /** True when [sort] needs the play counts. */
    fun needsPlays(sort: PlayerListSort) = sort == PlayerListSort.MOST_PLAYED || sort == PlayerListSort.RECENTLY_PLAYED

    fun sort(rows: List<LibraryRow>, sort: PlayerListSort, plays: Map<Long, MediaPlays> = emptyMap()): List<LibraryRow> = when (sort) {
        PlayerListSort.NAME -> rows
        PlayerListSort.ADDED_NEWEST -> rows.sortedByDescending { it.createdAt }
        PlayerListSort.ADDED_OLDEST -> rows.sortedBy { it.createdAt }
        // Most played first; equal counts: the one played last first. Never played go last.
        PlayerListSort.MOST_PLAYED -> rows.sortedWith(
            compareByDescending<LibraryRow> { plays[it.id]?.plays ?: 0 }.thenByDescending { plays[it.id]?.lastPlayed ?: 0L },
        )
        PlayerListSort.RECENTLY_PLAYED -> rows.sortedByDescending { plays[it.id]?.lastPlayed ?: 0L }
        // Unknown duration (not read yet) goes last.
        PlayerListSort.SHORTEST -> rows.sortedBy { it.durationMs?.takeIf { d -> d > 0 } ?: Long.MAX_VALUE }
        PlayerListSort.LONGEST -> rows.sortedByDescending { it.durationMs?.takeIf { d -> d > 0 } ?: Long.MIN_VALUE }
    }
}
