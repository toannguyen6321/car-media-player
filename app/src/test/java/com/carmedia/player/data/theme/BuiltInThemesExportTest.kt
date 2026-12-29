package com.carmedia.player.data.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * docs/themes/co-san/<id>/theme.json = the built-in themes as files (user request 2026-12-29), so
 * a user can edit one and import it back as an override: Dark / Light written out in full by
 * [ThemeExport], a bundled theme = its assets/themes/<id>/theme.json as is. This test fails when
 * the docs drift from [BuiltInThemes]; regenerate with
 * `CMP_EXPORT_THEMES=1 gradlew testDebugUnitTest --tests "*BuiltInThemesExportTest"`, then
 * re-zip (`docs/themes/co-san/<id>.zip`, a bundled one with its images) and rebuild the guide
 * (`python tools/theme-guide/gen_guide.py`).
 */
class BuiltInThemesExportTest {
    private val dir = File("../docs/themes/co-san")

    @Before fun setUp() = TestThemes.init()

    private fun docFile(b: BuiltInTheme): String =
        b.assetDir?.let { File(TestThemes.assets, "$it/${ThemeCodec.FILE_NAME}").readText().replace("\r\n", "\n") } ?: exported(b)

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
                f.writeText(docFile(b))
            }
            assertTrue("missing $f", f.isFile)
            assertEquals(f.path, docFile(b), f.readText().replace("\r\n", "\n"))
        }
    }
}
