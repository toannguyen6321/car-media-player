package com.carmedia.player.ui.components

import com.carmedia.player.core.util.TextNormalizer
import com.carmedia.player.data.database.dao.LibraryRow

/**
 * T07 for personal lists: the queue is the list as displayed, minus media whose source is not
 * connected (they would only be skipped as errors). Null when the tapped item itself is missing.
 */
fun playableSnapshot(rows: List<LibraryRow>, index: Int): Pair<List<Long>, Int>? {
    val tapped = rows.getOrNull(index) ?: return null
    if (!tapped.available) return null
    val playable = rows.filter { it.available }
    return playable.map { it.id } to playable.indexOf(tapped)
}

/** Every search word must appear in title / file name / artist / album (diacritics folded). */
fun matchesSearch(r: LibraryRow, query: String): Boolean {
    val words = TextNormalizer.normalize(query).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return true
    val text = TextNormalizer.searchText(r.title, r.fileName, r.artist, r.album)
    return words.all { it in text }
}
