package com.carmedia.player.ui.driving

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.player.MediaArt
import com.carmedia.player.ui.player.NowPlayingViewModel
import com.carmedia.player.ui.player.PlayPauseButton
import com.carmedia.player.ui.player.RepeatButton
import com.carmedia.player.ui.player.ShuffleButton
import com.carmedia.player.ui.scaffold.Clock
import com.carmedia.player.ui.scaffold.subtitle
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/**
 * P05-02 (CAR-09, T23): the whole app while driving. Audio only (no video surface, no
 * gestures), large text and buttons, no search / file operations — only transport and
 * one-tap lists. Leaving is one button; nothing here changes the queue except a list tile.
 */
@Composable
fun DrivingScreen(nowPlaying: NowPlayingViewModel, vm: DrivingViewModel = hiltViewModel()) {
    val ui by nowPlaying.ui.collectAsStateWithLifecycle()
    val tiles by vm.tiles.collectAsStateWithLifecycle()
    val p = ui.player
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .padding(horizontal = Dimens.GutterLarge, vertical = Dimens.Gutter),
    ) {
        val short = maxHeight < 560.dp
        val big = if (short) 96.dp else 132.dp
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.DirectionsCar, null, tint = CarColors.Active, modifier = Modifier.size(36.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.driving_title), style = MaterialTheme.typography.headlineSmall, color = CarColors.Text, modifier = Modifier.weight(1f))
                Clock()
                Spacer(Modifier.width(24.dp))
                CarButton(stringResource(R.string.driving_exit), vm::exit, icon = Icons.Rounded.Close)
            }
            Spacer(Modifier.height(Dimens.Gutter))
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MediaArt(
                    ui.current?.uri,
                    ui.current?.type ?: MediaType.AUDIO,
                    Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(Dimens.Corner)),
                    iconSize = 96.dp,
                )
                Spacer(Modifier.width(Dimens.GutterLarge * 2))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(
                        ui.title ?: stringResource(R.string.mini_nothing_playing),
                        style = if (short) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Medium,
                        color = CarColors.Text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val (sub, subColor) = subtitle(ui)
                    Text(sub, style = MaterialTheme.typography.titleLarge, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(if (short) 12.dp else 24.dp))
                    // Read-only progress: seeking by drag is a fiddly gesture we keep out of Driving Mode.
                    val fraction = if (p.durationMs > 0) (p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = CarColors.Active,
                        trackColor = CarColors.Border,
                        drawStopIndicator = {},
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(formatDuration(p.positionMs, withHours = p.durationMs >= 3_600_000), style = MaterialTheme.typography.titleMedium, color = CarColors.TextSecondary, modifier = Modifier.weight(1f))
                        Text(formatDuration(p.durationMs), style = MaterialTheme.typography.titleMedium, color = CarColors.TextSecondary)
                    }
                    Spacer(Modifier.height(if (short) 8.dp else 20.dp))
                    val enabled = p.hasMedia
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShuffleButton(p, nowPlaying.actions.shuffle, iconSize = 44.dp, enabled = enabled)
                        CarIconButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), nowPlaying.actions.previous, size = big, iconSize = big * 0.6f, enabled = enabled)
                        PlayPauseButton(p, nowPlaying.actions.playPause, big + 16.dp, enabled, filled = true)
                        CarIconButton(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), nowPlaying.actions.next, size = big, iconSize = big * 0.6f, enabled = enabled)
                        RepeatButton(p, nowPlaying.actions.repeat, iconSize = 44.dp, enabled = enabled)
                    }
                }
            }
            Spacer(Modifier.height(Dimens.Gutter))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
                items(tiles, key = { it.playlistId ?: -1L }) { t -> Tile(t, short) { vm.play(t) } }
            }
        }
    }
}

@Composable
private fun Tile(t: DrivingTile, short: Boolean, onClick: () -> Unit) {
    val fav = t.playlistId == null
    Surface(
        shape = RoundedCornerShape(Dimens.Corner),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.Border),
        modifier = Modifier
            .size(width = if (short) 240.dp else 300.dp, height = if (short) 80.dp else 104.dp)
            .clip(RoundedCornerShape(Dimens.Corner))
            .clickable(role = Role.Button, enabled = t.count > 0, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(Dimens.CornerSmall))
                    .background(if (fav) CarColors.Favorite.copy(alpha = 0.18f) else CarColors.Primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (fav) Icons.Outlined.FavoriteBorder else Icons.AutoMirrored.Outlined.QueueMusic,
                    null,
                    tint = if (fav) CarColors.Favorite else CarColors.Active,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    t.name ?: stringResource(R.string.nav_favorites),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (t.count > 0) CarColors.Text else CarColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(pluralStringResource(R.plurals.lib_items, t.count, t.count), style = MaterialTheme.typography.bodyLarge, color = CarColors.TextSecondary)
            }
        }
    }
}
