package com.carmedia.player.data.repository

import com.carmedia.player.core.model.MediaType
import com.carmedia.player.core.util.TextNormalizer

enum class LibraryTab { ALL, VIDEO, AUDIO, ALBUM, ARTIST }

enum class SortField { NAME, DATE_ADDED, DURATION, ARTIST, SIZE }

enum class TimeRange(val days: Int?) { ALL(null), DAYS_7(7), DAYS_30(30), DAYS_365(365) }

/** Drill-down inside the Album / Artist tab. [name] null = "Unknown". */
data class GroupSelection(val tab: LibraryTab, val name: String?)

/** Independent filters (docs/01 Library: "Bộ lọc độc lập, lưu trạng thái"). */
data class LibraryFilter(
    val tab: LibraryTab = LibraryTab.ALL,
    val storageId: Long? = null,
    val extension: String? = null,
    val timeRange: TimeRange = TimeRange.ALL,
    val search: String = "",
    val group: GroupSelection? = null,
)

data class LibrarySort(val field: SortField = SortField.NAME, val ascending: Boolean = true)

data class SqlQuery(val sql: String, val args: List<Any>)

/**
 * SQL for the library (P02-06). Only available media on available storages are listed
 * (unmounted USB = hidden, not deleted). Search matches every word of the normalized query
 * against search_text with escaped LIKE (docs/04 MVP). Every sort ends with the ID tie-break,
 * so a snapshot taken from the list is deterministic (T07).
 */
object LibraryQueries {
    private const val FROM = "FROM media_items m JOIN storage_devices s ON s.id = m.storage_id"

    fun rows(filter: LibraryFilter, sort: LibrarySort, now: Long): SqlQuery {
        val (where, args) = where(filter, now, includeType = true, includeGroup = true)
        val dir = if (sort.ascending) "ASC" else "DESC"
        val order = when (sort.field) {
            SortField.NAME -> "COALESCE(NULLIF(m.title, ''), m.file_name) COLLATE NOCASE $dir"
            SortField.DATE_ADDED -> "m.created_at $dir"
            SortField.DURATION -> "m.duration_ms IS NULL, m.duration_ms $dir"
            SortField.ARTIST -> "m.artist IS NULL, m.artist COLLATE NOCASE $dir, COALESCE(NULLIF(m.title, ''), m.file_name) COLLATE NOCASE ASC"
            SortField.SIZE -> "m.file_size $dir"
        }
        return SqlQuery(
            "SELECT m.id, m.storage_id, m.content_uri, m.file_name, m.media_type, m.extension, m.title, m.artist, m.album, " +
                "m.duration_ms, m.file_size, m.folder_path, m.created_at, m.width, m.height, 1 AS available $FROM WHERE $where ORDER BY $order, m.id ASC",
            args,
        )
    }

    /** Album / artist groups (audio only), Unknown last. */
    fun groups(tab: LibraryTab, filter: LibraryFilter, now: Long): SqlQuery {
        val column = groupColumn(tab)
        val (where, args) = where(filter.copy(tab = tab), now, includeType = true, includeGroup = false)
        return SqlQuery(
            "SELECT m.$column AS name, COUNT(*) AS count, NULL AS storage_id, MIN(m.id) AS sample_id $FROM WHERE $where " +
                "GROUP BY m.$column ORDER BY m.$column IS NULL, m.$column COLLATE NOCASE ASC",
            args,
        )
    }

    /** Counts for the All / Video / Audio tabs (current source/format/time/search applied). */
    fun typeCounts(filter: LibraryFilter, now: Long): SqlQuery {
        val (where, args) = where(filter.copy(tab = LibraryTab.ALL, group = null), now, includeType = false, includeGroup = false)
        return SqlQuery("SELECT m.media_type, COUNT(*) AS count $FROM WHERE $where GROUP BY m.media_type", args)
    }

    fun groupCount(tab: LibraryTab, filter: LibraryFilter, now: Long): SqlQuery {
        val column = groupColumn(tab)
        val (where, args) = where(filter.copy(tab = tab, group = null), now, includeType = true, includeGroup = false)
        // COUNT(DISTINCT) ignores NULL: add one for the Unknown group if present.
        return SqlQuery(
            "SELECT COUNT(DISTINCT m.$column) + COALESCE(MAX(CASE WHEN m.$column IS NULL THEN 1 ELSE 0 END), 0) $FROM WHERE $where",
            args,
        )
    }

    private fun groupColumn(tab: LibraryTab) = when (tab) {
        LibraryTab.ALBUM -> "album"
        LibraryTab.ARTIST -> "artist"
        else -> error("Not a group tab: $tab")
    }

    private fun where(filter: LibraryFilter, now: Long, includeType: Boolean, includeGroup: Boolean): Pair<String, List<Any>> {
        val clauses = mutableListOf("m.is_available = 1", "s.available = 1")
        val args = mutableListOf<Any>()
        if (includeType) {
            when (filter.tab) {
                LibraryTab.VIDEO -> clauses += "m.media_type = '${MediaType.VIDEO.name}'"
                // Albums and artists are audio concepts.
                LibraryTab.AUDIO, LibraryTab.ALBUM, LibraryTab.ARTIST -> clauses += "m.media_type = '${MediaType.AUDIO.name}'"
                LibraryTab.ALL -> Unit
            }
        }
        filter.storageId?.let { clauses += "m.storage_id = ?"; args += it }
        filter.extension?.let { clauses += "m.extension = ?"; args += it }
        filter.timeRange.days?.let { clauses += "m.created_at >= ?"; args += now - it * 86_400_000L }
        TextNormalizer.normalize(filter.search).split(' ').filter { it.isNotEmpty() }.forEach { word ->
            clauses += "m.search_text LIKE ? ESCAPE '\\'"
            args += "%" + TextNormalizer.escapeLike(word) + "%"
        }
        val group = filter.group
        if (includeGroup && group != null) {
            val column = groupColumn(group.tab)
            if (group.name == null) clauses += "m.$column IS NULL" else { clauses += "m.$column = ?"; args += group.name }
        }
        return clauses.joinToString(" AND ") to args
    }
}
