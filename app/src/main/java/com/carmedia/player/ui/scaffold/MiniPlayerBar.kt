package com.carmedia.player.ui.scaffold

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.playback.queue.RepeatMode
import com.carmedia.player.playback.session.PlaybackStatus
import com.carmedia.player.playback.session.PlayerUiState
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.R
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/**
 * Global mini player (A1), bound to the playback service through [MiniPlayerViewModel] (P01-02).
 * Phase 03 adds live video in the thumbnail (Fit, PB-20), the queue sheet and expand.
 */
@Composable
fun MiniPlayerBar(
    compact: Boolean,
    modifier: Modifier = Modifier,
    viewModel: MiniPlayerViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val p = ui.player
    val enabled = ui.hasQueue
    Surface(
        modifier = modifier.fillMaxWidth().height(Dimens.MiniBarHeight),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.Border),
    ) {
        Row(
            Modifier.padding(horizontal = Dimens.GutterLarge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(Dimens.CornerSmall)).background(CarColors.SurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (p.isVideo) Icons.Outlined.Movie else Icons.Outlined.MusicNote,
                    null,
                    tint = CarColors.TextSecondary,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).widthIn(min = 120.dp)) {
                Text(
                    ui.title ?: stringResource(R.string.mini_nothing_playing),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = CarColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val (subtitle, subtitleColor) = subtitle(ui)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!compact) {
                    CarIconButton(
                        Icons.Outlined.Shuffle,
                        stringResource(R.string.cd_shuffle),
                        viewModel::toggleShuffle,
                        tint = if (p.shuffleEnabled) CarColors.Active else CarColors.Text,
                        enabled = enabled,
                    )
                }
                CarIconButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), viewModel::previous, iconSize = 40.dp, enabled = enabled)
                Box(
                    Modifier
                        .size(Dimens.TouchLarge)
                        .clip(CircleShape)
                        .background(CarColors.Background)
                        .border(2.dp, if (enabled) CarColors.Primary else CarColors.Border, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val playing = p.playWhenReady && p.hasMedia
                    CarIconButton(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
                        viewModel::playPause,
                        size = Dimens.TouchLarge,
                        iconSize = 44.dp,
                        tint = CarColors.Active,
                        enabled = enabled,
                    )
                }
                CarIconButton(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), viewModel::next, iconSize = 40.dp, enabled = enabled)
                if (!compact) {
                    CarIconButton(
                        if (p.repeatMode == RepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                        stringResource(
                            when (p.repeatMode) {
                                RepeatMode.OFF -> R.string.cd_repeat
                                RepeatMode.ALL -> R.string.cd_repeat_all
                                RepeatMode.ONE -> R.string.cd_repeat_one
                            },
                        ),
                        viewModel::cycleRepeat,
                        tint = if (p.repeatMode != RepeatMode.OFF) CarColors.Active else CarColors.Text,
                        enabled = enabled,
                    )
                }
            }
            if (!compact) {
                Spacer(Modifier.width(24.dp))
                SeekBar(p, onSeek = viewModel::seekTo, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.width(16.dp))
            CarIconButton(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.cd_queue), {}, enabled = false)
            CarIconButton(Icons.Outlined.Fullscreen, stringResource(R.string.cd_expand), {}, enabled = false)
        }
    }
}

@Composable
private fun subtitle(ui: MiniPlayerUi): Pair<String, Color> = when (val s = ui.status) {
    is PlaybackStatus.Restoring -> stringResource(R.string.mini_restoring) to CarColors.TextSecondary
    is PlaybackStatus.WaitingForSource -> stringResource(
        if (s.timedOut) R.string.mini_waiting_source_long else R.string.mini_waiting_source,
    ) to CarColors.Warning
    is PlaybackStatus.Error -> (
        if (s.allFailed) stringResource(R.string.mini_error_all_failed) else stringResource(R.string.mini_error, s.message)
        ) to CarColors.Error
    PlaybackStatus.Idle -> (ui.artist ?: if (ui.hasQueue) "" else stringResource(R.string.mini_hint)) to CarColors.TextSecondary
}

/** Draggable seek bar: the position only jumps when the finger is lifted. */
@OptIn(ExperimentalMaterial3Api::class) // custom thumb/track slots
@Composable
private fun SeekBar(p: PlayerUiState, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = p.durationMs
    val fraction = dragging ?: if (duration > 0) (p.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val seekLabel = stringResource(R.string.cd_seek)
    Column(modifier) {
        Slider(
            value = fraction,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { onSeek((it * duration).toLong()) }
                dragging = null
            },
            enabled = duration > 0,
            // Thin track + round thumb like the mockup (the default M3 track is too heavy).
            thumb = {
                Box(Modifier.size(18.dp).clip(CircleShape).background(if (duration > 0) CarColors.Active else CarColors.Border))
            },
            track = { state ->
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(CarColors.Border)) {
                    Box(Modifier.fillMaxWidth(state.value).height(4.dp).background(CarColors.Primary))
                }
            },
            modifier = Modifier.height(32.dp).semantics { contentDescription = seekLabel },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shown = if (dragging != null) (fraction * duration).toLong() else p.positionMs
            Text(formatDuration(shown), style = MaterialTheme.typography.labelSmall, color = CarColors.TextSecondary)
            Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall, color = CarColors.TextSecondary)
        }
    }
}
