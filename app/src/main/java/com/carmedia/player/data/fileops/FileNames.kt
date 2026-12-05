package com.carmedia.player.data.fileops

/**
 * Pure helpers for the file manager (P04-06, FM-10): name validation, "keep both" names and
 * the `cmp://<storageId>/<relativePath>` locations written to file_operation_journal.
 */
object FileNames {
    /** FAT/exFAT (USB sticks) refuse these; keep names portable across head unit and PC. */
    private const val FORBIDDEN = "/\\:*?\"<>|"

    enum class Problem { BLANK, FORBIDDEN_CHAR, RESERVED, TOO_LONG }

    fun validate(name: String): Problem? = when {
        name.isBlank() -> Problem.BLANK
        name == "." || name == ".." -> Problem.RESERVED
        name.any { it in FORBIDDEN || it.code < 32 } -> Problem.FORBIDDEN_CHAR
        name.endsWith('.') || name.endsWith(' ') -> Problem.RESERVED
        name.toByteArray(Charsets.UTF_8).size > 255 -> Problem.TOO_LONG
        else -> null
    }

    /** "song.mp3" -> "song (1).mp3", "song (1).mp3" -> "song (2).mp3"; folders have no extension. */
    fun keepBoth(name: String, isDirectory: Boolean, exists: (String) -> Boolean): String {
        val dot = if (isDirectory) -1 else name.lastIndexOf('.').takeIf { it > 0 } ?: -1
        val base0 = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        val numbered = Regex("""^(.*) \((\d+)\)$""").matchEntire(base0)
        val base = numbered?.groupValues?.get(1) ?: base0
        var n = numbered?.groupValues?.get(2)?.toIntOrNull()?.plus(1) ?: 1
        while (true) {
            val candidate = "$base ($n)$ext"
            if (!exists(candidate)) return candidate
            n++
        }
    }

    fun join(parent: String, name: String): String = if (parent.isEmpty()) name else "$parent/$name"
    fun parent(path: String): String = path.substringBeforeLast('/', "")
    fun name(path: String): String = path.substringAfterLast('/')

    /** [path] is [ancestor] itself or inside it. */
    fun isSameOrUnder(path: String, ancestor: String): Boolean =
        ancestor.isEmpty() || path == ancestor || path.startsWith("$ancestor/")

    /** New path of [path] when [from] (itself or an ancestor) becomes [to]. */
    fun rebase(path: String, from: String, to: String): String =
        if (path == from) to else to + path.substring(from.length)

    fun location(storageId: Long, path: String) = "$SCHEME$storageId/$path"

    fun parseLocation(location: String): Pair<Long, String>? {
        if (!location.startsWith(SCHEME)) return null
        val rest = location.substring(SCHEME.length)
        val slash = rest.indexOf('/')
        if (slash < 0) return null
        val id = rest.substring(0, slash).toLongOrNull() ?: return null
        return id to rest.substring(slash + 1)
    }

    private const val SCHEME = "cmp://"
}
