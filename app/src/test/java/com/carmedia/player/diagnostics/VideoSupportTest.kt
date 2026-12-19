package com.carmedia.player.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class VideoSupportTest {
    private val hw1080 = DecoderCaps(true, mapOf(VideoTier.HD to 60, VideoTier.FULL_HD to 30), tenBit = false)
    private val sw4k = DecoderCaps(false, mapOf(VideoTier.FULL_HD to 60, VideoTier.UHD_4K to 30), tenBit = true)

    @Test fun hardwareWinsPerTier() {
        val f = VideoSupport.combine("HEVC", listOf(sw4k, hw1080))
        assertEquals(TierSupport(30, true), f.tiers[VideoTier.FULL_HD])
        assertEquals(TierSupport(30, false), f.tiers[VideoTier.UHD_4K])
        assertNull(f.tiers[VideoTier.QHD])
        assertFalse(f.tenBit)
    }

    @Test fun maxIgnoresSoftwareWhenHardwareExists() {
        val max = VideoSupport.max(listOf(VideoSupport.combine("HEVC", listOf(sw4k)), VideoSupport.combine("AVC", listOf(hw1080))))
        assertEquals(VideoMax(VideoTier.FULL_HD, 30, true, listOf("AVC")), max)
    }

    @Test fun softwareOnlyAndNothing() {
        assertEquals(VideoMax(VideoTier.UHD_4K, 30, false, listOf("HEVC")), VideoSupport.max(listOf(VideoSupport.combine("HEVC", listOf(sw4k)))))
        assertNull(VideoSupport.max(listOf(VideoSupport.combine("AV1", emptyList()))))
    }
}
