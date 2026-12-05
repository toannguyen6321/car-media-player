package com.carmedia.player.ui.player

import android.content.Context
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player

/** Where a video slot sits; the highest one present on screen gets the surface (A1, P03-07). */
enum class SlotPriority { MINI, SPLIT, FULLSCREEN }

/** PB-20: only Fit (letterbox, default) and Zoom (crop). Never stretch. */
enum class VideoScale { FIT, ZOOM }

/**
 * The single video surface of the activity (P03-07, T10). One TextureView is attached once to the
 * MediaController and moved between slots — Split, Mini, Fullscreen — so switching layouts never
 * recreates or releases the player and never resets the position. When no slot is visible the
 * view is detached and only audio continues.
 */
@Stable
class VideoSurfaceHost(context: Context) {
    val view = TextureView(context)
    private val slots = mutableStateListOf<Pair<Any, SlotPriority>>()

    /** Session-only Fit/Zoom choice (default Fit; the persisted default arrives with Settings in Phase 06). */
    var scale by mutableStateOf(VideoScale.FIT)

    /** Full-screen video overlay above the whole scaffold (P03-05). */
    var fullscreen by mutableStateOf(false)

    val activeKey: Any? get() = slots.maxByOrNull { it.second.ordinal }?.first

    fun register(key: Any, priority: SlotPriority) {
        slots.removeAll { it.first === key }
        slots += key to priority
    }

    fun unregister(key: Any) {
        slots.removeAll { it.first === key }
    }

    fun attach(player: Player) = player.setVideoTextureView(view)

    fun detach(player: Player) = player.clearVideoTextureView(view)
}

val LocalVideoSurface = staticCompositionLocalOf<VideoSurfaceHost> { error("No VideoSurfaceHost") }

/**
 * A place where video can appear. Black background; the video keeps its aspect ratio from
 * [videoWidth]/[videoHeight] (pixel aspect ratio already applied, rotation applied by the decoder):
 * Fit letterboxes/pillarboxes, Zoom crops — never stretched (PB-20, T27). [placeholder] is shown
 * while another, higher slot owns the surface.
 */
@Composable
fun VideoSlot(
    priority: SlotPriority,
    videoWidth: Int,
    videoHeight: Int,
    modifier: Modifier = Modifier,
    scale: VideoScale = LocalVideoSurface.current.scale,
    placeholder: @Composable () -> Unit = {},
) {
    val host = LocalVideoSurface.current
    val key = remember { Any() }
    DisposableEffect(priority) {
        host.register(key, priority)
        onDispose { host.unregister(key) }
    }
    val active = host.activeKey === key
    BoxWithConstraints(modifier.background(Color.Black).clipToBounds(), contentAlignment = Alignment.Center) {
        if (!active) {
            placeholder()
            return@BoxWithConstraints
        }
        val density = LocalDensity.current
        val surfaceModifier = if (videoWidth > 0 && videoHeight > 0 && constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
            val (w, h) = videoFrameSize(constraints.maxWidth, constraints.maxHeight, videoWidth, videoHeight, scale)
            with(density) { Modifier.requiredSize(w.toDp(), h.toDp()) }
        } else {
            Modifier.fillMaxSize()
        }
        AndroidView(
            factory = { FrameLayout(it) },
            update = { container ->
                val v = host.view
                if (v.parent !== container) {
                    (v.parent as? ViewGroup)?.removeView(v)
                    container.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
            },
            modifier = surfaceModifier,
        )
    }
}

/**
 * Pixel size of the video inside a [containerW]x[containerH] box. Fit: the largest size that fits
 * (bars on the other axis). Zoom: the smallest size that covers (cropped). Ratio always preserved.
 */
fun videoFrameSize(containerW: Int, containerH: Int, videoW: Int, videoH: Int, scale: VideoScale): Pair<Int, Int> {
    if (containerW <= 0 || containerH <= 0 || videoW <= 0 || videoH <= 0) return containerW to containerH
    val videoRatio = videoW.toDouble() / videoH
    val containerRatio = containerW.toDouble() / containerH
    val widthBound = when (scale) {
        VideoScale.FIT -> videoRatio >= containerRatio
        VideoScale.ZOOM -> videoRatio < containerRatio
    }
    return if (widthBound) {
        containerW to Math.round(containerW / videoRatio).toInt()
    } else {
        Math.round(containerH * videoRatio).toInt() to containerH
    }
}

@Composable
fun BlackBox(modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) { content() }
}
