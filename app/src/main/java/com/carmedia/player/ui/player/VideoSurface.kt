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
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.mutableIntStateOf
import androidx.media3.common.MediaItem
import androidx.media3.common.VideoSize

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

    /**
     * Size (PAR applied) of the frame on screen, not of what is being loaded (PB-20). At an item
     * change the player first reports an unknown size and the view still holds the old frame; the
     * new item's first frame and its size then reach us through the MediaController a little
     * after the view has drawn it. Sizing from the player would stretch one or the other. So at
     * the change we cover the view ([covering]) with a snapshot of the last frame at its own
     * ratio ([heldFrame], black if none) and lift the cover, at the new ratio, once the new item
     * has drawn a frame and reported its size.
     *
     * The view itself must stay visible: a TextureView that is not drawn (alpha 0) never consumes
     * its frames, the decoder blocks and the player stays BUFFERING forever.
     */
    var frameWidth by mutableIntStateOf(0)
        private set
    var frameHeight by mutableIntStateOf(0)
        private set
    var covering by mutableStateOf(false)
        private set
    /** Last frame of the previous item, drawn over the view until the next one is ready. */
    var heldFrame by mutableStateOf<ImageBitmap?>(null)
        private set
    private var pendingW = 0
    private var pendingH = 0
    private var frameOfCurrentItem = false
    private val main = Handler(Looper.getMainLooper())
    private val giveUp = Runnable { if (covering && frameOfCurrentItem) uncover() }

    private val listener = object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width <= 0 || videoSize.height <= 0) return
            pendingW = (videoSize.width * videoSize.pixelWidthHeightRatio).toInt()
            pendingH = videoSize.height
            if (frameOfCurrentItem) reveal()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val hadFrame = frameOfCurrentItem && frameWidth > 0 && view.isAvailable
            heldFrame = if (hadFrame) runCatching { view.bitmap?.asImageBitmap() }.getOrNull() else null
            covering = true
            frameOfCurrentItem = false
            pendingW = 0
            pendingH = 0
            main.removeCallbacks(giveUp)
        }

        override fun onRenderedFirstFrame() {
            frameOfCurrentItem = true
            if (pendingW > 0 && pendingH > 0) reveal() else main.postDelayed(giveUp, 1_000)
        }
    }

    private fun reveal() {
        frameWidth = pendingW
        frameHeight = pendingH
        uncover()
    }

    private fun uncover() {
        main.removeCallbacks(giveUp)
        heldFrame = null
        covering = false
    }

    fun attach(player: Player) {
        player.addListener(listener)
        player.setVideoTextureView(view)
    }

    fun detach(player: Player) {
        player.removeListener(listener)
        player.clearVideoTextureView(view)
    }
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
        // Size of the frame on screen (see VideoSurfaceHost.frameWidth); the caller's size only
        // until the first frame has been drawn.
        val vw = if (host.frameWidth > 0) host.frameWidth else videoWidth
        val vh = if (host.frameHeight > 0) host.frameHeight else videoHeight
        val surfaceModifier = if (vw > 0 && vh > 0 && constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
            val (w, h) = videoFrameSize(constraints.maxWidth, constraints.maxHeight, vw, vh, scale)
            with(density) { Modifier.requiredSize(w.toDp(), h.toDp()) }
        } else {
            Modifier.fillMaxSize()
        }
        Box(surfaceModifier) {
            AndroidView(
                factory = { FrameLayout(it) },
                update = { container ->
                    val v = host.view
                    if (v.parent !== container) {
                        (v.parent as? ViewGroup)?.removeView(v)
                        container.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            // Last frame of the previous item at its own ratio (or black) until the next is ready.
            if (host.covering) {
                val held = host.heldFrame
                if (held != null) Image(held, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                else Box(Modifier.fillMaxSize().background(Color.Black))
            }
        }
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
