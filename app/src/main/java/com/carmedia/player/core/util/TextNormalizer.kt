package com.carmedia.player.core.util

import java.text.Normalizer
import java.util.Locale

/**
 * search_text normalization (docs/04, ML-05): lower case, diacritics removed, đ/Đ folded to d,
 * whitespace collapsed. "Đường Xưa" -> "duong xua".
 */
object TextNormalizer {
    private val marks = "\\p{Mn}+".toRegex()
    private val spaces = "\\s+".toRegex()

    fun normalize(text: String?): String {
        if (text.isNullOrBlank()) return ""
        val folded = text.replace('đ', 'd').replace('Đ', 'd')
        val stripped = Normalizer.normalize(folded, Normalizer.Form.NFD).replace(marks, "")
        return stripped.lowercase(Locale.ROOT).replace(spaces, " ").trim()
    }

    /** Joined, normalized search text for a media row. */
    fun searchText(vararg parts: String?): String =
        parts.map(::normalize).filter { it.isNotEmpty() }.distinct().joinToString(" ")

    /** Escape for `LIKE ... ESCAPE '\'`. */
    fun escapeLike(text: String): String =
        text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
