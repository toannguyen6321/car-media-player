package com.carmedia.player.ui.history

import android.text.format.DateUtils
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.ConfirmDialog
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaList
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.TabButton
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

@Composable
fun HistoryScreen(onBack: () -> Unit, vm: HistoryViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val actions = rememberMediaActions()
    val favorites by actions.vm.favoriteIds.collectAsStateWithLifecycle()
    MediaActionsDialogs(actions)
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.history_clear),
            text = stringResource(R.string.history_clear_confirm),
            confirm = stringResource(R.string.history_clear),
            destructive = true,
            onConfirm = { vm.clear(); confirmClear = false },
            onDismiss = { confirmClear = false },
        )
    }
    val play = { i: Int -> if (!vm.play(i)) actions.vm.toastUnavailable() }
    val plays = ui.rows.associate { it.media.id to it }
    val now = System.currentTimeMillis()
    val justNow = stringResource(R.string.home_just_now)

    CarPanel(Modifier.fillMaxSize(), padding = PaddingValues(horizontal = Dimens.GutterLarge, vertical = Dimens.Gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.History, null, tint = CarColors.Text, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(14.dp))
            Text(stringResource(R.string.nav_history), style = MaterialTheme.typography.headlineMedium, color = CarColors.Text, modifier = Modifier.weight(1f))
            CarButton(stringResource(R.string.history_clear), { confirmClear = true }, icon = Icons.Outlined.DeleteOutline, enabled = ui.rows.isNotEmpty())
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TabButton(stringResource(R.string.history_recent), Icons.Outlined.Schedule, !ui.byPlays, { vm.setByPlays(false) })
            TabButton(stringResource(R.string.history_most_played), Icons.Outlined.TrendingUp, ui.byPlays, { vm.setByPlays(true) })
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxSize()) {
            when {
                ui.loading -> Unit
                ui.rows.isEmpty() -> StateView(stringResource(R.string.history_empty), icon = Icons.Outlined.History, detail = stringResource(R.string.history_empty_detail))
                else -> MediaList(
                    rows = ui.rows.map { it.media },
                    onPlay = play,
                    menu = { i: Int, r: LibraryRow -> actions.menu(r, play = { play(i) }, favorites = favorites) },
                    favorites = favorites,
                    trailingText = { r ->
                        val h = plays.getValue(r.id)
                        if (ui.byPlays) {
                            pluralStringResource(R.plurals.history_plays, h.plays, h.plays)
                        } else if (now - h.lastPlayed < DateUtils.MINUTE_IN_MILLIS) {
                            justNow
                        } else {
                            DateUtils.getRelativeTimeSpanString(h.lastPlayed, now, DateUtils.MINUTE_IN_MILLIS).toString()
                        }
                    },
                )
            }
        }
    }
}
