package com.carmedia.player.data.backup

import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.backup.BackupFormatException.Reason
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * JSON form of [Backup] (P06-02). [decode] parses and validates everything before returning, so a
 * restore never starts from a half-understood file (T21: corrupt backup).
 */
object BackupCodec {
    const val FORMAT = "carmedia-backup"
    const val VERSION = 1

    /** Sanity limits: a hand-edited or wrong file must not make the restore run for minutes. */
    private const val MAX_MEDIA = 200_000
    private const val MAX_ROWS = 500_000

    fun encode(b: Backup): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", b.version)
        put("createdAt", b.createdAt)
        put("appVersion", b.appVersion)
        put("language", b.language)
        put("media", JSONArray().apply {
            b.media.forEach { m ->
                put(JSONObject().put("storage", m.storageKey).put("path", m.path).put("type", m.type.name).putOpt("title", m.title))
            }
        })
        put("favorites", JSONArray().apply { b.favorites.forEach { put(JSONObject().put("media", it.media).put("addedAt", it.addedAt)) } })
        put("playlists", JSONArray().apply {
            b.playlists.forEach { p ->
                put(
                    JSONObject().put("name", p.name).put("createdAt", p.createdAt).put("updatedAt", p.updatedAt)
                        .put("items", JSONArray().apply { p.items.forEach { put(it) } }),
                )
            }
        })
        put("history", JSONArray().apply {
            b.history.forEach { put(JSONObject().put("media", it.media).put("playedAt", it.playedAt).put("listenedMs", it.listenedMs)) }
        })
        put("bookmarks", JSONArray().apply {
            b.bookmarks.forEach { put(JSONObject().put("media", it.media).put("positionMs", it.positionMs).put("updatedAt", it.updatedAt)) }
        })
        put("excluded", JSONArray().apply { b.excluded.forEach { put(JSONObject().put("storage", it.storageKey).put("path", it.path)) } })
        put("settings", JSONObject().apply { b.settings.forEach { (k, v) -> put(k, v) } })
    }.toString()

    fun decode(text: String): Backup {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw BackupFormatException(Reason.NOT_A_BACKUP, "Not JSON: ${e.message}")
        }
        if (root.optString("format") != FORMAT) throw BackupFormatException(Reason.NOT_A_BACKUP, "Missing format marker")
        val version = root.optInt("version", -1)
        if (version > VERSION) throw BackupFormatException(Reason.NEWER_VERSION, "Backup version $version > $VERSION")
        if (version < 1) throw BackupFormatException(Reason.CORRUPT, "Bad version $version")
        return try {
            parse(root, version)
        } catch (e: BackupFormatException) {
            throw e
        } catch (e: JSONException) {
            throw BackupFormatException(Reason.CORRUPT, e.message ?: "Invalid JSON content")
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException(Reason.CORRUPT, e.message ?: "Invalid content")
        }
    }

    private fun parse(root: JSONObject, version: Int): Backup {
        val mediaJson = root.getJSONArray("media")
        require(mediaJson.length() <= MAX_MEDIA) { "Too many media references" }
        val media = mediaJson.objects().map { o ->
            BackupMedia(
                storageKey = o.getString("storage").also { require(it.isNotBlank()) { "Empty storage key" } },
                path = validPath(o.getString("path"), allowRoot = false),
                type = MediaType.entries.firstOrNull { it.name == o.getString("type") } ?: throw IllegalArgumentException("Unknown media type"),
                title = o.optStringOrNull("title"),
            )
        }
        val n = media.size
        fun ref(o: JSONObject): Int = o.getInt("media").also { require(it in 0 until n) { "Media index $it out of range" } }

        val favorites = root.optArray("favorites").objects().map { BackupFavorite(ref(it), it.getLong("addedAt")) }
        val playlists = root.optArray("playlists").objects().map { o ->
            val items = o.getJSONArray("items")
            BackupPlaylist(
                name = o.getString("name").trim().also { require(it.isNotEmpty()) { "Empty playlist name" } },
                createdAt = o.getLong("createdAt"),
                updatedAt = o.getLong("updatedAt"),
                items = (0 until items.length()).map { i -> items.getInt(i).also { require(it in 0 until n) { "Media index $it out of range" } } },
            )
        }
        val history = root.optArray("history").objects().map { BackupHistory(ref(it), it.getLong("playedAt"), it.getLong("listenedMs").coerceAtLeast(0)) }
        val bookmarks = root.optArray("bookmarks").objects().map { BackupBookmark(ref(it), it.getLong("positionMs").coerceAtLeast(0), it.getLong("updatedAt")) }
        val excluded = root.optArray("excluded").objects().map { o ->
            BackupExcluded(o.getString("storage").also { require(it.isNotBlank()) { "Empty storage key" } }, validPath(o.getString("path"), allowRoot = false))
        }
        require(favorites.size + playlists.sumOf { it.items.size } + history.size + bookmarks.size <= MAX_ROWS) { "Too many rows" }
        val settingsJson = root.optJSONObject("settings") ?: JSONObject()
        val settings = settingsJson.keys().asSequence().associateWith { settingsJson.get(it).toString() }
        return Backup(
            version = version,
            createdAt = root.optLong("createdAt", 0),
            appVersion = root.optString("appVersion"),
            media = media,
            favorites = favorites.distinctBy { it.media },
            playlists = playlists,
            history = history,
            bookmarks = bookmarks.distinctBy { it.media },
            excluded = excluded.distinct(),
            settings = settings,
            language = root.optString("language").takeIf { it in LANGUAGES } ?: "",
        )
    }

    /** Volume-relative, no "..": a backup must not point outside the volume it names. */
    private fun validPath(raw: String, allowRoot: Boolean): String {
        val p = raw.trim('/').replace(Regex("/+"), "/")
        require(allowRoot || p.isNotEmpty()) { "Empty path" }
        require(p.split('/').none { it == ".." || it == "." }) { "Path with relative segments" }
        return p
    }

    /** D3: only VI/EN, or follow the system. */
    private val LANGUAGES = setOf("", "vi", "en")

    private fun JSONObject.optArray(name: String): JSONArray = optJSONArray(name) ?: JSONArray()
    private fun JSONObject.optStringOrNull(name: String): String? = if (isNull(name)) null else optString(name).takeIf { has(name) }
    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
