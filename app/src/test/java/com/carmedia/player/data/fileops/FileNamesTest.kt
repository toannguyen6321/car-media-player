package com.carmedia.player.data.fileops

import com.carmedia.player.data.fileops.FileNames.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {
    @Test fun keepBothAddsCounterBeforeExtension() {
        assertEquals("song (1).mp3", FileNames.keepBoth("song.mp3", false) { false })
        val taken = setOf("song (1).mp3", "song (2).mp3")
        assertEquals("song (3).mp3", FileNames.keepBoth("song.mp3", false) { it in taken })
    }

    @Test fun keepBothContinuesExistingCounter() {
        assertEquals("song (2).mp3", FileNames.keepBoth("song (1).mp3", false) { false })
    }

    @Test fun keepBothFoldersAndDotNames() {
        assertEquals("Nhạc v1.2 (1)", FileNames.keepBoth("Nhạc v1.2", true) { false })
        assertEquals(".nomedia (1)", FileNames.keepBoth(".nomedia", false) { false })
        assertEquals("README (1)", FileNames.keepBoth("README", false) { false })
    }

    @Test fun validate() {
        assertNull(FileNames.validate("Đường xưa.mp3"))
        assertEquals(Problem.BLANK, FileNames.validate("  "))
        assertEquals(Problem.FORBIDDEN_CHAR, FileNames.validate("a/b"))
        assertEquals(Problem.FORBIDDEN_CHAR, FileNames.validate("a:b"))
        assertEquals(Problem.RESERVED, FileNames.validate(".."))
        assertEquals(Problem.RESERVED, FileNames.validate("name."))
        assertEquals(Problem.TOO_LONG, FileNames.validate("đ".repeat(130)))
    }

    @Test fun paths() {
        assertTrue(FileNames.isSameOrUnder("Music/a.mp3", "Music"))
        assertTrue(FileNames.isSameOrUnder("Music", "Music"))
        assertFalse(FileNames.isSameOrUnder("Music2/a.mp3", "Music"))
        assertTrue(FileNames.isSameOrUnder("x", ""))
        assertEquals("Video/Old/a.mp4", FileNames.rebase("Music/Old/a.mp4", "Music", "Video"))
        assertEquals("b.mp3", FileNames.rebase("a.mp3", "a.mp3", "b.mp3"))
        assertEquals("", FileNames.parent("a.mp3"))
    }

    @Test fun locationRoundTrip() {
        val loc = FileNames.location(12, "Music/a b/c.mp3")
        assertEquals("cmp://12/Music/a b/c.mp3", loc)
        assertEquals(12L to "Music/a b/c.mp3", FileNames.parseLocation(loc))
        assertEquals(3L to "", FileNames.parseLocation("cmp://3/"))
        assertNull(FileNames.parseLocation("content://x"))
    }
}
