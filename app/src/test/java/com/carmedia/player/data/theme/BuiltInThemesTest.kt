package com.carmedia.player.data.theme

import com.carmedia.player.ui.theme.DarkPalette
import com.carmedia.player.ui.theme.LightPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Built-in themes (2026-12-29): Dark/Light fixed, six with a dark + light variant. */
class BuiltInThemesTest {
    @Test fun eightThemesWithReservedIds() {
        val ids = BuiltInThemes.all.map { it.spec.id }
        assertEquals(listOf("dark", "light", "sunrise", "sunset", "spring", "summer", "autumn", "winter"), ids)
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

    @Test fun seasonalThemesHaveBothVariants() {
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
}
