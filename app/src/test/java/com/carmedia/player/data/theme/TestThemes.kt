package com.carmedia.player.data.theme

import java.io.File

/**
 * Unit tests run in app/: the bundled themes are read from the `bundleThemes` output (the zips of
 * design_UI/themes/v2, unpacked as in the APK; tests depend on that task).
 */
object TestThemes {
    val assets = File("build/generated/themeAssets")

    fun init() = BuiltInThemes.init(read = { File(assets, it).readText() }, onError = { id, e -> throw AssertionError("bundled theme $id", e) })
}
