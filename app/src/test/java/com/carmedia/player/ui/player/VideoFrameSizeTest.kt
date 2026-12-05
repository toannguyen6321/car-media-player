package com.carmedia.player.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

/** PB-20 / T27: the video keeps its ratio in every surface; Fit letterboxes, Zoom crops. */
class VideoFrameSizeTest {

    @Test fun `fit 16x9 into 16x9 fills exactly`() =
        assertEquals(1920 to 1080, videoFrameSize(1920, 1080, 1280, 720, VideoScale.FIT))

    @Test fun `fit 4x3 into landscape gives pillarbox`() =
        assertEquals(1440 to 1080, videoFrameSize(1920, 1080, 640, 480, VideoScale.FIT))

    @Test fun `fit portrait video uses full height with empty sides`() =
        assertEquals(608 to 1080, videoFrameSize(1920, 1080, 1080, 1920, VideoScale.FIT))

    @Test fun `fit ultra wide gives letterbox`() =
        assertEquals(1920 to 800, videoFrameSize(1920, 1080, 2400, 1000, VideoScale.FIT))

    @Test fun `anamorphic width already multiplied by pixel ratio`() {
        // 720x576 with PAR 64:45 -> 1024x576 display (16:9).
        assertEquals(1920 to 1080, videoFrameSize(1920, 1080, 1024, 576, VideoScale.FIT))
    }

    @Test fun `zoom portrait covers width and crops height`() =
        assertEquals(1920 to 3413, videoFrameSize(1920, 1080, 1080, 1920, VideoScale.ZOOM))

    @Test fun `zoom 4x3 covers width`() =
        assertEquals(1920 to 1440, videoFrameSize(1920, 1080, 640, 480, VideoScale.ZOOM))

    @Test fun `zoom ultra wide covers height`() =
        assertEquals(2592 to 1080, videoFrameSize(1920, 1080, 2400, 1000, VideoScale.ZOOM))

    @Test fun `ratio is preserved within rounding in mini slot`() {
        val (w, h) = videoFrameSize(171, 96, 1080, 1920, VideoScale.FIT)
        assertEquals(96, h)
        assertEquals(54, w)
    }

    @Test fun `unknown video size keeps container`() =
        assertEquals(300 to 200, videoFrameSize(300, 200, 0, 0, VideoScale.FIT))
}
