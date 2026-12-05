package com.carmedia.player.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.UsbOff
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.playback.session.PlaybackStatus
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.StateAction
import com.carmedia.player.ui.components.StateView
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import kotlin.math.abs
import kotlin.math.sin

/** Navigation out of the player screens. */
data class PlayerNav(
    val back: () -> Unit,
    val openLibrary: () -> Unit,
    val openAudio: () -> Unit,
    val openVideo: () -> Unit,
)

/** Which pane is shown on a compact (1024×600) screen, where the side panel becomes a tab (P03-09). */
private enum class CompactPane { PLAYER, QUEUE, INFO }

/**
 * A1 Split: player card left (~64%), Queue/Info panel right. On compact screens the panel turns
 * into tabs above the player. [sideTab] lets the header's ⓘ jump to the Info tab.
 */
@Composable
private fun SplitLayout(
    ui: NowPlayingUi,
    vm: NowPlayingViewModel,
    playerIcon: ImageVector,
    player: @Composable (Modifier, (SideTab) -> Unit) -> Unit,
) {
    val compact = LocalConfiguration.current.screenWidthDp < Dimens.COMPACT_WIDTH_DP
    var sideTab by rememberSaveable { mutableStateOf(SideTab.QUEUE) }
    var pane by rememberSaveable { mutableStateOf(CompactPane.PLAYER) }
    if (compact) {
        CarPanel(Modifier.fillMaxSize(), padding = PaddingValues(Dimens.Gutter)) {
            SideTabs(
                selected = if (pane == CompactPane.INFO) SideTab.INFO else SideTab.QUEUE,
                onSelect = { pane = if (it == SideTab.INFO) CompactPane.INFO else CompactPane.QUEUE },
                extra = listOf(stringResource(R.string.player_tab_player) to playerIcon),
                extraSelected = if (pane == CompactPane.PLAYER) 0 else -1,
                onExtra = { pane = CompactPane.PLAYER },
            )
            Spacer(Modifier.height(12.dp))
            when (pane) {
                CompactPane.PLAYER -> player(Modifier.weight(1f)) { pane = if (it == SideTab.INFO) CompactPane.INFO else CompactPane.QUEUE }
                CompactPane.QUEUE -> QueuePane(ui, vm, Modifier.weight(1f))
                CompactPane.INFO -> InfoPane(ui, Modifier.weight(1f))
            }
        }
    } else {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
            CarPanel(Modifier.weight(0.64f).fillMaxHeight(), padding = PaddingValues(Dimens.Gutter)) {
                player(Modifier.weight(1f)) { sideTab = it }
            }
            CarPanel(Modifier.weight(0.36f).fillMaxHeight(), padding = PaddingValues(Dimens.Gutter)) {
                SidePanel(ui, vm, sideTab, { sideTab = it }, Modifier.weight(1f))
            }
        }
    }
}

/** Back · title · ♥ · ⓘ · speed (audio.png / Video.png header). */
@Composable
private fun PlayerHeader(ui: NowPlayingUi, vm: NowPlayingViewModel, onBack: () -> Unit, onInfo: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack)
        Spacer(Modifier.width(8.dp))
        Text(
            ui.media?.fileName ?: ui.title ?: "",
            style = MaterialTheme.typography.titleLarge,
            color = CarColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        CarIconButton(
            if (ui.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
            stringResource(if (ui.favorite) R.string.cd_unfavorite else R.string.cd_favorite),
            vm::toggleFavorite,
            tint = if (ui.favorite) CarColors.Favorite else CarColors.Text,
            enabled = ui.media != null,
        )
        CarIconButton(Icons.Outlined.Info, stringResource(R.string.player_tab_info), onInfo, enabled = ui.media != null)
        SpeedButton(ui.player.speed, vm::setSpeed, enabled = ui.player.hasMedia)
    }
}

/** Restoring / waiting for source / error line, or null when playback is normal (P03-08). */
@Composable
fun statusMessage(status: PlaybackStatus): Pair<String, Color>? = when (status) {
    PlaybackStatus.Idle -> null
    PlaybackStatus.Restoring -> stringResource(R.string.mini_restoring) to CarColors.TextSecondary
    is PlaybackStatus.WaitingForSource -> stringResource(
        if (status.timedOut) R.string.mini_waiting_source_long else R.string.mini_waiting_source,
    ) to CarColors.Warning
    is PlaybackStatus.Error -> (
        if (status.allFailed) stringResource(R.string.mini_error_all_failed) else stringResource(R.string.mini_error, status.message)
        ) to CarColors.Error
}

/** What the player card shows when there is no item of its own type to play. Null = play normally. */
@Composable
private fun emptyPlayer(ui: NowPlayingUi, want: MediaType, nav: PlayerNav): (@Composable () -> Unit)? {
    val status = ui.status
    return when {
        ui.queue.isEmpty() && status is PlaybackStatus.Restoring -> {
            { StateView(stringResource(R.string.mini_restoring), loading = true) }
        }
        ui.queue.isEmpty() -> {
            {
                StateView(
                    stringResource(R.string.player_nothing),
                    icon = if (want == MediaType.VIDEO) Icons.Outlined.Movie else Icons.Outlined.MusicNote,
                    detail = stringResource(R.string.mini_hint),
                    actions = listOf(StateAction(stringResource(R.string.player_open_library), nav.openLibrary, Icons.Outlined.LibraryMusic, primary = true)),
                )
            }
        }
        status is PlaybackStatus.WaitingForSource && !ui.player.hasMedia -> {
            {
                StateView(
                    statusMessage(status)!!.first,
                    icon = Icons.Outlined.UsbOff,
                    detail = status.title,
                    loading = !status.timedOut,
                )
            }
        }
        ui.current?.type != null && ui.current?.type != want -> {
            val other = ui.current?.type == MediaType.VIDEO
            {
                StateView(
                    stringResource(if (other) R.string.player_playing_video else R.string.player_playing_audio),
                    icon = Icons.Outlined.PlayCircleOutline,
                    detail = ui.title,
                    actions = listOf(
                        StateAction(
                            stringResource(if (other) R.string.player_open_video else R.string.player_open_audio),
                            if (other) nav.openVideo else nav.openAudio,
                            primary = true,
                        ),
                    ),
                )
            }
        }
        else -> null
    }
}

// ---------------------------------------------------------------------------------------------
// Audio (audio.png, P03-03)

@Composable
fun AudioPlayerScreen(nav: PlayerNav, vm: NowPlayingViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    SplitLayout(ui, vm, Icons.Outlined.MusicNote) { modifier, showTab ->
        Column(modifier) {
            PlayerHeader(ui, vm, nav.back) { showTab(SideTab.INFO) }
            val empty = emptyPlayer(ui, MediaType.AUDIO, nav)
            if (empty != null) {
                Box(Modifier.weight(1f)) { empty() }
                return@Column
            }
            Spacer(Modifier.height(12.dp))
            // P03-09: on short screens (1024×600) keep title/artist/format only — no spectrum.
            val short = LocalConfiguration.current.screenHeightDp < SHORT_HEIGHT_DP
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MediaArt(
                    ui.media?.contentUri ?: ui.current?.uri,
                    MediaType.AUDIO,
                    Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).clip(ArtShape),
                    iconSize = 96.dp,
                    version = ui.media?.fileSize ?: 0,
                )
                Spacer(Modifier.width(Dimens.GutterLarge))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    Text(
                        ui.title ?: "",
                        style = if (short) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        color = CarColors.Text,
                        maxLines = if (short) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        (ui.media?.artist ?: ui.player.artist ?: stringResource(R.string.lib_unknown))
                            .let { a -> if (short) listOfNotNull(a, ui.media?.let(::formatLine)).joinToString(" • ") else a },
                        style = if (short) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!short) {
                        Spacer(Modifier.height(12.dp))
                        ui.media?.let { m ->
                            m.album?.let { DetailLine(Icons.Outlined.Album, it) }
                            m.genre?.let { DetailLine(Icons.Outlined.Category, it) }
                            DetailLine(Icons.Outlined.MusicNote, formatLine(m))
                        }
                    }
                    statusMessage(ui.status)?.let { (text, color) ->
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (!short) {
                        Spacer(Modifier.height(12.dp))
                        Spectrum(ui.player.isPlaying, Modifier.fillMaxWidth().height(72.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SeekBar(ui.player, vm::seekTo, Modifier.fillMaxWidth(), timesBeside = true)
            TransportRow(ui.player, vm.actions, Modifier.fillMaxWidth(), playSize = if (short) 72.dp else 96.dp, iconSize = if (short) 40.dp else 48.dp)
        }
    }
}

private const val SHORT_HEIGHT_DP = 700

@Composable
private fun DetailLine(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = CarColors.TextSecondary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A2: decorative bars only — not a real visualizer (that would need RECORD_AUDIO). Frozen low
 * while paused. Uses one infinite transition (cheap).
 */
@Composable
private fun Spectrum(playing: Boolean, modifier: Modifier = Modifier) {
    val phase = if (playing) {
        val t = rememberInfiniteTransition(label = "spectrum")
        t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "phase").value
    } else {
        0f
    }
    val brush = Brush.horizontalGradient(listOf(CarColors.Primary, Color(0xFF8E5CF7)))
    Canvas(modifier) {
        val bars = 32
        val gap = 4.dp.toPx()
        val w = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val level = if (playing) {
                0.25f + 0.75f * abs(sin(phase * (1 + i % 3) + i * 0.7f) * sin(phase * 0.5f + i * 0.31f))
            } else {
                0.08f
            }
            val h = size.height * level
            drawRoundRect(brush, Offset(i * (w + gap), size.height - h), Size(w, h), CornerRadius(2.dp.toPx()))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Video (Video.png, P03-04)

@Composable
fun VideoPlayerScreen(nav: PlayerNav, vm: NowPlayingViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val host = LocalVideoSurface.current
    SplitLayout(ui, vm, Icons.Outlined.Movie) { modifier, showTab ->
        Column(modifier) {
            PlayerHeader(ui, vm, nav.back) { showTab(SideTab.INFO) }
            val empty = emptyPlayer(ui, MediaType.VIDEO, nav)
            if (empty != null) {
                Box(Modifier.weight(1f)) { empty() }
                return@Column
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f).fillMaxWidth().clip(ArtShape)) {
                VideoSlot(
                    SlotPriority.SPLIT,
                    ui.player.videoWidth,
                    ui.player.videoHeight,
                    Modifier.fillMaxSize(),
                    placeholder = {
                        Text(stringResource(R.string.player_in_fullscreen), color = CarColors.TextSecondary, style = MaterialTheme.typography.bodyLarge)
                    },
                )
                statusMessage(ui.status)?.let { (text, color) ->
                    Text(
                        text,
                        color = color,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.TopCenter).padding(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SeekBar(ui.player, vm::seekTo, Modifier.fillMaxWidth(), timesBeside = true)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CarIconButton(Icons.Outlined.Fullscreen, stringResource(R.string.cd_fullscreen), { host.fullscreen = true }, iconSize = 34.dp)
                CarIconButton(
                    if (host.scale == VideoScale.FIT) Icons.Outlined.AspectRatio else Icons.Outlined.CropFree,
                    stringResource(if (host.scale == VideoScale.FIT) R.string.cd_scale_fit else R.string.cd_scale_zoom),
                    { host.scale = if (host.scale == VideoScale.FIT) VideoScale.ZOOM else VideoScale.FIT },
                    iconSize = 30.dp,
                    tint = if (host.scale == VideoScale.ZOOM) CarColors.Active else CarColors.Text,
                )
                Spacer(Modifier.weight(1f))
                CarIconButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), vm.actions.previous, size = Dimens.TouchLarge, iconSize = 44.dp)
                Spacer(Modifier.width(16.dp))
                PlayPauseButton(ui.player, vm.actions.playPause, 80.dp)
                Spacer(Modifier.width(16.dp))
                CarIconButton(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), vm.actions.next, size = Dimens.TouchLarge, iconSize = 44.dp)
                Spacer(Modifier.weight(1f))
                RepeatButton(ui.player, vm.actions.repeat)
                ShuffleButton(ui.player, vm.actions.shuffle)
            }
        }
    }
}
