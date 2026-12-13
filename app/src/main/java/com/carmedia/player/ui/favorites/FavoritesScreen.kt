package com.carmedia.player.ui.favorites

import com.carmedia.player.ui.keyboard.LocalCarKeyboard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.settings.ViewMode
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaGrid
import com.carmedia.player.ui.components.MediaList
import com.carmedia.player.ui.components.SearchField
import com.carmedia.player.ui.components.Segmented
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.TabButton
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/** P04-01 Favorites (design_UI/yeu_thich.png). */
@Composable
fun FavoritesScreen(vm: FavoritesViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val actions = rememberMediaActions()
    val favorites by actions.vm.favoriteIds.collectAsStateWithLifecycle()
    MediaActionsDialogs(actions)
    val keyboard = LocalCarKeyboard.current
    val play = { index: Int ->
        keyboard?.close()
        if (!vm.play(index)) actions.vm.toastUnavailable()
    }
    val menu = @Composable { index: Int, r: LibraryRow -> actions.menu(r, play = { play(index) }, favorites = favorites) }

    CarPanel(Modifier.fillMaxSize(), padding = PaddingValues(horizontal = Dimens.GutterLarge, vertical = Dimens.Gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FavoriteBorder, null, tint = CarColors.Text, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.nav_favorites), style = MaterialTheme.typography.headlineMedium, color = CarColors.Text)
                Text(
                    pluralStringResource(R.plurals.fav_summary, ui.all.size, ui.all.size, ui.audioCount, ui.videoCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SearchField(ui.search, vm::setSearch, stringResource(R.string.fav_search_hint), Modifier.widthIn(max = 420.dp).weight(1f))
            Spacer(Modifier.width(16.dp))
            Segmented(
                listOf(
                    Triple(Icons.Outlined.GridView, ui.viewMode == ViewMode.GRID) { vm.setViewMode(ViewMode.GRID) },
                    Triple(Icons.AutoMirrored.Outlined.ViewList, ui.viewMode == ViewMode.LIST) { vm.setViewMode(ViewMode.LIST) },
                ),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TabButton("${stringResource(R.string.lib_tab_all)} (${ui.all.size})", Icons.Outlined.GridView, ui.tab == TypeTab.ALL, { vm.setTab(TypeTab.ALL) })
            TabButton("${stringResource(R.string.lib_tab_audio)} (${ui.audioCount})", Icons.Outlined.MusicNote, ui.tab == TypeTab.AUDIO, { vm.setTab(TypeTab.AUDIO) })
            TabButton("${stringResource(R.string.lib_tab_video)} (${ui.videoCount})", Icons.Outlined.Movie, ui.tab == TypeTab.VIDEO, { vm.setTab(TypeTab.VIDEO) })
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxSize()) {
            key(ui.tab, ui.search, ui.viewMode) {
                when {
                    ui.loading -> Unit
                    ui.all.isEmpty() -> StateView(stringResource(R.string.fav_empty), icon = Icons.Outlined.FavoriteBorder, detail = stringResource(R.string.fav_empty_detail))
                    ui.rows.isEmpty() -> StateView(stringResource(R.string.lib_empty_filtered))
                    ui.viewMode == ViewMode.GRID -> MediaGrid(ui.rows, play, menu, favorites)
                    else -> MediaList(ui.rows, play, menu, favorites)
                }
            }
        }
    }
}
