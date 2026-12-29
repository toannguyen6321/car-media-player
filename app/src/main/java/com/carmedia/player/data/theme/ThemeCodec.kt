package com.carmedia.player.data.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.carmedia.player.ui.theme.CarPalette
import com.carmedia.player.ui.theme.DarkPalette
import com.carmedia.player.ui.theme.HomeTiles
import com.carmedia.player.ui.theme.LightPalette
import com.carmedia.player.ui.theme.NeutralHeroHills
import com.carmedia.player.ui.theme.SurfaceDefaults
import com.carmedia.player.ui.theme.ThemeImages
import com.carmedia.player.ui.theme.TileColors
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

/**
 * Importable themes (2026-12-28, user decision; format in docs/10-THEME-FORMAT.md). A theme is a
 * zip holding `theme.json` + optional images. Only `format`, `id` and `name` are required; every
 * colour left out keeps the built-in value. Unknown keys are ignored so later formats can add
 * keys without breaking older apps; a higher `format` than [THEME_FORMAT] is refused.
 *
 * Format 2 (2026-12-29, user decision): `background` block (colour, gradient, image, opacity) and
 * `surfaces` (fill of items, panels, bar, controls) replace `images.background` + `backgroundDim`.
 * A format 1 file still imports and is shown by the format 2 rules: its image at full strength,
 * `backgroundDim` ignored, default surfaces.
 */
const val THEME_FORMAT = 2

/** Theme used when none is chosen or the chosen one is gone: the built-in Dark ([BuiltInThemes]). */
const val DEFAULT_THEME_ID = "dark"

class ThemeFormatException(val reason: Reason, val detail: String? = null) :
    Exception(reason.name + (detail?.let { ": $it" } ?: "")) {
    enum class Reason { NOT_ZIP, NOT_A_THEME, NO_THEME_JSON, BAD_JSON, NEWER_FORMAT, MISSING_FIELD, BAD_ID, BAD_COLOR, BAD_VALUE, BAD_IMAGE, TOO_LARGE, UNSAFE_PATH }
}

/** Fill of one layer as written in the file; nulls = default colour / opacity. */
data class SurfaceSpec(val color: Color? = null, val opacity: Float? = null)

/** One variant (`dark` or `light`) as written in the file; nulls = not set. */
data class ThemeVariant(
    val colors: Map<String, Color> = emptyMap(),
    val homeTiles: Map<String, TileColors> = emptyMap(),
    val heroGradient: List<Color>? = null,
    /** Paths inside the theme folder (already checked by [ThemePaths.safe]). */
    val heroImage: String? = null,
    val backgroundImage: String? = null,
    val backgroundOpacity: Float? = null,
    val backgroundGradient: List<Color>? = null,
    /** By [ThemeCodec.SURFACE_KEYS]. */
    val surfaces: Map<String, SurfaceSpec> = emptyMap(),
) {
    val imagePaths: List<String> get() = listOfNotNull(heroImage, backgroundImage)
}

data class ThemeSpec(
    val format: Int,
    val id: String,
    val name: String,
    val nameVi: String? = null,
    val author: String? = null,
    val version: String? = null,
    val dark: ThemeVariant? = null,
    val light: ThemeVariant? = null,
) {
    fun displayName(vietnamese: Boolean): String = if (vietnamese && !nameVi.isNullOrBlank()) nameVi else name
    val imagePaths: Set<String> get() = (dark?.imagePaths.orEmpty() + light?.imagePaths.orEmpty()).toSet()
}

object ThemeCodec {
    const val FILE_NAME = "theme.json"

    val COLOR_KEYS = listOf(
        "background", "surface", "surfaceHigh", "border", "primary", "onPrimary", "active",
        "text", "textSecondary", "favorite", "success", "warning", "error", "folder", "videoFile",
    )
    val TILE_KEYS = listOf("allMedia", "video", "audio", "favorites", "playlists", "stats")
    val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")
    val SURFACE_KEYS = listOf("item", "panel", "bar", "control")
    private val ID = Regex("[a-z0-9-]{3,40}")
    private const val MAX_TEXT = 60

    /** Parses and fully validates `theme.json`; throws [ThemeFormatException] on any error. */
    fun parse(json: String): ThemeSpec {
        val root = try {
            JSONObject(json.removePrefix("\uFEFF"))
        } catch (e: JSONException) {
            throw ThemeFormatException(ThemeFormatException.Reason.BAD_JSON, e.message)
        }
        if (!root.has("format")) missing("format")
        val format = (root.opt("format") as? Number)?.toInt()
            ?: throw ThemeFormatException(ThemeFormatException.Reason.BAD_VALUE, "format")
        if (format > THEME_FORMAT) throw ThemeFormatException(ThemeFormatException.Reason.NEWER_FORMAT, format.toString())
        if (format < 1) throw ThemeFormatException(ThemeFormatException.Reason.BAD_VALUE, "format")
        val id = text(root, "id") ?: missing("id")
        if (!ID.matches(id) || id == BuiltInThemes.LEGACY_DEFAULT_ID) throw ThemeFormatException(ThemeFormatException.Reason.BAD_ID, id)
        val name = text(root, "name") ?: missing("name")
        val dark = root.optJSONObject("dark")?.let { variant(it, "dark") }
        val light = root.optJSONObject("light")?.let { variant(it, "light") }
        if (dark == null && light == null) missing("dark / light")
        return ThemeSpec(
            format = format,
            id = id,
            name = name,
            nameVi = text(root, "name_vi"),
            author = text(root, "author"),
            version = text(root, "version"),
            dark = dark,
            light = light,
        )
    }

    private fun variant(o: JSONObject, where: String): ThemeVariant {
        val bg = o.optJSONObject("background")
        val colors = o.optJSONObject("colors")?.let { c ->
            COLOR_KEYS.filter { c.has(it) }.associateWith { key -> color(c.opt(key), "$where.colors.$key") }
        }.orEmpty().let { c ->
            // Format 2 keeps everything about the background in one block; format 1 had it in `colors`.
            if (bg != null && bg.has("color")) c + ("background" to color(bg.opt("color"), "$where.background.color")) else c
        }
        val tiles = o.optJSONObject("homeTiles")?.let { t ->
            TILE_KEYS.filter { t.has(it) }.associateWith { key ->
                val at = "$where.homeTiles.$key"
                val list = colorList(t.opt(key), at, 1..2)
                TileColors(list.first(), list.last())
            }
        }.orEmpty()
        val gradient = if (o.has("heroGradient")) colorList(o.opt("heroGradient"), "$where.heroGradient", 2..5) else null
        val images = o.optJSONObject("images")
        fun image(from: JSONObject?, key: String, at: String): String? {
            if (from == null || !from.has(key) || from.isNull(key)) return null
            val raw = from.opt(key) as? String ?: throw ThemeFormatException(ThemeFormatException.Reason.BAD_IMAGE, "$where.$at.$key")
            val path = ThemePaths.safe(raw) ?: throw ThemeFormatException(ThemeFormatException.Reason.UNSAFE_PATH, raw)
            if (path.substringAfterLast('.', "").lowercase() !in IMAGE_EXTENSIONS) {
                throw ThemeFormatException(ThemeFormatException.Reason.BAD_IMAGE, raw)
            }
            return path
        }
        val surfaces = o.optJSONObject("surfaces")?.let { s ->
            SURFACE_KEYS.filter { s.has(it) }.associateWith { key ->
                val at = "$where.surfaces.$key"
                val v = s.optJSONObject(key) ?: throw ThemeFormatException(ThemeFormatException.Reason.BAD_VALUE, at)
                SurfaceSpec(if (v.has("color")) color(v.opt("color"), "$at.color") else null, opacity(v, "opacity", at))
            }
        }.orEmpty()
        return ThemeVariant(
            colors = colors,
            homeTiles = tiles,
            heroGradient = gradient,
            heroImage = image(images, "hero", "images"),
            backgroundImage = image(bg, "image", "background") ?: image(images, "background", "images"),
            backgroundOpacity = bg?.let { opacity(it, "imageOpacity", "$where.background") },
            backgroundGradient = if (bg != null && bg.has("gradient")) colorList(bg.opt("gradient"), "$where.background.gradient", 2..5) else null,
            surfaces = surfaces,
        )
    }

    /** A number 0..1; null when the key is absent. */
    private fun opacity(o: JSONObject, key: String, at: String): Float? {
        if (!o.has(key)) return null
        val v = (o.opt(key) as? Number)?.toFloat()
        if (v == null || v.isNaN() || v < 0f || v > 1f) throw ThemeFormatException(ThemeFormatException.Reason.BAD_VALUE, "$at.$key")
        return v
    }

    private fun colorList(v: Any?, at: String, sizes: IntRange): List<Color> {
        val arr = v as? JSONArray ?: throw ThemeFormatException(ThemeFormatException.Reason.BAD_COLOR, at)
        if (arr.length() !in sizes) throw ThemeFormatException(ThemeFormatException.Reason.BAD_COLOR, at)
        return (0 until arr.length()).map { color(arr.opt(it), at) }
    }

    private fun color(v: Any?, at: String): Color =
        (v as? String)?.let(::parseColor) ?: throw ThemeFormatException(ThemeFormatException.Reason.BAD_COLOR, "$at = $v")

    /** `#RRGGBB` or `#AARRGGBB`, any case; null when invalid. */
    fun parseColor(s: String): Color? {
        val hex = s.trim()
        if (!hex.startsWith("#") || (hex.length != 7 && hex.length != 9)) return null
        val value = hex.substring(1).toLongOrNull(16) ?: return null
        return Color(if (hex.length == 7) 0xFF000000L or value else value)
    }

    private fun text(o: JSONObject, key: String): String? =
        (o.opt(key) as? String)?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TEXT)

    private fun missing(key: String): Nothing = throw ThemeFormatException(ThemeFormatException.Reason.MISSING_FIELD, key)
}

/** Paths inside a theme zip: relative, `/`-separated, never leaving the theme folder. */
object ThemePaths {
    fun safe(raw: String): String? {
        val p = raw.replace('\\', '/').removePrefix("./")
        if (p.isEmpty() || p.startsWith("/") || p.contains(':') || p.contains('\u0000')) return null
        val parts = p.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null
        return parts.joinToString("/")
    }
}

object ThemeResolver {
    /**
     * The variant shown for [light]: the matching one if the theme has it, else the only one
     * (a theme with just `dark` is used in Light mode too). The second value = it is the `light` variant.
     */
    fun variant(spec: ThemeSpec, light: Boolean): Pair<ThemeVariant, Boolean> = when {
        light && spec.light != null -> spec.light to true
        !light && spec.dark != null -> spec.dark to false
        spec.dark != null -> spec.dark to false
        else -> spec.light!! to true
    }

    fun palette(spec: ThemeSpec, light: Boolean): CarPalette {
        val (v, isLightVariant) = variant(spec, light)
        return palette(v, if (isLightVariant) LightPalette else DarkPalette)
    }

    fun palette(v: ThemeVariant, base: CarPalette): CarPalette {
        val c = v.colors
        val t = v.homeTiles
        val bt = base.homeTiles
        val background = c["background"] ?: base.background
        val surface = c["surface"] ?: base.surface
        val surfaceHigh = c["surfaceHigh"] ?: base.surfaceHigh
        val onImage = v.backgroundImage != null
        fun fill(key: String, color: Color, plain: Float, image: Float): Color {
            val s = v.surfaces[key]
            return (s?.color ?: color).copy(alpha = s?.opacity ?: if (onImage) image else plain)
        }
        return base.copy(
            // Status-bar icons / Material defaults follow what the colours are, not the key name.
            isLight = background.compositeOver(Color.Black).luminance() > 0.5f,
            background = background,
            surface = surface,
            surfaceHigh = surfaceHigh,
            border = c["border"] ?: base.border,
            primary = c["primary"] ?: base.primary,
            onPrimary = c["onPrimary"] ?: base.onPrimary,
            active = c["active"] ?: base.active,
            text = c["text"] ?: base.text,
            textSecondary = c["textSecondary"] ?: base.textSecondary,
            favorite = c["favorite"] ?: base.favorite,
            success = c["success"] ?: base.success,
            warning = c["warning"] ?: base.warning,
            error = c["error"] ?: base.error,
            folder = c["folder"] ?: base.folder,
            videoFile = c["videoFile"] ?: base.videoFile,
            homeTiles = HomeTiles(
                allMedia = t["allMedia"] ?: bt.allMedia,
                video = t["video"] ?: bt.video,
                audio = t["audio"] ?: bt.audio,
                favorites = t["favorites"] ?: bt.favorites,
                playlists = t["playlists"] ?: bt.playlists,
                stats = t["stats"] ?: bt.stats,
            ),
            heroGradient = v.heroGradient ?: base.heroGradient,
            heroHills = if (v.heroGradient != null) NeutralHeroHills else base.heroHills,
            backgroundGradient = v.backgroundGradient,
            item = fill("item", surface, SurfaceDefaults.ITEM_PLAIN, SurfaceDefaults.ITEM_ON_IMAGE),
            panel = fill("panel", surface, 1f, SurfaceDefaults.PANEL_ON_IMAGE),
            bar = fill("bar", surface, 1f, SurfaceDefaults.BAR_ON_IMAGE),
            control = fill("control", surfaceHigh, 1f, SurfaceDefaults.CONTROL_ON_IMAGE),
        )
    }

    // A missing file falls back to the gradient / plain background instead of an empty box.
    fun images(spec: ThemeSpec, light: Boolean, dir: File): ThemeImages =
        images(spec, light) { path -> File(dir, path).takeIf { it.isFile } }

    /** [model] turns a theme-relative image path into what Coil loads (null: missing). */
    fun images(spec: ThemeSpec, light: Boolean, model: (String) -> Any?): ThemeImages {
        val (v, _) = variant(spec, light)
        return ThemeImages(
            hero = v.heroImage?.let(model),
            background = v.backgroundImage?.let(model),
            backgroundOpacity = v.backgroundOpacity ?: ThemeImages.DEFAULT_BACKGROUND_OPACITY,
        )
    }
}

/** A colour pair below the readability target (user decision: warn, still allow the import). */
data class ContrastIssue(val variant: String, val foreground: String, val background: String, val ratio: Double, val minimum: Double)

object ThemeContrast {
    /** WCAG contrast ratio, 1..21. Translucent colours are composited (fg over bg, bg over black). */
    fun ratio(foreground: Color, background: Color): Double {
        val bg = background.compositeOver(Color.Black)
        val fg = foreground.compositeOver(bg)
        val a = fg.luminance() + 0.05
        val b = bg.luminance() + 0.05
        return maxOf(a, b) / minOf(a, b)
    }

    /**
     * Body text 4.5:1; the selected-item colours (onPrimary on primary, active on surface) 3:1 like
     * WCAG's large text / UI parts — the built-in Dark primary is 3.8:1 with white.
     */
    fun check(p: CarPalette, variant: String): List<ContrastIssue> = listOfNotNull(
        issue(variant, "text", p.text, "background", p.background, 4.5),
        issue(variant, "text", p.text, "surface", p.surface, 4.5),
        issue(variant, "textSecondary", p.textSecondary, "surface", p.surface, 4.5),
        issue(variant, "onPrimary", p.onPrimary, "primary", p.primary, 3.0),
        issue(variant, "active", p.active, "surface", p.surface, 3.0),
    )

    fun check(spec: ThemeSpec): List<ContrastIssue> =
        spec.dark?.let { check(it, DarkPalette, "dark") }.orEmpty() +
            spec.light?.let { check(it, LightPalette, "light") }.orEmpty()

    private fun check(v: ThemeVariant, base: CarPalette, variant: String): List<ContrastIssue> {
        val p = ThemeResolver.palette(v, base)
        return check(p, variant) + checkLayers(p, backdrops(p, v), variant)
    }

    /**
     * What can be behind a translucent layer. An image may hold any colour, so its worst case is
     * assumed: a white and a black pixel, at the image's opacity over the background.
     */
    private fun backdrops(p: CarPalette, v: ThemeVariant): List<Color> {
        val plain = p.backgroundGradient?.map { it.compositeOver(p.background) } ?: listOf(p.background)
        if (v.backgroundImage == null) return plain
        val a = v.backgroundOpacity ?: ThemeImages.DEFAULT_BACKGROUND_OPACITY
        return plain.flatMap { bg -> listOf(Color.White, Color.Black).map { it.copy(alpha = a).compositeOver(bg) } }
    }

    /** Text on each layer over the worst backdrop: 4.5:1. */
    private fun checkLayers(p: CarPalette, backdrops: List<Color>, variant: String): List<ContrastIssue> {
        fun worst(name: String, fill: Color, fgName: String, fg: Color): ContrastIssue? =
            backdrops.mapNotNull { issue(variant, fgName, fg, "surfaces.$name", fill.compositeOver(it), 4.5) }.minByOrNull { it.ratio }
        return listOfNotNull(
            worst("item", p.item, "text", p.text),
            worst("item", p.item, "textSecondary", p.textSecondary),
            worst("panel", p.panel, "text", p.text),
            worst("panel", p.panel, "textSecondary", p.textSecondary),
            worst("bar", p.bar, "text", p.text),
            worst("bar", p.bar, "textSecondary", p.textSecondary),
            worst("control", p.control, "text", p.text),
        )
    }

    private fun issue(variant: String, fgName: String, fg: Color, bgName: String, bg: Color, min: Double): ContrastIssue? {
        val r = ratio(fg, bg)
        return if (r + 1e-9 < min) ContrastIssue(variant, fgName, bgName, r, min) else null
    }
}
