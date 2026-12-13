package com.carmedia.player.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.metadata.MediaThumb
import com.carmedia.player.playback.queue.RepeatMode
import com.carmedia.player.playback.session.PlayerUiState
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.WithHint
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import java.util.Locale

/** Draggable seek bar: the position only jumps when the finger is lifted. */
@OptIn(ExperimentalMaterial3Api::class) // custom thumb/track slots
@Composable
fun SeekBar(
    p: PlayerUiState,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    timesBeside: Boolean = false,
    timeColor: Color = CarColors.TextSecondary,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = p.durationMs
    val fraction = dragging ?: if (duration > 0) (p.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val seekLabel = stringResource(R.string.cd_seek)
    val shown = if (dragging != null) (fraction * duration).toLong() else p.positionMs
    val slider = @Composable { m: Modifier ->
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
                Box(Modifier.size(20.dp).clip(CircleShape).background(if (duration > 0) CarColors.Active else CarColors.Border))
            },
            track = { state ->
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(CarColors.Border)) {
                    Box(Modifier.fillMaxWidth(state.value).height(4.dp).background(CarColors.Primary))
                }
            },
            modifier = m.height(40.dp).semantics { contentDescription = seekLabel },
        )
    }
    if (timesBeside) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(formatDuration(shown, withHours = duration >= 3_600_000), style = MaterialTheme.typography.labelLarge, color = timeColor)
            slider(Modifier.weight(1f))
            Text(formatDuration(duration), style = MaterialTheme.typography.labelLarge, color = timeColor)
        }
    } else {
        Column(modifier) {
            slider(Modifier)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(shown, withHours = duration >= 3_600_000), style = MaterialTheme.typography.labelSmall, color = timeColor)
                Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall, color = timeColor)
            }
        }
    }
}

/** Callbacks shared by every transport row (mini, split, fullscreen). */
data class TransportActions(
    val playPause: () -> Unit,
    val previous: () -> Unit,
    val next: () -> Unit,
    val shuffle: () -> Unit,
    val repeat: () -> Unit,
)

/**
 * Play/Pause. Default (2026-12-12 car test): icon only, same size/colour as Previous/Next — pass
 * the same [size]/[iconSize] as those. [filled] keeps the primary-coloured square (Driving Mode).
 */
@Composable
fun PlayPauseButton(
    p: PlayerUiState,
    onClick: () -> Unit,
    size: Dp,
    enabled: Boolean = true,
    iconSize: Dp = size * 0.6f,
    tint: Color = CarColors.Text,
    filled: Boolean = false,
) {
    val playing = p.playWhenReady && p.hasMedia
    WithHint(stringResource(if (playing) R.string.hint_playing else R.string.hint_paused)) { hint ->
        val button = @Composable {
            CarIconButton(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
                { onClick(); hint() },
                size = size,
                iconSize = iconSize,
                tint = if (filled) CarColors.OnPrimary else tint,
                enabled = enabled,
            )
        }
        if (!filled) {
            button()
        } else {
            val shape = RoundedCornerShape(size * 0.28f)
            Box(
                Modifier.size(size).clip(shape).background(if (enabled) CarColors.Primary else CarColors.Border),
                contentAlignment = Alignment.Center,
            ) { button() }
        }
    }
}

@Composable
fun ShuffleButton(p: PlayerUiState, onClick: () -> Unit, iconSize: Dp = 30.dp, enabled: Boolean = true, tint: Color = CarColors.Text, size: Dp = Dimens.TouchMin) =
    WithHint(stringResource(if (p.shuffleEnabled) R.string.hint_shuffle_on else R.string.hint_shuffle_off)) { hint ->
        CarIconButton(
            Icons.Outlined.Shuffle,
            stringResource(R.string.cd_shuffle),
            { onClick(); hint() },
            size = size,
            iconSize = iconSize,
            tint = if (p.shuffleEnabled) CarColors.Active else tint,
            enabled = enabled,
        )
    }

@Composable
fun RepeatButton(p: PlayerUiState, onClick: () -> Unit, iconSize: Dp = 30.dp, enabled: Boolean = true, tint: Color = CarColors.Text, size: Dp = Dimens.TouchMin) =
    WithHint(
        stringResource(
            when (p.repeatMode) {
                RepeatMode.OFF -> R.string.hint_repeat_off
                RepeatMode.ALL -> R.string.hint_repeat_all
                RepeatMode.ONE -> R.string.hint_repeat_one
            },
        ),
    ) { hint ->
        CarIconButton(
            if (p.repeatMode == RepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
            stringResource(
                when (p.repeatMode) {
                    RepeatMode.OFF -> R.string.cd_repeat
                    RepeatMode.ALL -> R.string.cd_repeat_all
                    RepeatMode.ONE -> R.string.cd_repeat_one
                },
            ),
            { onClick(); hint() },
            size = size,
            iconSize = iconSize,
            tint = if (p.repeatMode != RepeatMode.OFF) CarColors.Active else tint,
            enabled = enabled,
        )
    }

@Composable
fun PreviousButton(onClick: () -> Unit, size: Dp = Dimens.TouchLarge, iconSize: Dp = 40.dp, enabled: Boolean = true, tint: Color = CarColors.Text) =
    WithHint(stringResource(R.string.cd_previous)) { hint ->
        CarIconButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), { onClick(); hint() }, size = size, iconSize = iconSize, tint = tint, enabled = enabled)
    }

@Composable
fun NextButton(onClick: () -> Unit, size: Dp = Dimens.TouchLarge, iconSize: Dp = 40.dp, enabled: Boolean = true, tint: Color = CarColors.Text) =
    WithHint(stringResource(R.string.cd_next)) { hint ->
        CarIconButton(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), { onClick(); hint() }, size = size, iconSize = iconSize, tint = tint, enabled = enabled)
    }

/** Heart: shows whether the current item is a favorite; tap toggles it. */
@Composable
fun FavoriteButton(favorite: Boolean, onClick: () -> Unit, iconSize: Dp = 30.dp, enabled: Boolean = true, tint: Color = CarColors.Text, size: Dp = Dimens.TouchMin) =
    WithHint(stringResource(if (favorite) R.string.hint_favorite_on else R.string.hint_favorite_off)) { hint ->
        CarIconButton(
            if (favorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
            stringResource(if (favorite) R.string.cd_unfavorite else R.string.cd_favorite),
            { onClick(); hint() },
            size = size,
            iconSize = iconSize,
            tint = if (favorite) CarColors.Favorite else tint,
            enabled = enabled,
        )
    }

/** Shuffle · Previous · Play/Pause · Next · Repeat, evenly spread (audio.png). */
@Composable
fun TransportRow(
    p: PlayerUiState,
    actions: TransportActions,
    modifier: Modifier = Modifier,
    iconSize: Dp = 40.dp,
    enabled: Boolean = true,
) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        ShuffleButton(p, actions.shuffle, iconSize = iconSize * 0.85f, enabled = enabled)
        PreviousButton(actions.previous, iconSize = iconSize, enabled = enabled)
        PlayPauseButton(p, actions.playPause, Dimens.TouchLarge, enabled, iconSize = iconSize)
        NextButton(actions.next, iconSize = iconSize, enabled = enabled)
        RepeatButton(p, actions.repeat, iconSize = iconSize * 0.85f, enabled = enabled)
    }
}

/** Album art / video frame thumbnail with an icon placeholder. */
@Composable
fun MediaArt(uri: String?, type: MediaType?, modifier: Modifier = Modifier, iconSize: Dp = 40.dp, version: Long = 0) {
    val isVideo = type == MediaType.VIDEO
    Box(modifier.background(CarColors.SurfaceHigh), contentAlignment = Alignment.Center) {
        val placeholder = @Composable {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(if (isVideo) Icons.Outlined.Movie else Icons.Outlined.MusicNote, null, tint = CarColors.TextSecondary, modifier = Modifier.size(iconSize))
            }
        }
        if (uri == null || type == null) {
            placeholder()
        } else {
            SubcomposeAsyncImage(
                model = MediaThumb(uri, type, version),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { placeholder() },
                error = { placeholder() },
            )
        }
    }
}

val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

fun formatSpeed(speed: Float): String = String.format(Locale.ROOT, "%sx", if (speed % 1f == 0f) speed.toInt().toString() else speed.toString())

/** PB-15 playback speed menu. */
@Composable
fun SpeedButton(
    current: Float,
    onSelect: (Float) -> Unit,
    tint: Color = CarColors.Text,
    enabled: Boolean = true,
    size: Dp = Dimens.TouchMin,
    iconSize: Dp = 30.dp,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        CarIconButton(
            Icons.Outlined.Speed,
            stringResource(R.string.cd_speed, formatSpeed(current)),
            { open = true },
            size = size,
            iconSize = iconSize,
            tint = if (current != 1f) CarColors.Active else tint,
            enabled = enabled,
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CarColors.SurfaceHigh) {
            SPEEDS.forEach { s ->
                DropdownMenuItem(
                    text = {
                        Text(
                            formatSpeed(s),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (s == current) CarColors.Active else CarColors.Text,
                        )
                    },
                    onClick = { open = false; onSelect(s) },
                    modifier = Modifier.heightIn(min = Dimens.TouchMin),
                )
            }
        }
    }
}

val ArtShape = RoundedCornerShape(Dimens.CornerSmall)
