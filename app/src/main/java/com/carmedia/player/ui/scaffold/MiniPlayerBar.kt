package com.carmedia.player.ui.scaffold

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.player.LocalVideoSurface
import com.carmedia.player.ui.components.LocalAppSettings
import com.carmedia.player.ui.player.MediaArt
import com.carmedia.player.ui.player.NowPlayingUi
import com.carmedia.player.ui.player.NowPlayingViewModel
import com.carmedia.player.ui.player.PlayPauseButton
import com.carmedia.player.ui.player.FavoriteButton
import com.carmedia.player.ui.player.NextButton
import com.carmedia.player.ui.player.PreviousButton
import com.carmedia.player.ui.player.RepeatButton
import com.carmedia.player.ui.player.SeekBar
import com.carmedia.player.ui.player.ShuffleButton
import com.carmedia.player.ui.player.SlotPriority
import com.carmedia.player.ui.player.VideoSlot
import com.carmedia.player.ui.player.statusMessage
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/**
 * Global mini player (A1, P03-06). The thumbnail is the live video (lowest-priority slot, Fit)
 * while a video plays and no bigger video slot is on screen; otherwise the artwork.
 * [onExpand] opens the Audio/Video player, [onQueue] the same with its queue panel.
 */
@Composable
fun MiniPlayerBar(
    compact: Boolean,
    vm: NowPlayingViewModel,
    onExpand: () -> Unit,
    onQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val p = ui.player
    val enabled = ui.queue.isNotEmpty()
    val host = LocalVideoSurface.current
    val isVideo = p.isVideo || ui.current?.type == MediaType.VIDEO
    Surface(
        modifier = modifier.fillMaxWidth().height(Dimens.MiniBarHeight),
        color = CarColors.Bar,
        contentColor = CarColors.Text,
        border = BorderStroke(1.dp, CarColors.Border),
    ) {
        Row(Modifier.padding(horizontal = Dimens.GutterLarge), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).widthIn(min = 160.dp).clip(RoundedCornerShape(Dimens.CornerSmall)).clickable(enabled = enabled, onClick = onExpand),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val thumb = Modifier.size(width = if (isVideo) 114.dp else 64.dp, height = 64.dp).clip(RoundedCornerShape(Dimens.CornerSmall))
                // docs/02 "live mini": the setting can swap the live video for its thumbnail.
                if (isVideo && p.hasMedia && LocalAppSettings.current.liveMiniVideo) {
                    VideoSlot(SlotPriority.MINI, p.videoWidth, p.videoHeight, thumb) {
                        MediaArt(ui.current?.uri, MediaType.VIDEO, Modifier.fillMaxSize(), iconSize = 32.dp)
                    }
                } else {
                    MediaArt(ui.current?.uri, ui.current?.type ?: MediaType.AUDIO, thumb, iconSize = 32.dp)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        ui.title ?: stringResource(R.string.mini_nothing_playing),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = CarColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val (subtitle, color) = subtitle(ui)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // 2026-12-13 car test: every button (favorite, shuffle, repeat, queue, full screen) is as
            // big as Play/Previous/Next — the small ones were hard to hit while driving.
            val btn = Dimens.TouchLarge
            val icon = Dimens.MiniBarIcon
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 8.dp)) {
                FavoriteButton(ui.favorite, vm::toggleFavorite, iconSize = icon, enabled = enabled && ui.media != null, size = btn)
                if (!compact) ShuffleButton(p, vm.actions.shuffle, iconSize = icon, enabled = enabled, size = btn)
                PreviousButton(vm.actions.previous, size = btn, iconSize = icon, enabled = enabled)
                PlayPauseButton(p, vm.actions.playPause, btn, enabled, iconSize = icon)
                NextButton(vm.actions.next, size = btn, iconSize = icon, enabled = enabled)
                if (!compact) RepeatButton(p, vm.actions.repeat, iconSize = icon, enabled = enabled, size = btn)
            }
            if (!compact) {
                Spacer(Modifier.width(24.dp))
                SeekBar(p, vm::seekTo, Modifier.weight(1f))
            }
            Spacer(Modifier.width(8.dp))
            CarIconButton(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.cd_queue), onQueue, size = Dimens.TouchLarge, iconSize = Dimens.MiniBarIcon, enabled = enabled)
            if (isVideo && p.hasMedia) {
                CarIconButton(Icons.Outlined.Fullscreen, stringResource(R.string.cd_fullscreen), { host.fullscreen = true }, size = Dimens.TouchLarge, iconSize = Dimens.MiniBarIcon)
            } else {
                // OpenInFull draws smaller than the others inside its box: a bit less icon size looks equal.
                CarIconButton(Icons.Outlined.OpenInFull, stringResource(R.string.cd_expand), onExpand, size = Dimens.TouchLarge, iconSize = Dimens.MiniBarIcon - 8.dp, enabled = enabled)
            }
        }
    }
}

@Composable
internal fun subtitle(ui: NowPlayingUi): Pair<String, Color> =
    statusMessage(ui.status)
        ?: ((ui.player.artist ?: ui.current?.subtitle ?: if (ui.queue.isNotEmpty()) "" else stringResource(R.string.mini_hint)) to CarColors.TextSecondary)
