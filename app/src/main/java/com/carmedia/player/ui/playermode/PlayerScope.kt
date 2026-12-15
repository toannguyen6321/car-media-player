package com.carmedia.player.ui.playermode

/**
 * What the song list ("màn Danh sách") is scoped to: a tab and, inside Folders / Playlists /
 * Artists, the opened folder / playlist / artist. Search and the play snapshot stay inside it.
 * Saved in AppSettings.lastPlayerScope (car test 2026-12-15) so a restart keeps the scope.
 */
data class PlayerScope(
    val tab: PlayerTab = PlayerTab.ALL,
    val folderStorageId: Long? = null,
    val folderPath: String? = null,
    val playlistId: Long? = null,
    val artist: String? = null,
) {
    fun encode(): String = when {
        tab == PlayerTab.FOLDERS && folderStorageId != null && folderPath != null -> listOf(tab.name, folderStorageId, folderPath)
        tab == PlayerTab.PLAYLISTS && playlistId != null -> listOf(tab.name, playlistId)
        tab == PlayerTab.ARTISTS && artist != null -> listOf(tab.name, artist)
        else -> listOf(tab.name)
    }.joinToString(SEP)

    companion object {
        private const val SEP = "\n"

        /** Unknown / damaged values fall back to the parts that still make sense (at worst All). */
        fun decode(value: String?): PlayerScope {
            if (value.isNullOrEmpty()) return PlayerScope()
            val parts = value.split(SEP, limit = 3)
            val tab = PlayerTab.entries.firstOrNull { it.name == parts[0] } ?: return PlayerScope()
            return when (tab) {
                PlayerTab.FOLDERS -> {
                    val id = parts.getOrNull(1)?.toLongOrNull()
                    val path = parts.getOrNull(2)
                    if (id != null && path != null) PlayerScope(tab, folderStorageId = id, folderPath = path) else PlayerScope(tab)
                }
                PlayerTab.PLAYLISTS -> PlayerScope(tab, playlistId = parts.getOrNull(1)?.toLongOrNull())
                PlayerTab.ARTISTS -> PlayerScope(tab, artist = if (parts.size > 1) value.substringAfter(SEP) else null)
                else -> PlayerScope(tab)
            }
        }
    }
}
