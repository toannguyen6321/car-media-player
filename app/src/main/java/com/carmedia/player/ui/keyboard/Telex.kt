package com.carmedia.player.ui.keyboard

/**
 * Telex input for the in-app keyboard (2026-12-13, user decision: own keyboard instead of the OS
 * one). Pure Kotlin, unit-tested (TelexTest). Works on the last word of the text only:
 * - tones: s sắc, f huyền, r hỏi, x ngã, j nặng, z removes; the same tone key twice undoes it and
 *   types the letter ("ass" → "as");
 * - aa â, ee ê, oo ô, aw ă, ow ơ, uw ư, uow ươ, dd đ, a lone w → ư; again = undo ("aaa" → "aa");
 * - the tone is placed by the classic rules and moves when the word changes ("hoaf" → "hòa",
 *   + "n" → "hoàn"): on the marked vowel (ươ → ơ), else the last vowel of a closed syllable, the
 *   middle of three, the first of two; "qu"/"gi" count as consonants;
 * - spell check like Unikey ([word], used through [TelexComposer]): when the converted word is not a
 *   possible Vietnamese syllable the keys are kept as typed, so English titles still come out right
 *   ("blood" stays "blood", not "blôd").
 */
object Telex {
    private const val VOWELS = "aăâeêioôơuưy"
    private const val SHAPED = "ăâêôơư"
    private const val TONE_KEYS = "sfrxj" // index + 1 = tone

    /** Forms per base vowel: no tone, sắc, huyền, hỏi, ngã, nặng. */
    private val TONES = mapOf(
        'a' to "aáàảãạ", 'ă' to "ăắằẳẵặ", 'â' to "âấầẩẫậ", 'e' to "eéèẻẽẹ", 'ê' to "êếềểễệ",
        'i' to "iíìỉĩị", 'o' to "oóòỏõọ", 'ô' to "ôốồổỗộ", 'ơ' to "ơớờởỡợ", 'u' to "uúùủũụ",
        'ư' to "ưứừửữự", 'y' to "yýỳỷỹỵ",
    )
    private val REVERSE: Map<Char, Pair<Char, Int>> = buildMap {
        TONES.forEach { (base, forms) -> forms.forEachIndexed { tone, c -> put(c, base to tone) } }
    }

    /** [text] after typing [key]. With [telex] off (or a non-letter) the key is just appended. */
    fun type(text: String, key: Char, telex: Boolean = true): String {
        if (!telex || !key.isLetter()) return text + key
        val start = text.indexOfLast { !it.isLetter() } + 1
        return text.substring(0, start) + typeInWord(text.substring(start), key)
    }

    /** A word from its raw [keys]: Telex applied, or the keys as typed when that is not Vietnamese. */
    fun word(keys: String): String {
        val out = keys.fold("") { w, c -> typeInWord(w, c) }
        // Only a result with Vietnamese marks is checked: an undo ("ass" → "as") has none.
        val marked = out.any { it.lowercaseChar() in REVERSE.keys - VOWELS.toSet() || it.lowercaseChar() in SHAPED || it.lowercaseChar() == 'đ' }
        return if (out == keys || !marked || isSyllable(out)) out else keys
    }

    private val INITIALS = listOf(
        "ngh", "ch", "gh", "gi", "kh", "ng", "nh", "ph", "qu", "th", "tr",
        "b", "c", "d", "đ", "g", "h", "k", "l", "m", "n", "p", "r", "s", "t", "v", "x",
    )
    private val NUCLEI = setOf(
        "a", "ă", "â", "e", "ê", "i", "o", "ô", "ơ", "u", "ư", "y",
        "ai", "ao", "au", "ay", "âu", "ây", "eo", "êu", "ia", "iê", "iu", "oa", "oă", "oe", "oi", "ôi", "ơi", "oo",
        "ua", "uâ", "uê", "ui", "uô", "uơ", "uy", "ưa", "ưi", "ươ", "ưu", "yê",
        "iêu", "oai", "oao", "oay", "oeo", "uây", "uôi", "uya", "uyê", "uyu", "ươi", "ươu", "yêu",
    )
    private val FINALS = setOf("", "c", "ch", "m", "n", "ng", "nh", "p", "t")
    private val STOPS = setOf("c", "ch", "p", "t")

    /** Could [word] be (the start of) a Vietnamese syllable? Initial + vowel nucleus + final, tone fits. */
    fun isSyllable(word: String): Boolean {
        val w = decompose(word)
        val s = String(w.chars.toCharArray()).lowercase()
        var initial = INITIALS.firstOrNull { s.startsWith(it) } ?: ""
        if (initial == "gi" && s.drop(2).none { it in VOWELS }) initial = "g" // gì, gìn
        val rest = s.substring(initial.length)
        val nucleus = rest.takeWhile { it in VOWELS }
        val final = rest.substring(nucleus.length)
        if (nucleus.isEmpty()) return final.isEmpty() && (initial.isNotEmpty() || s.isEmpty())
        if (nucleus !in NUCLEI || final !in FINALS) return false
        // c/ch/p/t only take sắc or nặng (or none yet, while typing).
        return final !in STOPS || w.tone == 0 || w.tone == 1 || w.tone == 5
    }

    private class Word(val chars: MutableList<Char>, var tone: Int)

    private fun Char.withCaseOf(c: Char) = if (c.isUpperCase()) uppercaseChar() else this

    private fun decompose(word: String): Word {
        var tone = 0
        val chars = word.map { c ->
            val r = REVERSE[c.lowercaseChar()]
            if (r == null) {
                c
            } else {
                if (r.second != 0 && tone == 0) tone = r.second
                r.first.withCaseOf(c)
            }
        }.toMutableList()
        return Word(chars, tone)
    }

    private fun compose(w: Word): String {
        val out = w.chars.toCharArray()
        if (w.tone != 0) {
            val pos = tonePosition(w.chars)
            if (pos >= 0) out[pos] = TONES.getValue(out[pos].lowercaseChar())[w.tone].withCaseOf(out[pos])
        }
        return String(out)
    }

    /** The vowel nucleus (last run of vowels), without the u of "qu" / the i of "gi". */
    private fun nucleus(chars: List<Char>): IntRange {
        val end = chars.indexOfLast { it.lowercaseChar() in VOWELS }
        if (end < 0) return IntRange.EMPTY
        var start = end
        while (start > 0 && chars[start - 1].lowercaseChar() in VOWELS) start--
        if (end > start && start > 0) {
            val first = chars[start].lowercaseChar()
            val before = chars[start - 1].lowercaseChar()
            if (first == 'u' && before == 'q' || first == 'i' && before == 'g') start++
        }
        return start..end
    }

    private fun tonePosition(chars: List<Char>): Int {
        val n = nucleus(chars)
        if (n.isEmpty()) return -1
        n.lastOrNull { chars[it].lowercaseChar() in SHAPED }?.let { return it }
        val size = n.last - n.first + 1
        return when {
            size == 1 -> n.first
            n.last < chars.lastIndex -> n.last // closed syllable: hoàn, toán
            size == 3 -> n.first + 1 // ngoài, xoáy
            else -> n.first // hòa, thủy, mía, chào
        }
    }

    private fun typeInWord(word: String, key: Char): String {
        val k = key.lowercaseChar()
        val w = decompose(word)
        val n = nucleus(w.chars)
        fun lower(i: Int) = w.chars[i].lowercaseChar()
        fun set(i: Int, c: Char) { w.chars[i] = c.withCaseOf(w.chars[i]) }

        when {
            k in TONE_KEYS && !n.isEmpty() -> {
                val tone = TONE_KEYS.indexOf(k) + 1
                if (w.tone == tone) {
                    w.tone = 0
                    return compose(w) + key
                }
                w.tone = tone
                return compose(w)
            }
            k == 'z' && w.tone != 0 -> {
                w.tone = 0
                return compose(w)
            }
            k == 'd' && w.chars.isNotEmpty() && lower(0) in "dđ" -> {
                if (lower(0) == 'd') {
                    set(0, 'đ')
                    return compose(w)
                }
                set(0, 'd')
                return compose(w) + key
            }
            k in "aeo" && !n.isEmpty() -> {
                val hat = when (k) { 'a' -> 'â'; 'e' -> 'ê'; else -> 'ô' }
                val sources = when (k) { 'a' -> "aă"; 'e' -> "e"; else -> "oơ" }
                n.lastOrNull { lower(it) in sources }?.let {
                    set(it, hat)
                    return compose(w)
                }
                n.lastOrNull { lower(it) == hat }?.let {
                    set(it, k)
                    return compose(w) + key
                }
            }
            k == 'w' -> applyW(w, n, key)?.let { return it }
        }
        w.chars += key
        return compose(w)
    }

    private fun applyW(w: Word, n: IntRange, key: Char): String? {
        fun lower(i: Int) = w.chars[i].lowercaseChar()
        fun set(i: Int, c: Char) { w.chars[i] = c.withCaseOf(w.chars[i]) }
        if (n.isEmpty()) {
            w.chars += 'ư'.withCaseOf(key) // nhw → như
            return compose(w)
        }
        // uo → ươ (người, dương, muốn → mướn)
        for (i in n.first until n.last) {
            val a = lower(i)
            val b = lower(i + 1)
            if (a in "uư" && b in "oôơ" && !(a == 'ư' && b == 'ơ')) {
                set(i, 'ư')
                set(i + 1, 'ơ')
                return compose(w)
            }
        }
        val hasU = n.any { lower(it) == 'ư' }
        // ua / ui / uu → ưa / ưi / ưu (mưa, gửi, cứu)
        if (lower(n.first) == 'u' && n.last > n.first && lower(n.first + 1) in "aiu") {
            set(n.first, 'ư')
            return compose(w)
        }
        if (!hasU) n.lastOrNull { lower(it) in "aâ" }?.let { set(it, 'ă'); return compose(w) }
        n.lastOrNull { lower(it) in "oô" }?.let { set(it, 'ơ'); return compose(w) }
        if (!hasU) n.lastOrNull { lower(it) == 'u' }?.let { set(it, 'ư'); return compose(w) }
        // Already ă/ơ/ư: undo and type the w.
        if (n.any { lower(it) in "ăơư" }) {
            for (i in n) {
                when (lower(i)) { 'ă' -> set(i, 'a'); 'ơ' -> set(i, 'o'); 'ư' -> set(i, 'u') }
            }
            return compose(w) + key
        }
        return null
    }
}

/**
 * Remembers the raw keys of the word being typed so [Telex.word] can fall back to them, and so
 * undo works across the whole word. Any non-letter, a different word (cleared, edited) or a mode
 * switch starts over from the text as it is.
 */
class TelexComposer {
    private var keys = ""
    private var shown = ""

    fun type(text: String, key: Char, telex: Boolean): String {
        if (!telex || !key.isLetter()) {
            reset()
            return text + key
        }
        val start = text.indexOfLast { !it.isLetter() } + 1
        val current = text.substring(start)
        val newKeys = (if (current.isNotEmpty() && current == shown) keys else current) + key
        val out = Telex.word(newKeys)
        keys = newKeys
        shown = out
        return text.substring(0, start) + out
    }

    fun reset() {
        keys = ""
        shown = ""
    }
}
