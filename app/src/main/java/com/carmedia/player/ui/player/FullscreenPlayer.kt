package com.carmedia.player.ui.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.carmedia.player.ui.components.WithHint
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import com.carmedia.player.ui.components.LocalAppSettings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.playback.session.PlaybackStatus
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val HIDE_AFTER_MS = 5_000L
private const val SEEK_STEP_MS = 10_000L

/**
 * Full-screen player for video AND audio (P03-05, reworked 2026-12-11 for player mode). Nothing
 * else is on screen. Tap = overlay: title/artist on top; seek bar, transport, Fit/Zoom, speed and
 * "back to the list" at the bottom; hides 5s after the last touch while playing. A track change
 * while the overlay is hidden shows only the title on top for 5s. The video surface moves here
 * without touching the player (T10); Fit by default, Fit ↔ Zoom only (PB-20).
 * Gestures (UI 02): double tap left/right = −/+10s, vertical drag left = window brightness (A4),
 * right = device volume (same path as the volume keys, with the system's volume panel).
 * System bars (2026-12-12 car test): a swipe from the top/bottom edge shows the bars for real
 * (non-sticky immersive), so the window shrinks and the controls move clear of them; they are
 * hidden again when the controls hide. A 24h clock stays in the top-right corner.
 */
@Composable
fun FullscreenPlayer(vm: NowPlayingViewModel = hiltViewModel()) {
    val host = LocalVideoSurface.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val p = ui.player
    val context = LocalContext.current
    val view = LocalView.current
    var controls by remember { mutableStateOf(false) }
    var interaction by remember { mutableIntStateOf(0) }
    var gesture by remember { mutableStateOf<GestureHint?>(null) }
    // Title banner: on open and on every track change while the controls are hidden.
    var banner by remember { mutableStateOf(true) }
    var bannerKey by remember { mutableIntStateOf(0) }
    var lastEntry by remember { mutableStateOf(ui.currentEntryId) }
    val isVideo = p.isVideo || (!p.hasMedia && ui.current?.type == MediaType.VIDEO)

    BackHandler { host.fullscreen = false }

    // Immersive while shown. BEHAVIOR_DEFAULT (not transient): an edge swipe really shows the bars,
    // the window is resized and our controls move out from under them instead of being covered.
    val barsController = remember {
        (context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    DisposableEffect(Unit) {
        barsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        barsController?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { barsController?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    // Bars shown by a swipe = the window got smaller than the largest size seen.
    var fullSize by remember { mutableStateOf(IntSize.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val barsShown = boxSize != IntSize.Zero && (boxSize.width < fullSize.width || boxSize.height < fullSize.height)
    // The bars are still up for a moment when the player opens: don't count that as a swipe.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1_000)
        settled = true
    }
    LaunchedEffect(barsShown, settled) {
        if (barsShown && settled) {
            controls = true
            interaction++
        }
    }
    LaunchedEffect(controls) {
        if (!controls) barsController?.hide(WindowInsetsCompat.Type.systemBars())
    }
    // Nothing left to play (queue cleared): back to the list.
    LaunchedEffect(p.connected, ui.queue.isEmpty(), ui.status) {
        if (p.connected && ui.queue.isEmpty() && ui.status == PlaybackStatus.Idle) {
            delay(1_000)
            host.fullscreen = false
        }
    }
    LaunchedEffect(ui.currentEntryId) {
        if (ui.currentEntryId != null && ui.currentEntryId != lastEntry) {
            lastEntry = ui.currentEntryId
            banner = true
            bannerKey++
        }
    }
    LaunchedEffect(banner, bannerKey) {
        if (banner) {
            delay(HIDE_AFTER_MS)
            banner = false
        }
    }
    // Auto-hide 5s after the last touch while playing.
    LaunchedEffect(controls, interaction, p.isPlaying) {
        if (controls && p.isPlaying) {
            delay(HIDE_AFTER_MS)
            controls = false
        }
    }
    LaunchedEffect(gesture) {
        if (gesture != null) {
            delay(900)
            gesture = null
        }
    }

    // docs/02: video gestures can be turned off (Settings › Phát media); tap for controls stays.
    val gestures = LocalAppSettings.current.gesturesEnabled
    val title = ui.media?.title?.takeIf { it.isNotBlank() } ?: ui.title ?: ui.media?.fileName ?: ""
    val subtitle = listOfNotNull(ui.media?.artist, ui.media?.album).filter { it.isNotBlank() }.joinToString(" • ")
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged {
                boxSize = it
                fullSize = IntSize(maxOf(fullSize.width, it.width), maxOf(fullSize.height, it.height))
            }
            .pointerInput(gestures) {
                detectTapGestures(
                    onTap = { controls = !controls; banner = false; interaction++ },
                    onDoubleTap = if (!gestures) null else { pos ->
                        val forward = pos.x > size.width / 2
                        vm.seekBy(if (forward) SEEK_STEP_MS else -SEEK_STEP_MS)
                        gesture = GestureHint(if (forward) Icons.Outlined.FastForward else Icons.Outlined.FastRewind, "10s")
                    },
                )
            }
            .pointerInput(gestures) {
                if (!gestures) return@pointerInput
                var left = true
                detectVerticalDragGestures(
                    onDragStart = { left = it.x < size.width / 2; volumeAccumulator[0] = 0f },
                    onVerticalDrag = { change, dy ->
                        change.consume()
                        val delta = -dy / size.height
                        gesture = if (left) adjustBrightness(context, delta) else adjustVolume(context, delta)
                    },
                )
            },
    ) {
        if (isVideo) {
            VideoSlot(SlotPriority.FULLSCREEN, p.videoWidth, p.videoHeight, Modifier.fillMaxSize())
        } else {
            AudioArtwork(ui, title, subtitle, Modifier.fillMaxSize())
        }

        gesture?.let { g ->
            Row(
                Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(Dimens.Corner))
                    .background(Color(0xAA000000))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(g.icon, null, tint = Color.White, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Text(g.text, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
        }

        // Title only (track change / just opened), no buttons.
        AnimatedVisibility(banner && !controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            TitleBar(title, subtitle)
        }
        // Always-on 24h clock, top right (the status bar is hidden here).
        FullscreenClock(Modifier.align(Alignment.TopEnd).padding(horizontal = Dimens.GutterLarge, vertical = 20.dp))

        AnimatedVisibility(controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                TitleBar(title, subtitle)
                // Bottom: seek + transport + back to the list.
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                        .padding(horizontal = Dimens.GutterLarge, vertical = 12.dp),
                ) {
                    SeekBar(p, { vm.seekTo(it); interaction++ }, Modifier.fillMaxWidth(), timesBeside = true, timeColor = Color.White)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CarButton(
                            stringResource(R.string.fs_back_to_list),
                            { host.fullscreen = false },
                            icon = Icons.AutoMirrored.Outlined.QueueMusic,
                        )
                        Spacer(Modifier.width(24.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            ShuffleButton(p, { vm.actions.shuffle(); interaction++ }, iconSize = 40.dp, tint = Color.White)
                            RepeatButton(p, { vm.actions.repeat(); interaction++ }, iconSize = 40.dp, tint = Color.White)
                            FavoriteButton(ui.favorite, { vm.toggleFavorite(); interaction++ }, iconSize = 40.dp, enabled = ui.media != null, tint = Color.White)
                        }
                        Spacer(Modifier.weight(1f))
                        PreviousButton({ vm.actions.previous(); interaction++ }, iconSize = 60.dp, tint = Color.White)
                        Spacer(Modifier.width(48.dp))
                        PlayPauseButton(p, { vm.actions.playPause(); interaction++ }, Dimens.TouchLarge, iconSize = 60.dp, tint = Color.White)
                        Spacer(Modifier.width(48.dp))
                        NextButton({ vm.actions.next(); interaction++ }, iconSize = 60.dp, tint = Color.White)
                        Spacer(Modifier.weight(1f))
                        if (isVideo) {
                            // PB-20 Fit ↔ Zoom. Labelled + hint: on a 16:9 video both look the same,
                            // so the icon alone looked like it did nothing (2026-12-12 car test).
                            WithHint(stringResource(if (host.scale == VideoScale.FIT) R.string.cd_scale_fit else R.string.cd_scale_zoom)) { hint ->
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(Dimens.CornerSmall))
                                        .clickable {
                                            host.scale = if (host.scale == VideoScale.FIT) VideoScale.ZOOM else VideoScale.FIT
                                            interaction++
                                            hint()
                                        }
                                        .heightIn(min = Dimens.TouchMin)
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val zoom = host.scale == VideoScale.ZOOM
                                    val tint = if (zoom) CarColors.Active else Color.White
                                    Icon(if (zoom) Icons.Outlined.CropFree else Icons.Outlined.AspectRatio, null, tint = tint, modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(if (zoom) R.string.scale_zoom else R.string.scale_fit), color = tint, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        SpeedButton(p.speed, { vm.setSpeed(it); interaction++ }, tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenClock(modifier: Modifier) {
    val now by produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(1_000L - System.currentTimeMillis() % 1_000L)
        }
    }
    Text(
        now.format(CLOCK_24H),
        modifier = modifier,
        color = Color.White,
        style = MaterialTheme.typography.headlineSmall.copy(shadow = Shadow(Color.Black, Offset(0f, 2f), 6f)),
    )
}

private val CLOCK_24H = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun TitleBar(title: String, subtitle: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
            // End padding leaves room for the clock.
            .padding(start = Dimens.GutterLarge * 2, end = 160.dp, top = 20.dp, bottom = 20.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotEmpty()) {
            Text(subtitle, style = MaterialTheme.typography.titleMedium, color = Color(0xCCFFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Audio in full screen: large cover art (or placeholder) and the title, nothing to press. */
@Composable
private fun AudioArtwork(ui: NowPlayingUi, title: String, subtitle: String, modifier: Modifier) {
    Box(modifier.background(CarColors.Background), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 96.dp)) {
            MediaArt(
                ui.current?.uri,
                MediaType.AUDIO,
                Modifier.size(380.dp).clip(RoundedCornerShape(Dimens.Corner)),
                iconSize = 140.dp,
            )
            Spacer(Modifier.width(56.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(title, style = MaterialTheme.typography.displaySmall, color = CarColors.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) {
                    Spacer(Modifier.size(12.dp))
                    Text(subtitle, style = MaterialTheme.typography.headlineSmall, color = CarColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private data class GestureHint(val icon: ImageVector, val text: String)

/** A4: brightness of this window only; the system setting is never changed. */
private fun adjustBrightness(context: Context, delta: Float): GestureHint? {
    val window = (context as? Activity)?.window ?: return null
    val attrs = window.attributes
    val current = attrs.screenBrightness.takeIf { it >= 0f } ?: 0.5f
    val next = (current + delta).coerceIn(0.02f, 1f)
    attrs.screenBrightness = next
    window.attributes = attrs
    return GestureHint(Icons.Outlined.BrightnessMedium, "${(next * 100).roundToInt()}%")
}

/**
 * Device volume (D1: no in-app volume of its own): the system's music stream, with the system's
 * own volume panel shown (FLAG_SHOW_UI) like the volume keys do. The target is computed here and
 * set directly: going through adjustSuggestedStreamVolume (async, via the media session) dropped
 * or reordered steps during a drag. Half the screen height = the whole range.
 */
private val volumeAccumulator = FloatArray(1)

private fun adjustVolume(context: Context, delta: Float): GestureHint? {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    volumeAccumulator[0] += delta * max * 2
    val steps = volumeAccumulator[0].toInt()
    if (steps != 0) {
        volumeAccumulator[0] -= steps
        val target = (am.getStreamVolume(AudioManager.STREAM_MUSIC) + steps).coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
    }
    val now = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    return GestureHint(Icons.AutoMirrored.Outlined.VolumeUp, "${now * 100 / max}%")
}
