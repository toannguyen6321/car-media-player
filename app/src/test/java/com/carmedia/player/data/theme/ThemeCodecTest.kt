package com.carmedia.player.data.theme

import androidx.compose.ui.graphics.Color
import com.carmedia.player.data.backup.SettingsBackup
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.ui.theme.DarkPalette
import com.carmedia.player.ui.theme.DefaultHeroHills
import com.carmedia.player.ui.theme.LightPalette
import com.carmedia.player.ui.theme.NeutralHeroHills
import com.carmedia.player.ui.theme.ThemeImages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Importable themes (2026-12-28, docs/10-THEME-FORMAT.md). */
class ThemeCodecTest {
    @get:Rule val tmp = TemporaryFolder()

    private val minimal = """{ "format": 1, "id": "gold", "name": "Gold", "dark": { "colors": { "primary": "#E0B030" } } }"""

    private fun reason(json: String): ThemeFormatException.Reason? = try {
        ThemeCodec.parse(json); null
    } catch (e: ThemeFormatException) {
        e.reason
    }

    @Test fun minimalThemeKeepsDefaultsForEverythingElse() {
        val spec = ThemeCodec.parse(minimal)
        assertEquals("gold", spec.id)
        assertNull(spec.light)
        val p = ThemeResolver.palette(spec, light = false)
        assertEquals(Color(0xFFE0B030), p.primary)
        assertEquals(DarkPalette.copy(primary = Color(0xFFE0B030)), p)
    }

    @Test fun singleVariantIsUsedInBothModes() {
        val spec = ThemeCodec.parse(minimal)
        assertEquals(Color(0xFFE0B030), ThemeResolver.palette(spec, light = true).primary)
        assertFalse(ThemeResolver.palette(spec, light = true).isLight)
    }

    @Test fun bothVariantsFollowTheMode() {
        val spec = ThemeCodec.parse(
            """{ "format": 1, "id": "duo", "name": "Duo",
                 "dark": { "colors": { "primary": "#111111" } },
                 "light": { "colors": { "primary": "#222222" } } }""",
        )
        assertEquals(Color(0xFF111111), ThemeResolver.palette(spec, false).primary)
        assertEquals(Color(0xFF222222), ThemeResolver.palette(spec, true).primary)
        assertTrue(ThemeResolver.palette(spec, true).isLight)
        // Light variant falls back to the light palette for unset colours.
        assertEquals(LightPalette.text, ThemeResolver.palette(spec, true).text)
    }

    @Test fun isLightComesFromTheBackgroundColour() {
        val spec = ThemeCodec.parse("""{ "format": 1, "id": "paper", "name": "Paper", "dark": { "colors": { "background": "#F5F5F0" } } }""")
        assertTrue(ThemeResolver.palette(spec, false).isLight)
    }

    @Test fun fullVariantParsesTilesGradientAndImages() {
        val spec = ThemeCodec.parse(
            """{ "format": 1, "id": "full-1", "name": "Full", "name_vi": "Đầy đủ", "author": "A", "version": "2.0",
                 "dark": {
                   "colors": { "onPrimary": "#000000", "folder": "#80FFCC00", "videoFile": "#abcdef" },
                   "homeTiles": { "video": ["#010203", "#040506"], "stats": ["#0A0B0C"] },
                   "heroGradient": ["#000001", "#000002", "#000003"],
                   "images": { "hero": "img/hero.jpg", "background": "./bg.PNG", "backgroundDim": 0.4 } } }""",
        )
        assertEquals("Đầy đủ", spec.displayName(vietnamese = true))
        assertEquals("Full", spec.displayName(vietnamese = false))
        val p = ThemeResolver.palette(spec, false)
        assertEquals(Color.Black, p.onPrimary)
        assertEquals(Color(0x80FFCC00), p.folder)
        assertEquals(Color(0xFFABCDEF), p.videoFile)
        assertEquals(Color(0xFF010203), p.homeTiles.video.from)
        assertEquals(Color(0xFF040506), p.homeTiles.video.to)
        assertEquals(Color(0xFF0A0B0C), p.homeTiles.stats.to)
        assertEquals(DarkPalette.homeTiles.audio, p.homeTiles.audio)
        assertEquals(3, p.heroGradient.size)
        assertEquals(NeutralHeroHills, p.heroHills)
        assertEquals(setOf("img/hero.jpg", "bg.PNG"), spec.imagePaths)
    }

    @Test fun builtInHeroKeepsItsHills() {
        assertEquals(DefaultHeroHills, ThemeResolver.palette(ThemeCodec.parse(minimal), false).heroHills)
    }

    @Test fun imagesResolveOnlyExistingFiles() {
        val dir = tmp.newFolder("t")
        java.io.File(dir, "hero.jpg").writeBytes(byteArrayOf(1))
        val spec = ThemeCodec.parse(
            """{ "format": 1, "id": "img", "name": "I", "dark": { "images": { "hero": "hero.jpg", "background": "missing.jpg" } } }""",
        )
        val images = ThemeResolver.images(spec, false, dir)
        assertEquals(java.io.File(dir, "hero.jpg"), images.hero)
        assertNull(images.background)
        assertEquals(ThemeImages.DEFAULT_BACKGROUND_DIM, images.backgroundDim)
    }

    @Test fun unknownKeysAreIgnored() {
        val spec = ThemeCodec.parse(
            """{ "format": 1, "id": "future", "name": "F", "extra": 1,
                 "dark": { "colors": { "primary": "#123456", "sparkle": "not a colour" }, "wallpaper3d": {} } }""",
        )
        assertEquals(Color(0xFF123456), ThemeResolver.palette(spec, false).primary)
    }

    @Test fun requiredFieldsAndFormat() {
        assertEquals(ThemeFormatException.Reason.BAD_JSON, reason("{ not json"))
        assertEquals(ThemeFormatException.Reason.MISSING_FIELD, reason("""{ "id": "abc", "name": "A", "dark": {} }"""))
        assertEquals(ThemeFormatException.Reason.MISSING_FIELD, reason("""{ "format": 1, "name": "A", "dark": {} }"""))
        assertEquals(ThemeFormatException.Reason.MISSING_FIELD, reason("""{ "format": 1, "id": "abc", "dark": {} }"""))
        assertEquals(ThemeFormatException.Reason.MISSING_FIELD, reason("""{ "format": 1, "id": "abc", "name": "A" }"""))
        assertEquals(ThemeFormatException.Reason.NEWER_FORMAT, reason("""{ "format": 2, "id": "abc", "name": "A", "dark": {} }"""))
        assertEquals(ThemeFormatException.Reason.BAD_VALUE, reason("""{ "format": "1", "id": "abc", "name": "A", "dark": {} }"""))
        assertNull(reason("\uFEFF" + minimal))
    }

    @Test fun idRules() {
        listOf("ab", "Upper", "has space", "x".repeat(41), "default", "a/b").forEach { id ->
            assertEquals(id, ThemeFormatException.Reason.BAD_ID, reason("""{ "format": 1, "id": "$id", "name": "A", "dark": {} }"""))
        }
        assertNull(reason("""{ "format": 1, "id": "ok-1", "name": "A", "dark": {} }"""))
        // A built-in id is allowed: the file overrides that built-in (2026-12-29).
        assertNull(reason("""{ "format": 1, "id": "autumn", "name": "A", "dark": {} }"""))
    }

    @Test fun badColoursAndValuesAreRejected() {
        listOf("\"E0B030\"", "\"#E0B03\"", "\"#GGGGGG\"", "123", "\"#E0B0301\"").forEach { v ->
            assertEquals(v, ThemeFormatException.Reason.BAD_COLOR, reason("""{ "format": 1, "id": "abc", "name": "A", "dark": { "colors": { "text": $v } } }"""))
        }
        assertEquals(ThemeFormatException.Reason.BAD_COLOR, reason("""{ "format": 1, "id": "abc", "name": "A", "dark": { "homeTiles": { "video": ["#000000", "#000000", "#000000"] } } }"""))
        assertEquals(ThemeFormatException.Reason.BAD_COLOR, reason("""{ "format": 1, "id": "abc", "name": "A", "dark": { "heroGradient": ["#000000"] } }"""))
        assertEquals(ThemeFormatException.Reason.BAD_VALUE, reason("""{ "format": 1, "id": "abc", "name": "A", "dark": { "images": { "backgroundDim": 0.95 } } }"""))
        assertEquals(ThemeFormatException.Reason.BAD_IMAGE, reason("""{ "format": 1, "id": "abc", "name": "A", "dark": { "images": { "hero": "hero.gif" } } }"""))
        assertEquals(ThemeFormatException.Reason.UNSAFE_PATH, reason("""{ "format": 1, "id": "abc", "name": "A", "dark": { "images": { "hero": "../hero.jpg" } } }"""))
    }

    @Test fun zipPathsCannotLeaveTheThemeFolder() {
        assertEquals("a/b.jpg", ThemePaths.safe("a/b.jpg"))
        assertEquals("a/b.jpg", ThemePaths.safe("./a\\b.jpg"))
        assertEquals("theme.json", ThemePaths.safe("theme.json"))
        listOf("", "/etc/x", "../x", "a/../../x", "C:\\x", "a/..", "x\u0000.jpg").forEach { assertNull(it, ThemePaths.safe(it)) }
    }

    @Test fun builtInPalettesPassTheContrastCheck() {
        assertTrue(ThemeContrast.check(DarkPalette, "dark").toString(), ThemeContrast.check(DarkPalette, "dark").isEmpty())
        assertTrue(ThemeContrast.check(LightPalette, "light").toString(), ThemeContrast.check(LightPalette, "light").isEmpty())
    }

    @Test fun lowContrastIsReportedPerVariant() {
        val spec = ThemeCodec.parse(
            """{ "format": 1, "id": "grey", "name": "G",
                 "dark": { "colors": { "text": "#333333", "background": "#222222", "surface": "#222222" } },
                 "light": { "colors": { "primary": "#FFFF66" } } }""",
        )
        val issues = ThemeContrast.check(spec)
        assertTrue(issues.any { it.variant == "dark" && it.foreground == "text" && it.background == "background" })
        assertTrue(issues.any { it.variant == "light" && it.foreground == "onPrimary" && it.minimum == 3.0 })
        assertEquals(21.0, ThemeContrast.ratio(Color.Black, Color.White), 0.01)
        assertEquals(1.0, ThemeContrast.ratio(Color.Red, Color.Red), 0.0001)
    }

    @Test fun parseColorForms() {
        assertEquals(Color(0xFFE0B030), ThemeCodec.parseColor("#e0b030"))
        assertEquals(Color(0x40E0B030), ThemeCodec.parseColor(" #40E0B030 "))
        assertNull(ThemeCodec.parseColor("rgb(1,2,3)"))
    }

    @Test fun backupKeepsOnlyTheThemeId() {
        val m = SettingsBackup.toMap(AppSettings(themeId = "gold"))
        assertEquals("gold", m["themeId"])
        assertEquals("gold", SettingsBackup.fromMap(m).themeId)
        assertEquals(DEFAULT_THEME_ID, SettingsBackup.fromMap(m + ("themeId" to "../x")).themeId)
        assertEquals(DEFAULT_THEME_ID, SettingsBackup.fromMap(emptyMap()).themeId)
    }

}
