package com.carmedia.player.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.carmedia.player.ui.components.PlaceholderScreen
import com.carmedia.player.ui.diagnostics.DiagnosticsScreen
import com.carmedia.player.ui.favorites.FavoritesScreen
import com.carmedia.player.ui.files.FileManagerScreen
import com.carmedia.player.ui.folder.FolderScreen
import com.carmedia.player.ui.history.HistoryScreen
import com.carmedia.player.ui.playlist.PlaylistsScreen
import com.carmedia.player.ui.library.LibraryScreen
import com.carmedia.player.ui.home.HomeNav
import com.carmedia.player.ui.home.HomeScreen
import com.carmedia.player.ui.player.AudioPlayerScreen
import com.carmedia.player.ui.player.PlayerNav
import com.carmedia.player.ui.player.VideoPlayerScreen
import com.carmedia.player.ui.scaffold.navigateToRail
import com.carmedia.player.ui.settings.SettingsScreen
import com.carmedia.player.ui.settings.SettingsSection
import com.carmedia.player.ui.stats.StatsScreen

@Composable
fun AppNavHost(nav: NavHostController) {
    NavHost(
        navController = nav,
        startDestination = RailDestination.HOME.route,
        // Car UI: instant switches (target <200ms), no decorative motion.
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
    ) {
        composable(RailDestination.LIBRARY.route) {
            LibraryScreen(onOpenStorageSettings = { nav.navigate(Routes.STORAGE_SETTINGS) })
        }
        val playerNav = PlayerNav(
            back = { if (!nav.popBackStack()) nav.navigateToRail(RailDestination.HOME) },
            openLibrary = { nav.navigateToRail(RailDestination.LIBRARY) },
            openAudio = { nav.navigateToRail(RailDestination.AUDIO) },
            openVideo = { nav.navigateToRail(RailDestination.VIDEO) },
        )
        composable(RailDestination.HOME.route) {
            HomeScreen(
                HomeNav(
                    openLibrary = { nav.navigateToRail(RailDestination.LIBRARY) },
                    openFavorites = { nav.navigateToRail(RailDestination.FAVORITES) },
                    openPlaylists = { nav.navigateToRail(RailDestination.PLAYLISTS) },
                    openHistory = { nav.navigate(Routes.HISTORY) },
                    openStats = { nav.navigate(Routes.STATS) },
                ),
            )
        }
        composable(RailDestination.AUDIO.route) { AudioPlayerScreen(playerNav) }
        composable(RailDestination.VIDEO.route) { VideoPlayerScreen(playerNav) }
        composable(RailDestination.FAVORITES.route) { FavoritesScreen() }
        composable(RailDestination.PLAYLISTS.route) { PlaylistsScreen() }
        composable(RailDestination.FOLDERS.route) { FolderScreen() }
        composable(RailDestination.FILES.route) { FileManagerScreen(onOpenStorageSettings = { nav.navigate(Routes.STORAGE_SETTINGS) }) }
        val built = setOf(
            RailDestination.SETTINGS, RailDestination.LIBRARY, RailDestination.HOME, RailDestination.AUDIO, RailDestination.VIDEO,
            RailDestination.FAVORITES, RailDestination.PLAYLISTS, RailDestination.FOLDERS, RailDestination.FILES,
        )
        val placeholders = RailDestination.entries - built
        placeholders.forEach { dest ->
            composable(dest.route) {
                PlaceholderScreen(stringResource(dest.label), dest.icon, dest.phase)
            }
        }
        composable(RailDestination.SETTINGS.route) {
            SettingsScreen(onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) })
        }
        composable(Routes.STORAGE_SETTINGS) {
            SettingsScreen(onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) }, initialSection = SettingsSection.STORAGE)
        }
        composable(Routes.HISTORY) {
            HistoryScreen(onBack = { if (!nav.popBackStack()) nav.navigateToRail(RailDestination.HOME) })
        }
        composable(Routes.STATS) {
            StatsScreen(onBack = { if (!nav.popBackStack()) nav.navigateToRail(RailDestination.HOME) })
        }
        composable(Routes.DIAGNOSTICS) {
            DiagnosticsScreen(onBack = { nav.popBackStack() })
        }
    }
}
