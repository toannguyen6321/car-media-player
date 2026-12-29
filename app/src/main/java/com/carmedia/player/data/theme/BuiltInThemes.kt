package com.carmedia.player.data.theme

import androidx.annotation.StringRes
import com.carmedia.player.R
import com.carmedia.player.ui.theme.ThemeImages

/**
 * Default themes, always there from the first install (no delete / restore unless the user
 * imports an override). Dark and Light are the fixed built-in palettes, written here. The others
 * (2026-12-29, user decision) are every theme .zip in design_UI/themes/v2, unpacked by the Gradle
 * task `bundleThemes` into `assets/themes/<id>/` (theme.json + images, docs/10) with
 * `assets/themes/index.txt` listing them; parsed by the same [ThemeCodec] as an imported theme,
 * images read straight from the APK, nothing copied. An imported theme with one of these ids
 * overrides it until "Restore original".
 */
data class BuiltInTheme(
    val spec: ThemeSpec,
    /** Name of Dark / Light; the bundled themes use their theme.json name. */
    @StringRes val name: Int? = null,
    /** Asset folder of a bundled theme, null for Dark / Light. */
    val assetDir: String? = null,
)

object BuiltInThemes {
    /** Folder under assets/ holding the bundled themes. */
    const val ASSET_DIR = "themes"

    /** Lists the bundled theme ids, one per line (written by the `bundleThemes` Gradle task). */
    const val INDEX = "$ASSET_DIR/index.txt"

    /** Shown first, in this order (after Dark and Light); any other bundled theme follows by id. */
    val PREFERRED_ORDER = listOf("sunrise", "sunset", "spring", "summer", "autumn", "winter")

    /** Order of the bundled themes in Settings. */
    fun ordered(ids: Collection<String>): List<String> =
        ids.distinct().sortedWith(compareBy<String>({ PREFERRED_ORDER.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it }))

    private var reader: ((String) -> String)? = null
    private var onError: (String, Throwable) -> Unit = { _, _ -> }

    /**
     * Sets how asset files are read (the app's AssetManager; unit tests read the bundleThemes output).
     * Must run before [all] is first used: `CarMediaApp.onCreate`.
     */
    fun init(read: (String) -> String, onError: (String, Throwable) -> Unit = { _, _ -> }) {
        reader = read
        this.onError = onError
    }

    val all: List<BuiltInTheme> by lazy {
        val read = checkNotNull(reader) { "BuiltInThemes.init not called" }
        val bundled = try {
            read(INDEX).lines().map { it.trim() }.filter { it.isNotEmpty() }
        } catch (e: Exception) {
            onError(INDEX, e)
            emptyList()
        }
        listOf(BuiltInTheme(Dark, R.string.theme_builtin_dark), BuiltInTheme(Light, R.string.theme_builtin_light)) +
            ordered(bundled).mapNotNull { id ->
                val dir = "$ASSET_DIR/$id"
                try {
                    val spec = ThemeCodec.parse(read("$dir/${ThemeCodec.FILE_NAME}"))
                    require(spec.id == id) { "id ${spec.id} in $dir" }
                    BuiltInTheme(spec, assetDir = dir)
                } catch (e: Exception) {
                    // Checked by BuiltInThemesTest; a broken file only hides that theme.
                    onError(id, e)
                    null
                }
            }
    }

    val ids: Set<String> get() = all.mapTo(LinkedHashSet()) { it.spec.id }

    fun find(id: String): BuiltInTheme? = all.firstOrNull { it.spec.id == id }

    /** Images of a bundled theme, as `file:///android_asset/...` URIs Coil reads from the APK. */
    fun images(b: BuiltInTheme, light: Boolean): ThemeImages {
        val dir = b.assetDir ?: return ThemeImages.None
        return ThemeResolver.images(b.spec, light) { path -> "file:///android_asset/$dir/$path" }
    }

    /**
     * The id themes used before the built-ins existed; no theme file may use it. A file with a
     * built-in id is allowed: it overrides that built-in until removed (user decision 2026-12-29).
     */
    const val LEGACY_DEFAULT_ID = "default"
}

private val Dark = ThemeSpec(format = THEME_FORMAT, id = "dark", name = "Dark", nameVi = "Tối", dark = ThemeVariant())
private val Light = ThemeSpec(format = THEME_FORMAT, id = "light", name = "Light", nameVi = "Sáng", light = ThemeVariant())
