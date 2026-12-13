package com.carmedia.player.ui.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class TelexTest {
    private fun typeAll(keys: String, telex: Boolean = true) = keys.fold("") { text, c -> Telex.type(text, c, telex) }

    private fun check(keys: String, expected: String) = assertEquals("typing \"$keys\"", expected, typeAll(keys))

    @Test fun plainWords() {
        check("nam", "nam")
        check("xin chao", "xin chao")
    }

    @Test fun tones() {
        check("as", "á")
        check("af", "à")
        check("ar", "ả")
        check("ax", "ã")
        check("aj", "ạ")
        check("asz", "a")
        check("asf", "à") // replace tone
    }

    @Test fun shapes() {
        check("aa", "â")
        check("ee", "ê")
        check("oo", "ô")
        check("aw", "ă")
        check("ow", "ơ")
        check("uw", "ư")
        check("dd", "đ")
        check("nhw", "như")
    }

    @Test fun undo() {
        check("aaa", "aa")
        check("ass", "as")
        check("aww", "aw")
        check("ddd", "dd")
    }

    @Test fun vietnameseWords() {
        check("vieetj", "việt")
        check("tieesng", "tiếng")
        check("ddoong", "đông")
        check("hoaf", "hòa")
        check("hoafn", "hoàn") // tone moves when the syllable closes
        check("muaw", "mưa")
        check("nguowif", "người")
        check("nguoiwf", "người")
        check("ruowuj", "rượu")
        check("duwowngf", "dường")
        check("quyeets", "quyết")
        check("quys", "quý")
        check("gif", "gì")
        check("giaf", "già")
        check("giuwax", "giữa")
        check("thuyr", "thủy")
        check("ngoaif", "ngoài")
        check("khoawn", "khoăn")
        check("chaof", "chào")
        check("tooi", "tôi")
        check("cuwus", "cứu")
        check("xin chaof cacs banj", "xin chào các bạn")
    }

    @Test fun keepsCase() {
        check("Vieetj Nam", "Việt Nam")
        check("DDaf Nawngx", "Đà Nẵng")
    }

    @Test fun digitsAndTelexOff() {
        check("bai 2", "bai 2")
        assertEquals("aas", typeAll("aas", telex = false))
    }

    private fun compose(keys: String, telex: Boolean = true): String {
        val composer = TelexComposer()
        return keys.fold("") { text, c -> composer.type(text, c, telex) }
    }

    @Test fun composerTypesVietnamese() {
        assertEquals("xin chào các bạn", compose("xin chaof cacs banj"))
        assertEquals("Việt Nam", compose("Vieetj Nam"))
        assertEquals("người", compose("nguowif"))
        assertEquals("as", compose("ass"))
        assertEquals("aa", compose("aaa"))
    }

    @Test fun composerKeepsNonVietnameseWordsAsTyped() {
        assertEquals("blood", compose("blood"))
        assertEquals("facebook", compose("facebook"))
        assertEquals("love story", compose("love story"))
        assertEquals("the weeknd", compose("the weeknd"))
    }

    @Test fun syllables() {
        listOf("việt", "người", "rượu", "quyết", "gì", "giữa", "khoăn", "đ", "nghiêng").forEach {
            assertEquals(it, true, Telex.isSyllable(it))
        }
        listOf("blôd", "fô", "màt", "ăs").forEach { assertEquals(it, false, Telex.isSyllable(it)) }
    }
}
