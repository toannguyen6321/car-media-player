package com.carmedia.player.ui.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.FullscreenExit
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
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val HIDE_AFTER_MS = 5_000L
private const val SEEK_STEP_MS = 10_000L

/**
 * P03-05 fullscreen video above the whole scaffold. The surface moves here from Split/Mini
 * without touching the player (T10). Fit by default, Fit ↔ Zoom only (PB-20).
 * Gestures (UI 02): tap = show/hide controls, double tap left/right = −/+10s, vertical drag on the
 * left = brightness of this window only (A4), on the right = media volume.
 */
@Composable
fun FullscreenVideo(vm: NowPlayingViewModel = hiltViewModel()) {
    val host = LocalVideoSurface.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val p = ui.player
    val context = LocalContext.current
    val view = LocalView.current
    var controls by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var gesture by remember { mutableStateOf<GestureHint?>(null) }

    BackHandler { host.fullscreen = false }

    // Immersive while shown.
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, view) }
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { insets?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    // The video is gone (queue ended / switched to audio): leave fullscreen.
    LaunchedEffect(p.hasMedia, p.isVideo) {
        if (p.hasMedia && !p.isVideo) host.fullscreen = false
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

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controls = !controls; interaction++ },
                    onDoubleTap = { pos ->
                        val forward = pos.x > size.width / 2
                        vm.seekBy(if (forward) SEEK_STEP_MS else -SEEK_STEP_MS)
                        gesture = GestureHint(if (forward) Icons.Outlined.FastForward else Icons.Outlined.FastRewind, "10s")
                    },
                )
            }
            .pointerInput(Unit) {
                var left = true
                detectVerticalDragGestures(
                    onDragStart = { left = it.x < size.width / 2 },
                    onVerticalDrag = { change, dy ->
                        change.consume()
                        val delta = -dy / size.height
                        gesture = if (left) adjustBrightness(context, delta) else adjustVolume(context, delta)
                    },
                )
            },
    ) {
        VideoSlot(SlotPriority.FULLSCREEN, p.videoWidth, p.videoHeight, Modifier.fillMaxSize())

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

        AnimatedVisibility(controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                // Top: exit · title · Fit/Zoom · speed
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                        .padding(horizontal = Dimens.GutterLarge, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CarIconButton(Icons.Outlined.FullscreenExit, stringResource(R.string.cd_exit_fullscreen), { host.fullscreen = false }, iconSize = 36.dp, tint = Color.White)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        ui.media?.fileName ?: ui.title ?: "",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    CarIconButton(
                        if (host.scale == VideoScale.FIT) Icons.Outlined.AspectRatio else Icons.Outlined.CropFree,
                        stringResource(if (host.scale == VideoScale.FIT) R.string.cd_scale_fit else R.string.cd_scale_zoom),
                        { host.scale = if (host.scale == VideoScale.FIT) VideoScale.ZOOM else VideoScale.FIT; interaction++ },
                        tint = if (host.scale == VideoScale.ZOOM) CarColors.Active else Color.White,
                    )
                    SpeedButton(p.speed, { vm.setSpeed(it); interaction++ }, tint = Color.White)
                }
                // Bottom: seek + transport
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                        .padding(horizontal = Dimens.GutterLarge, vertical = 12.dp),
                ) {
                    SeekBar(p, { vm.seekTo(it); interaction++ }, Modifier.fillMaxWidth(), timesBeside = true, timeColor = Color.White)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ShuffleButton(p, { vm.actions.shuffle(); interaction++ })
                        RepeatButton(p, { vm.actions.repeat(); interaction++ })
                        Spacer(Modifier.weight(1f))
                        CarIconButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), { vm.actions.previous(); interaction++ }, size = Dimens.TouchLarge, iconSize = 48.dp, tint = Color.White)
                        Spacer(Modifier.width(24.dp))
                        PlayPauseButton(p, { vm.actions.playPause(); interaction++ }, 88.dp)
                        Spacer(Modifier.width(24.dp))
                        CarIconButton(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), { vm.actions.next(); interaction++ }, size = Dimens.TouchLarge, iconSize = 48.dp, tint = Color.White)
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.width(Dimens.TouchMin * 2))
                    }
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

/** Media volume of the device (D1: no in-app volume of its own). */
private val volumeAccumulator = FloatArray(1)

private fun adjustVolume(context: Context, delta: Float): GestureHint? {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    volumeAccumulator[0] += delta * max
    val steps = volumeAccumulator[0].toInt()
    if (steps != 0) {
        volumeAccumulator[0] -= steps
        val target = (am.getStreamVolume(AudioManager.STREAM_MUSIC) + steps).coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }
    val now = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    return GestureHint(Icons.AutoMirrored.Outlined.VolumeUp, "${now * 100 / max.coerceAtLeast(1)}%")
}
