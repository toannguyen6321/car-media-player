package com.carmedia.player.data.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.carmedia.player.ui.theme.CarPalette
import com.carmedia.player.ui.theme.DarkPalette
import com.carmedia.player.ui.theme.LightPalette
import com.carmedia.player.ui.theme.TileColors

/**
 * Writes a theme back as `theme.json` with every colour and Home tile spelled out (the values
 * the app really shows, built-in defaults included), so a file made from it is a complete
 * starting point to edit. Used for `docs/themes/co-san/` (user request 2026-12-29), which
 * `BuiltInThemesExportTest` keeps in step with [BuiltInThemes]. Pure, keeps key order.
 */
object ThemeExport {
    fun toJson(spec: ThemeSpec): String = buildString {
        append("{\n")
        val top = buildList {
            add("\"format\": ${spec.format}")
            add("\"id\": ${str(spec.id)}")
            add("\"name\": ${str(spec.name)}")
            spec.nameVi?.let { add("\"name_vi\": ${str(it)}") }
            spec.author?.let { add("\"author\": ${str(it)}") }
            spec.version?.let { add("\"version\": ${str(it)}") }
            spec.dark?.let { add("\"dark\": " + variant(it, ThemeResolver.palette(it, DarkPalette))) }
            spec.light?.let { add("\"light\": " + variant(it, ThemeResolver.palette(it, LightPalette))) }
        }
        append(top.joinToString(",\n") { "  $it" })
        append("\n}\n")
    }

    private fun variant(v: ThemeVariant, p: CarPalette): String {
        val parts = buildList {
            add("\"colors\": " + obj(ThemeCodec.COLOR_KEYS.map { it to str(hex(color(p, it))) }, 4))
            val t = p.homeTiles
            val tiles = listOf(t.allMedia, t.video, t.audio, t.favorites, t.playlists, t.stats)
            add("\"homeTiles\": " + obj(ThemeCodec.TILE_KEYS.zip(tiles) { k, c -> k to pair(c) }, 4))
            // Only when the theme sets it: a gradient also switches the hills to neutral ones.
            v.heroGradient?.let { g -> add("\"heroGradient\": [" + g.joinToString(", ") { str(hex(it)) } + "]") }
            val images = buildList {
                v.heroImage?.let { add("hero" to str(it)) }
                v.backgroundImage?.let { add("background" to str(it)) }
                v.backgroundDim?.let { add("backgroundDim" to it.toString()) }
            }
            if (images.isNotEmpty()) add("\"images\": " + obj(images, 4))
        }
        return "{\n" + parts.joinToString(",\n") { "    $it" } + "\n  }"
    }

    private fun obj(entries: List<Pair<String, String>>, indent: Int): String {
        val pad = " ".repeat(indent + 2)
        return "{\n" + entries.joinToString(",\n") { (k, v) -> "$pad${str(k)}: $v" } + "\n" + " ".repeat(indent) + "}"
    }

    private fun pair(c: TileColors) = "[${str(hex(c.from))}, ${str(hex(c.to))}]"

    private fun color(p: CarPalette, key: String): Color = when (key) {
        "background" -> p.background
        "surface" -> p.surface
        "surfaceHigh" -> p.surfaceHigh
        "border" -> p.border
        "primary" -> p.primary
        "onPrimary" -> p.onPrimary
        "active" -> p.active
        "text" -> p.text
        "textSecondary" -> p.textSecondary
        "favorite" -> p.favorite
        "success" -> p.success
        "warning" -> p.warning
        "error" -> p.error
        "folder" -> p.folder
        "videoFile" -> p.videoFile
        else -> error("unknown colour key $key")
    }

    /** `#RRGGBB`, or `#AARRGGBB` when translucent. */
    fun hex(c: Color): String {
        val argb = c.toArgb()
        return if (argb ushr 24 == 0xFF) String.format("#%06X", argb and 0xFFFFFF) else String.format("#%08X", argb)
    }

    private fun str(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
