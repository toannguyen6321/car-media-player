package com.carmedia.player.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Test

class MetadataTest {
    /** PB-20: a phone video stored 1920x1080 with rotation 90 displays as portrait 1080x1920. */
    @Test
    fun rotationSwapsDisplaySize() {
        assertEquals(1080 to 1920, MetadataExtractor.displaySize(1920, 1080, 90))
        assertEquals(1080 to 1920, MetadataExtractor.displaySize(1920, 1080, 270))
        assertEquals(1920 to 1080, MetadataExtractor.displaySize(1920, 1080, 180))
        assertEquals(1920 to 1080, MetadataExtractor.displaySize(1920, 1080, 0))
    }

    @Test
    fun searchTextUsesFolderNameOnly() {
        val s = MediaScanner.searchText("Bài Hát", "bai_hat.mp3", "Sơn Tùng", null, "Music/Nhạc Việt")
        assertEquals(true, s.contains("nhac viet"))
        assertEquals(false, s.contains("music"))
        assertEquals(true, s.contains("son tung"))
    }
}
