package com.carmedia.player.data.theme

import com.carmedia.player.ui.theme.DarkPalette
import com.carmedia.player.ui.theme.LightPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** Built-in themes (2026-12-29): Dark/Light fixed, the bundled asset themes with a dark + light variant. */
class BuiltInThemesTest {
    @Before fun setUp() = TestThemes.init()

    @Test fun darkLightThenEveryBundledTheme() {
        val ids = BuiltInThemes.all.map { it.spec.id }
        // design_UI/themes/v2: 10 themes (user decision 2026-12-29), seasons first.
        assertEquals(12, ids.size)
        assertEquals(listOf("dark", "light", "sunrise", "sunset", "spring", "summer", "autumn", "winter"), ids.take(8))
        assertEquals(ids.drop(8).sorted(), ids.drop(8))
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(BuiltInThemes.ids, ids.toSet())
        assertNull(BuiltInThemes.find("my-theme"))
        assertFalse(BuiltInThemes.LEGACY_DEFAULT_ID in ids)
        assertEquals("dark", DEFAULT_THEME_ID)
        assertNotNull(BuiltInThemes.find(DEFAULT_THEME_ID))
    }

    @Test fun darkAndLightAreTheFixedBuiltInPalettes() {
        val dark = BuiltInThemes.find("dark")!!.spec
        val light = BuiltInThemes.find("light")!!.spec
        assertNull(dark.light)
        assertNull(light.dark)
        assertEquals(DarkPalette, ThemeResolver.palette(dark, light = true))
        assertEquals(LightPalette, ThemeResolver.palette(light, light = false))
    }

    @Test fun orderPutsSeasonsFirstThenById() {
        assertEquals(listOf("spring", "winter", "aaa", "zzz"), BuiltInThemes.ordered(listOf("zzz", "winter", "aaa", "spring", "aaa")))
    }

    /** Every image a bundled theme names is in its asset folder, decodes and fits the import limits. */
    @Test fun bundledImagesExist() {
        BuiltInThemes.all.drop(2).forEach { b ->
            val dir = File(TestThemes.assets, b.assetDir!!)
            val paths = listOfNotNull(b.spec.dark, b.spec.light).flatMap { it.imagePaths }.toSet()
            assertTrue(b.spec.id, paths.isNotEmpty())
            paths.forEach { path ->
                val f = File(dir, path)
                assertTrue("$f", f.isFile && f.length() <= ThemeStore.MAX_IMAGE_BYTES)
                val width = webpWidth(f.readBytes())
                assertTrue("$f width $width", width in 1..ThemeStore.MAX_IMAGE_WIDTH)
            }
            val images = BuiltInThemes.images(b, light = false)
            assertEquals("file:///android_asset/${b.assetDir}/" + b.spec.dark!!.backgroundImage, images.background)
        }
        assertEquals(com.carmedia.player.ui.theme.ThemeImages.None, BuiltInThemes.images(BuiltInThemes.find("dark")!!, light = false))
    }

    @Test fun bundledThemesHaveBothVariants() {
        BuiltInThemes.all.drop(2).forEach { b ->
            assertNotNull(b.spec.id, b.spec.dark)
            assertNotNull(b.spec.id, b.spec.light)
            assertFalse(b.spec.id, ThemeResolver.palette(b.spec, light = false).isLight)
            assertTrue(b.spec.id, ThemeResolver.palette(b.spec, light = true).isLight)
        }
    }

    @Test fun everyBuiltInVariantPassesTheContrastCheck() {
        BuiltInThemes.all.forEach { b ->
            val issues = ThemeContrast.check(b.spec)
            assertTrue("${b.spec.id}: $issues", issues.isEmpty())
        }
    }

    /** Width from a WebP header (lossy VP8, lossless VP8L or extended VP8X); -1 if not WebP. */
    private fun webpWidth(b: ByteArray): Int {
        fun u(i: Int) = b[i].toInt() and 0xFF
        if (b.size < 30 || String(b, 0, 4) != "RIFF" || String(b, 8, 4) != "WEBP") return -1
        return when (String(b, 12, 4)) {
            "VP8 " -> (u(26) or (u(27) shl 8)) and 0x3FFF
            "VP8L" -> 1 + (u(21) or ((u(22) and 0x3F) shl 8))
            "VP8X" -> 1 + (u(24) or (u(25) shl 8) or (u(26) shl 16))
            else -> -1
        }
    }
}
