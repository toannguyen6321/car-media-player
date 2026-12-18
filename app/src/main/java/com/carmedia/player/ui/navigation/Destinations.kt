package com.carmedia.player.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.carmedia.player.R

/** Navigation rail entries in mockup order (decision D4). [phase] = when the real screen lands. */
enum class RailDestination(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
    val phase: String,
) {
    HOME("home", R.string.nav_home, Icons.Outlined.Home, "03"),
    LIBRARY("library", R.string.nav_library, Icons.Outlined.LibraryMusic, "03"),
    VIDEO("video", R.string.nav_video, Icons.Outlined.Movie, "03"),
    AUDIO("audio", R.string.nav_audio, Icons.Outlined.MusicNote, "03"),
    FAVORITES("favorites", R.string.nav_favorites, Icons.Outlined.FavoriteBorder, "04"),
    PLAYLISTS("playlists", R.string.nav_playlists, Icons.AutoMirrored.Outlined.QueueMusic, "04"),
    FOLDERS("folders", R.string.nav_folders, Icons.Outlined.Folder, "04"),
    FILES("files", R.string.nav_files, Icons.Outlined.FolderCopy, "04"),
    SETTINGS("settings", R.string.nav_settings, Icons.Outlined.Settings, "06"),
    ;

    companion object {
        /** Rail items above the divider; Settings sits alone at the bottom like the mockups. */
        val main = entries.filter { it != SETTINGS }
        fun fromRoute(route: String?) = entries.firstOrNull { it.route == route }
    }
}

/** Screens reachable from inside other screens, not from the rail. */
object Routes {
    const val HISTORY = "history"
    /** Play counts, to find and delete what is rarely played (2026-12-18); Home tile. */
    const val STATS = "stats"
    const val DIAGNOSTICS = "diagnostics"
    const val STORAGE_SETTINGS = "settings/storage"
}
