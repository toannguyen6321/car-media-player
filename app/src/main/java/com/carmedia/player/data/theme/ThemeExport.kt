package com.carmedia.player.data.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.carmedia.player.ui.theme.CarPalette
import com.carmedia.player.ui.theme.DarkPalette
import com.carmedia.player.ui.theme.LightPalette
import com.carmedia.player.ui.theme.ThemeImages
import com.carmedia.player.ui.theme.TileColors
import java.util.Locale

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
            val background = buildList {
                add("color" to str(hex(p.background)))
                v.backgroundGradient?.let { g -> add("gradient" to "[" + g.joinToString(", ") { str(hex(it)) } + "]") }
                v.backgroundImage?.let {
                    add("image" to str(it))
                    add("imageOpacity" to number(v.backgroundOpacity ?: ThemeImages.DEFAULT_BACKGROUND_OPACITY))
                }
            }
            add("\"background\": " + obj(background, 4))
            add("\"surfaces\": " + obj(listOf("item" to p.item, "panel" to p.panel, "bar" to p.bar, "control" to p.control).map { (k, c) ->
                k to "{ \"color\": ${str(hex(c.copy(alpha = 1f)))}, \"opacity\": ${number(c.alpha)} }"
            }, 4))
            add("\"colors\": " + obj((ThemeCodec.COLOR_KEYS - "background").map { it to str(hex(color(p, it))) }, 4))
            val t = p.homeTiles
            val tiles = listOf(t.allMedia, t.video, t.audio, t.favorites, t.playlists, t.stats)
            add("\"homeTiles\": " + obj(ThemeCodec.TILE_KEYS.zip(tiles) { k, c -> k to pair(c) }, 4))
            // Only when the theme sets it: a gradient also switches the hills to neutral ones.
            v.heroGradient?.let { g -> add("\"heroGradient\": [" + g.joinToString(", ") { str(hex(it)) } + "]") }
            v.heroImage?.let { add("\"images\": " + obj(listOf("hero" to str(it)), 4)) }
        }
        return "{\n" + parts.joinToString(",\n") { "    $it" } + "\n  }"
    }

    private fun obj(entries: List<Pair<String, String>>, indent: Int): String {
        val pad = " ".repeat(indent + 2)
        return "{\n" + entries.joinToString(",\n") { (k, v) -> "$pad${str(k)}: $v" } + "\n" + " ".repeat(indent) + "}"
    }

    /** Colours hold alpha in 8 bits: two decimals give back the value the author wrote. */
    private fun number(v: Float) = String.format(Locale.ROOT, "%.2f", v)

    private fun pair(c: TileColors) = "[${str(hex(c.from))}, ${str(hex(c.to))}]"

    private fun color(p: CarPalette, key: String): Color = when (key) {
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
