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
import com.carmedia.player.R
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/**
 * Global mini player (A1). Phase 00 renders the idle state only; Phase 01 binds it to
 * PlaybackStateHolder and Phase 03 adds live video in the thumbnail (Fit, PB-20).
 */
@Composable
fun MiniPlayerBar(compact: Boolean, modifier: Modifier = Modifier) {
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
                Icon(Icons.Outlined.MusicNote, null, tint = CarColors.TextSecondary, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).widthIn(min = 120.dp)) {
                Text(
                    stringResource(R.string.mini_nothing_playing),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = CarColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.mini_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!compact) CarIconButton(Icons.Outlined.Shuffle, stringResource(R.string.cd_shuffle), {}, enabled = false)
                CarIconButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), {}, iconSize = 40.dp, enabled = false)
                Box(
                    Modifier
                        .size(Dimens.TouchLarge)
                        .clip(CircleShape)
                        .background(CarColors.Background),
                    contentAlignment = Alignment.Center,
                ) {
                    CarIconButton(
                        Icons.Rounded.PlayArrow,
                        stringResource(R.string.cd_play),
                        {},
                        size = Dimens.TouchLarge,
                        iconSize = 44.dp,
                        tint = CarColors.Active,
                        enabled = false,
                    )
                }
                CarIconButton(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), {}, iconSize = 40.dp, enabled = false)
                if (!compact) CarIconButton(Icons.Outlined.Repeat, stringResource(R.string.cd_repeat), {}, enabled = false)
            }
            if (!compact) {
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f)) {
                    // Seek track placeholder; the real draggable seek bar arrives with Phase 01.
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(CarColors.Border))
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("00:00", style = MaterialTheme.typography.labelSmall, color = CarColors.TextSecondary)
                        Text("00:00", style = MaterialTheme.typography.labelSmall, color = CarColors.TextSecondary)
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            CarIconButton(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.cd_queue), {}, enabled = false)
            CarIconButton(Icons.Outlined.Fullscreen, stringResource(R.string.cd_expand), {}, enabled = false)
        }
    }
}
