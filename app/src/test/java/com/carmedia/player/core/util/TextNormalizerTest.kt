package com.carmedia.player.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {

    @Test
    fun foldsVietnameseDiacriticsAndD() {
        assertEquals("duong xua", TextNormalizer.normalize("  Đường   Xưa "))
        assertEquals("nhung ban nhac hay nhat", TextNormalizer.normalize("Những Bản Nhạc Hay Nhất"))
        assertEquals("ca phe sua da", TextNormalizer.normalize("Cà phê sữa đá"))
    }

    @Test
    fun searchTextJoinsDistinctParts() {
        assertEquals("ballad.mp3 ballad various", TextNormalizer.searchText("Ballad.mp3", "Ballad", null, "Ballad", "Various"))
    }

    @Test
    fun escapesLikeWildcards() {
        assertEquals("50\\% off\\_x\\\\", TextNormalizer.escapeLike("50% off_x\\"))
    }
}
