package com.carmedia.player.ui.stats

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.ChipButton
import com.carmedia.player.ui.components.ConfirmDialog
import com.carmedia.player.ui.components.MediaActionsDialogs
import com.carmedia.player.ui.components.MediaList
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.components.TabButton
import com.carmedia.player.ui.components.TableCheckbox
import com.carmedia.player.ui.components.rememberMediaActions
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/**
 * Thống kê (2026-12-18), opened from the Home tile: play count per media (a play = ≥30s or to the end, from play_history),
 * least played first, to find and delete what is never listened to. Tapping a row selects it;
 * playing goes through the ⋮ menu.
 */
@Composable
fun StatsScreen(onBack: () -> Unit, vm: StatsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val deleting by vm.deleting.collectAsStateWithLifecycle()
    val question by vm.question.collectAsStateWithLifecycle()
    val actions = rememberMediaActions()
    val favorites by actions.vm.favoriteIds.collectAsStateWithLifecycle()
    MediaActionsDialogs(actions)
    val context = LocalContext.current

    question?.let { q ->
        val what = pluralStringResource(R.plurals.files_n_files, q.files, q.files) + " (" + Formatter.formatShortFileSize(context, q.bytes) + ")"
        val text = buildString {
            append(stringResource(R.string.files_delete_text, what))
            if (q.favorites > 0 || q.playlists > 0) append("\n\n").append(stringResource(R.string.files_delete_refs, q.favorites, q.playlists))
        }
        ConfirmDialog(
            title = stringResource(R.string.files_delete_title),
            text = text,
            confirm = stringResource(R.string.files_delete_confirm),
            destructive = true,
            onConfirm = vm::confirmDelete,
            onDismiss = { vm.question.value = null },
        )
    }

    val f = ui.filter
    val play = { i: Int -> if (!vm.play(i)) actions.vm.toastUnavailable() }
    val stats = ui.rows.associateBy { it.media.id }
    val now = System.currentTimeMillis()
    val never = stringResource(R.string.stats_never_played)

    CarPanel(Modifier.fillMaxSize(), padding = PaddingValues(horizontal = Dimens.GutterLarge, vertical = Dimens.Gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.BarChart, null, tint = CarColors.Text, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(14.dp))
            Text(stringResource(R.string.nav_stats), style = MaterialTheme.typography.headlineMedium, color = CarColors.Text)
            Spacer(Modifier.width(16.dp))
            if (!ui.loading) {
                val neverCount = ui.rows.count { it.plays == 0 }
                Text(
                    pluralStringResource(R.plurals.stats_count, ui.rows.size, ui.rows.size) +
                        " • " + pluralStringResource(R.plurals.stats_never_count, neverCount, neverCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (selected.isNotEmpty()) {
                CarButton(stringResource(R.string.stats_clear_selection), vm::clearSelection, icon = Icons.Outlined.RemoveDone, enabled = !deleting)
                Spacer(Modifier.width(12.dp))
                CarButton(
                    stringResource(R.string.stats_delete_n, selected.size),
                    vm::askDelete,
                    icon = Icons.Outlined.DeleteOutline,
                    primary = true,
                    enabled = !deleting,
                )
            } else {
                CarButton(stringResource(R.string.stats_select_all), vm::selectAll, icon = Icons.Outlined.DoneAll, enabled = ui.rows.isNotEmpty() && !deleting)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabButton(stringResource(R.string.lib_tab_all), Icons.Outlined.LibraryMusic, f.type == null, { vm.setFilter(f.copy(type = null)) })
            TabButton(stringResource(R.string.lib_tab_audio), Icons.Outlined.MusicNote, f.type == MediaType.AUDIO, { vm.setFilter(f.copy(type = MediaType.AUDIO)) })
            TabButton(stringResource(R.string.lib_tab_video), Icons.Outlined.Movie, f.type == MediaType.VIDEO, { vm.setFilter(f.copy(type = MediaType.VIDEO)) })
            Spacer(Modifier.width(4.dp))
            ChipButton(stringResource(R.string.stats_least), !f.mostPlayed, { vm.setFilter(f.copy(mostPlayed = false)) }, icon = Icons.Outlined.TrendingDown)
            ChipButton(stringResource(R.string.stats_most), f.mostPlayed, { vm.setFilter(f.copy(mostPlayed = true)) }, icon = Icons.Outlined.TrendingUp)
            Spacer(Modifier.width(4.dp))
            ChipButton(stringResource(R.string.stats_never), f.neverOnly, { vm.setFilter(f.copy(neverOnly = !f.neverOnly)) }, icon = Icons.Outlined.VisibilityOff)
            ChipButton(
                stringResource(R.string.stats_hide_new, StatsViewModel.NEW_DAYS.toInt()),
                f.hideNew,
                { vm.setFilter(f.copy(hideNew = !f.hideNew)) },
                icon = Icons.Outlined.Schedule,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.stats_note), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
        if (deleting) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = CarColors.Primary)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxSize()) {
            when {
                ui.loading -> Unit
                ui.rows.isEmpty() -> StateView(stringResource(R.string.stats_empty), icon = Icons.Outlined.BarChart, detail = stringResource(R.string.stats_empty_detail))
                // New list per filter: with stable keys LazyColumn would follow the old first row
                // after a re-sort instead of showing the top.
                else -> key(f) { MediaList(
                    rows = ui.rows.map { it.media },
                    onPlay = { i -> if (!deleting) vm.toggle(ui.rows[i].media.id) },
                    menu = { i: Int, r: LibraryRow -> actions.menu(r, play = { play(i) }, favorites = favorites) },
                    favorites = favorites,
                    highlight = { it.id in selected },
                    leading = { _, r -> TableCheckbox(r.id in selected, { vm.toggle(r.id) }, enabled = !deleting) },
                    trailingText = { r ->
                        val s = stats.getValue(r.id)
                        val last = s.lastPlayed
                        if (s.plays == 0 || last == null) {
                            never
                        } else {
                            pluralStringResource(R.plurals.history_plays, s.plays, s.plays) + " • " +
                                DateUtils.getRelativeTimeSpanString(last, now, DateUtils.MINUTE_IN_MILLIS)
                        }
                    },
                ) }
            }
        }
    }
}
