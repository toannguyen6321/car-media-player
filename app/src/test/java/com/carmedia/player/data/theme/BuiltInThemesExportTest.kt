package com.carmedia.player.data.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * docs/themes/co-san/<id>/theme.json = the built-in themes written out in full (user request
 * 2026-12-29), so a user can edit one and import it back as an override. This test fails when
 * the docs drift from [BuiltInThemes]; regenerate with
 * `CMP_EXPORT_THEMES=1 gradlew testDebugUnitTest --tests "*BuiltInThemesExportTest"`, then
 * re-zip (`docs/themes/co-san/<id>.zip`) and rebuild the guide (`python tools/theme-guide/gen_guide.py`).
 */
class BuiltInThemesExportTest {
    private val dir = File("../docs/themes/co-san")

    private fun exported(b: BuiltInTheme) = ThemeExport.toJson(b.spec.copy(author = "Car Media Player", version = "1.0"))

    @Test fun exportLooksTheSameAsTheBuiltIn() {
        BuiltInThemes.all.forEach { b ->
            val back = ThemeCodec.parse(exported(b))
            assertEquals(b.spec.id, back.id)
            for (light in listOf(false, true)) {
                assertEquals("${b.spec.id} light=$light", ThemeResolver.palette(b.spec, light), ThemeResolver.palette(back, light))
            }
            // Full file: every colour and tile written out.
            listOfNotNull(back.dark, back.light).forEach { v ->
                assertEquals(ThemeCodec.COLOR_KEYS.toSet(), v.colors.keys)
                assertEquals(ThemeCodec.TILE_KEYS.toSet(), v.homeTiles.keys)
            }
        }
    }

    @Test fun docsMatchTheBuiltIns() {
        val write = System.getenv("CMP_EXPORT_THEMES") == "1"
        BuiltInThemes.all.forEach { b ->
            val f = File(dir, "${b.spec.id}/theme.json")
            if (write) {
                f.parentFile.mkdirs()
                f.writeText(exported(b))
            }
            assertTrue("missing $f", f.isFile)
            assertEquals(f.path, exported(b), f.readText().replace("\r\n", "\n"))
        }
    }
}
