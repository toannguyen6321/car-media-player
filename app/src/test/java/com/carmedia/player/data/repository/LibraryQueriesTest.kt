package com.carmedia.player.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** P02-06: filters are independent, search is normalized + escaped, every sort has the ID tie-break (T07). */
class LibraryQueriesTest {
    private val now = 1_000_000_000_000L

    @Test
    fun defaultListsOnlyAvailableMediaOnAvailableStorage() {
        val q = LibraryQueries.rows(LibraryFilter(), LibrarySort(), now)
        assertTrue(q.sql.contains("m.is_available = 1"))
        assertTrue(q.sql.contains("s.available = 1"))
        assertTrue(q.args.isEmpty())
        assertTrue(q.sql.trimEnd().endsWith("m.id ASC"))
    }

    @Test
    fun everySortEndsWithIdTieBreak() {
        SortField.entries.forEach { f ->
            listOf(true, false).forEach { asc ->
                val sql = LibraryQueries.rows(LibraryFilter(), LibrarySort(f, asc), now).sql
                assertTrue("$f $asc", sql.trimEnd().endsWith(", m.id ASC"))
            }
        }
    }

    @Test
    fun filtersCombine() {
        val f = LibraryFilter(tab = LibraryTab.VIDEO, storageId = 3, extension = "mp4", timeRange = TimeRange.DAYS_7)
        val q = LibraryQueries.rows(f, LibrarySort(), now)
        assertTrue(q.sql.contains("m.media_type = 'VIDEO'"))
        assertEquals(listOf<Any>(3L, "mp4", now - 7 * 86_400_000L), q.args)
    }

    @Test
    fun searchIsNormalizedPerWordAndEscaped() {
        val q = LibraryQueries.rows(LibraryFilter(search = "  Đường  100%_x "), LibrarySort(), now)
        assertEquals(listOf<Any>("%duong%", """%100\%\_x%"""), q.args)
        assertEquals(2, Regex("""search_text LIKE \? ESCAPE""").findAll(q.sql).count())
    }

    @Test
    fun albumTabIsAudioOnlyAndGroupDrillDown() {
        val groups = LibraryQueries.groups(LibraryTab.ALBUM, LibraryFilter(tab = LibraryTab.ALBUM), now)
        assertTrue(groups.sql.contains("GROUP BY m.album"))
        assertTrue(groups.sql.contains("m.media_type = 'AUDIO'"))

        val named = LibraryQueries.rows(LibraryFilter(tab = LibraryTab.ALBUM, group = GroupSelection(LibraryTab.ALBUM, "Best")), LibrarySort(), now)
        assertTrue(named.sql.contains("m.album = ?"))
        assertEquals(listOf<Any>("Best"), named.args)

        val unknown = LibraryQueries.rows(LibraryFilter(tab = LibraryTab.ARTIST, group = GroupSelection(LibraryTab.ARTIST, null)), LibrarySort(), now)
        assertTrue(unknown.sql.contains("m.artist IS NULL"))
    }

    @Test
    fun typeCountsIgnoreTabButKeepOtherFilters() {
        val q = LibraryQueries.typeCounts(LibraryFilter(tab = LibraryTab.VIDEO, storageId = 9), now)
        assertFalse(q.sql.contains("media_type = 'VIDEO'"))
        assertEquals(listOf<Any>(9L), q.args)
    }
}
