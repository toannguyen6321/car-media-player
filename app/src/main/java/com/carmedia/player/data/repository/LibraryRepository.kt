package com.carmedia.player.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.GroupRow
import com.carmedia.player.data.database.dao.LibraryDao
import com.carmedia.player.data.database.dao.LibraryRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class LibraryCounts(val all: Int = 0, val video: Int = 0, val audio: Int = 0, val albums: Int = 0, val artists: Int = 0)

/** P02-06: filtered/sorted/grouped library, observed so scans update the screen live. */
@Singleton
class LibraryRepository @Inject constructor(
    private val dao: LibraryDao,
) {
    fun items(filter: LibraryFilter, sort: LibrarySort): Flow<List<LibraryRow>> =
        dao.observeRows(LibraryQueries.rows(filter, sort, System.currentTimeMillis()).toRoom())

    fun groups(tab: LibraryTab, filter: LibraryFilter): Flow<List<GroupRow>> =
        dao.observeGroups(LibraryQueries.groups(tab, filter, System.currentTimeMillis()).toRoom())

    fun counts(filter: LibraryFilter): Flow<LibraryCounts> {
        val now = System.currentTimeMillis()
        return combine(
            dao.observeTypeCounts(LibraryQueries.typeCounts(filter, now).toRoom()),
            dao.observeCount(LibraryQueries.groupCount(LibraryTab.ALBUM, filter, now).toRoom()),
            dao.observeCount(LibraryQueries.groupCount(LibraryTab.ARTIST, filter, now).toRoom()),
        ) { types, albums, artists ->
            val by = types.associate { it.mediaType to it.count }
            val video = by[MediaType.VIDEO] ?: 0
            val audio = by[MediaType.AUDIO] ?: 0
            LibraryCounts(all = video + audio, video = video, audio = audio, albums = albums, artists = artists)
        }
    }

    fun totalAvailable(): Flow<Int> = counts(LibraryFilter()).map { it.all }

    private fun SqlQuery.toRoom() = SimpleSQLiteQuery(sql, args.toTypedArray())
}
