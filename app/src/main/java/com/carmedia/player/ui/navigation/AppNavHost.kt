package com.carmedia.player.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.carmedia.player.R
import com.carmedia.player.ui.components.PlaceholderScreen
import com.carmedia.player.ui.diagnostics.DiagnosticsScreen
import com.carmedia.player.ui.library.TestLibraryScreen
import com.carmedia.player.ui.player.VideoTestScreen
import com.carmedia.player.ui.settings.SettingsScreen

@Composable
fun AppNavHost(nav: NavHostController) {
    NavHost(
        navController = nav,
        startDestination = RailDestination.HOME.route,
        // Car UI: instant switches (target <200ms), no decorative motion.
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
    ) {
        // P01-09: temporary Library / Video screens to accept Phase 01 (replaced in Phase 02–03).
        composable(RailDestination.LIBRARY.route) { TestLibraryScreen() }
        composable(RailDestination.VIDEO.route) { VideoTestScreen() }
        val placeholders = RailDestination.entries - setOf(RailDestination.SETTINGS, RailDestination.LIBRARY, RailDestination.VIDEO)
        placeholders.forEach { dest ->
            composable(dest.route) {
                PlaceholderScreen(stringResource(dest.label), dest.icon, dest.phase)
            }
        }
        composable(RailDestination.SETTINGS.route) {
            SettingsScreen(onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) })
        }
        composable(Routes.HISTORY) {
            PlaceholderScreen(stringResource(R.string.nav_history), Icons.Outlined.History, "04")
        }
        composable(Routes.DIAGNOSTICS) {
            DiagnosticsScreen(onBack = { nav.popBackStack() })
        }
    }
}
