package com.carmedia.player.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.carmedia.player.data.repository.LibraryTab
import com.carmedia.player.data.repository.SortField
import com.carmedia.player.data.repository.TimeRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ViewMode { GRID, LIST }

/** Library filters/sort/view, remembered between visits and restarts (ML, docs/01). Not the search text. */
data class LibraryPrefsState(
    val tab: LibraryTab = LibraryTab.ALL,
    val storageId: Long? = null,
    val extension: String? = null,
    val timeRange: TimeRange = TimeRange.ALL,
    val sortField: SortField = SortField.NAME,
    val ascending: Boolean = true,
    val viewMode: ViewMode = ViewMode.GRID,
)

@Singleton
class LibraryPrefs @Inject constructor(
    private val store: DataStore<Preferences>,
) {
    val state: Flow<LibraryPrefsState> = store.data.map { p ->
        val d = LibraryPrefsState()
        LibraryPrefsState(
            tab = enumOr(p[K.tab], d.tab),
            storageId = p[K.storage]?.takeIf { it > 0 },
            extension = p[K.extension]?.takeIf { it.isNotEmpty() },
            timeRange = enumOr(p[K.time], d.timeRange),
            sortField = enumOr(p[K.sort], d.sortField),
            ascending = p[K.asc] ?: d.ascending,
            viewMode = enumOr(p[K.view], d.viewMode),
        )
    }

    suspend fun update(transform: (LibraryPrefsState) -> LibraryPrefsState) {
        store.edit { p ->
            val cur = LibraryPrefsState(
                tab = enumOr(p[K.tab], LibraryTab.ALL),
                storageId = p[K.storage]?.takeIf { it > 0 },
                extension = p[K.extension]?.takeIf { it.isNotEmpty() },
                timeRange = enumOr(p[K.time], TimeRange.ALL),
                sortField = enumOr(p[K.sort], SortField.NAME),
                ascending = p[K.asc] ?: true,
                viewMode = enumOr(p[K.view], ViewMode.GRID),
            )
            val next = transform(cur)
            p[K.tab] = next.tab.name
            p[K.storage] = next.storageId ?: 0L
            p[K.extension] = next.extension ?: ""
            p[K.time] = next.timeRange.name
            p[K.sort] = next.sortField.name
            p[K.asc] = next.ascending
            p[K.view] = next.viewMode.name
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default

    private object K {
        val tab = stringPreferencesKey("lib_tab")
        val storage = longPreferencesKey("lib_storage")
        val extension = stringPreferencesKey("lib_extension")
        val time = stringPreferencesKey("lib_time")
        val sort = stringPreferencesKey("lib_sort")
        val asc = booleanPreferencesKey("lib_asc")
        val view = stringPreferencesKey("lib_view")
    }
}
