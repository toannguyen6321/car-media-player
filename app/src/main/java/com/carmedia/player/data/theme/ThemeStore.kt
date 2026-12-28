package com.carmedia.player.data.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.carmedia.player.core.util.AppLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** An installed theme: its parsed `theme.json` and its folder under files/themes/<id>. */
data class InstalledTheme(val spec: ThemeSpec, val dir: File)

/** A checked theme waiting for the user's OK (replace / low contrast) before [ThemeStore.commit]. */
class PreparedTheme internal constructor(
    val spec: ThemeSpec,
    val issues: List<ContrastIssue>,
    /** The installed theme with the same id, which the import replaces (a built-in id: an earlier override). */
    val replaces: InstalledTheme?,
    internal val staging: File,
)

/**
 * Imported themes (docs/10-THEME-FORMAT.md). A theme is copied into the app's own storage, so it
 * keeps working when the USB stick is removed. The import validates everything (size limits, zip
 * paths, theme.json, images) in a staging folder before anything replaces an installed theme.
 */
@Singleton
class ThemeStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val root = File(context.filesDir, "themes")

    // A few small JSON files: read once, synchronously, so the first frame already has the theme.
    private val _installed = MutableStateFlow(loadAll(cleanUp = true))
    val installed: StateFlow<List<InstalledTheme>> = _installed.asStateFlow()

    fun find(id: String): InstalledTheme? = _installed.value.firstOrNull { it.spec.id == id }

    /** Reads and checks a theme file; throws [ThemeFormatException] (or IOException) when unusable. */
    suspend fun prepare(uri: Uri): PreparedTheme = withContext(Dispatchers.IO) {
        // 2026-12-29 (user decision): a theme file is a plain .zip, easy to edit and re-zip.
        val name = displayName(uri)
        if (name != null && !name.lowercase().endsWith(".zip")) throw ThemeFormatException(ThemeFormatException.Reason.NOT_ZIP, name)
        root.mkdirs()
        val staging = File(root, ".import-${System.nanoTime()}")
        try {
            val raw = File(staging, "raw")
            val files = context.contentResolver.openInputStream(uri)?.use { extract(it, raw) }
                ?: throw ThemeFormatException(ThemeFormatException.Reason.NOT_A_THEME)
            val prefix = themeRoot(files.keys)
            val json = File(raw, prefix + ThemeCodec.FILE_NAME)
            val spec = ThemeCodec.parse(json.readText())
            val out = File(staging, "theme")
            out.mkdirs()
            json.copyTo(File(out, ThemeCodec.FILE_NAME))
            spec.imagePaths.forEach { path -> copyImage(File(raw, prefix + path), File(out, path), path) }
            raw.deleteRecursively()
            PreparedTheme(spec, ThemeContrast.check(spec), find(spec.id), staging)
        } catch (e: Throwable) {
            staging.deleteRecursively()
            throw e
        }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    suspend fun commit(p: PreparedTheme): InstalledTheme = withContext(Dispatchers.IO) {
        val target = File(root, p.spec.id)
        val old = File(root, ".old-${System.nanoTime()}")
        try {
            if (target.exists() && !target.renameTo(old)) target.deleteRecursively()
            val source = File(p.staging, "theme")
            if (!source.renameTo(target)) {
                source.copyRecursively(target, overwrite = true)
            }
        } finally {
            old.deleteRecursively()
            p.staging.deleteRecursively()
        }
        AppLog.i(TAG, "Installed theme ${p.spec.id} (${p.spec.name})")
        reload()
        find(p.spec.id) ?: throw ThemeFormatException(ThemeFormatException.Reason.BAD_JSON, "installed theme unreadable")
    }

    suspend fun discard(p: PreparedTheme) = withContext(Dispatchers.IO) { p.staging.deleteRecursively(); Unit }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        if (id == BuiltInThemes.LEGACY_DEFAULT_ID || ThemePaths.safe(id) != id) return@withContext
        File(root, id).deleteRecursively()
        AppLog.i(TAG, "Deleted theme $id")
        reload()
    }

    private fun reload() { _installed.value = loadAll(cleanUp = false) }

    private fun loadAll(cleanUp: Boolean): List<InstalledTheme> {
        val dirs = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        if (cleanUp) dirs.filter { it.name.startsWith(".") }.forEach { it.deleteRecursively() } // interrupted imports
        return dirs.filterNot { it.name.startsWith(".") }.mapNotNull { dir ->
            try {
                val spec = ThemeCodec.parse(File(dir, ThemeCodec.FILE_NAME).readText())
                if (spec.id != dir.name) null else InstalledTheme(spec, dir)
            } catch (e: Exception) {
                AppLog.w(TAG, "Skipping unreadable theme ${dir.name}: ${e.message}")
                null
            }
        }.sortedBy { it.spec.name.lowercase() }
    }

    /** Unzips theme.json and images only; returns safe path → file. */
    private fun extract(input: InputStream, dest: File): Map<String, File> {
        val files = LinkedHashMap<String, File>()
        var entries = 0
        ZipInputStream(LimitedStream(input, MAX_ZIP_BYTES)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (++entries > MAX_ENTRIES) throw ThemeFormatException(ThemeFormatException.Reason.TOO_LARGE, "entries")
                if (e.isDirectory) continue
                val path = ThemePaths.safe(e.name) ?: throw ThemeFormatException(ThemeFormatException.Reason.UNSAFE_PATH, e.name)
                if (path.startsWith("__MACOSX/")) continue
                val name = path.substringAfterLast('/')
                val isJson = name == ThemeCodec.FILE_NAME
                if (!isJson && name.substringAfterLast('.', "").lowercase() !in ThemeCodec.IMAGE_EXTENSIONS) continue
                val limit = if (isJson) MAX_JSON_BYTES else MAX_IMAGE_BYTES
                val file = File(dest, path)
                file.parentFile?.mkdirs()
                file.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > limit) throw ThemeFormatException(ThemeFormatException.Reason.TOO_LARGE, path)
                        out.write(buf, 0, n)
                    }
                }
                files[path] = file
            }
        }
        if (entries == 0) throw ThemeFormatException(ThemeFormatException.Reason.NOT_A_THEME)
        return files
    }

    /** theme.json at the zip root, or inside exactly one top folder (zipping a folder on Windows). */
    private fun themeRoot(paths: Set<String>): String {
        if (ThemeCodec.FILE_NAME in paths) return ""
        val nested = paths.filter { it.count { c -> c == '/' } == 1 && it.endsWith("/" + ThemeCodec.FILE_NAME) }
        if (nested.size == 1) return nested[0].removeSuffix(ThemeCodec.FILE_NAME)
        throw ThemeFormatException(ThemeFormatException.Reason.NO_THEME_JSON)
    }

    /** Checks an image decodes; wider than [MAX_IMAGE_WIDTH] is scaled down (keeps aspect ratio). */
    private fun copyImage(src: File, dst: File, name: String) {
        if (!src.isFile) throw ThemeFormatException(ThemeFormatException.Reason.BAD_IMAGE, "$name (missing)")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw ThemeFormatException(ThemeFormatException.Reason.BAD_IMAGE, name)
        dst.parentFile?.mkdirs()
        if (bounds.outWidth <= MAX_IMAGE_WIDTH) {
            src.copyTo(dst, overwrite = true)
            return
        }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_IMAGE_WIDTH) sample *= 2
        val decoded = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw ThemeFormatException(ThemeFormatException.Reason.BAD_IMAGE, name)
        val height = (decoded.height * MAX_IMAGE_WIDTH.toFloat() / decoded.width).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, MAX_IMAGE_WIDTH, height, true)
        val png = name.lowercase().endsWith(".png")
        dst.outputStream().use { scaled.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it) }
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
    }

    /** Refuses to read more than [limit] bytes of the (compressed) theme file. */
    private class LimitedStream(input: InputStream, private val limit: Long) : FilterInputStream(input) {
        private var count = 0L
        override fun read(): Int = super.read().also { if (it >= 0) add(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) add(it.toLong()) }
        override fun skip(n: Long): Long = super.skip(n).also { add(it) }
        private fun add(n: Long) {
            count += n
            if (count > limit) throw ThemeFormatException(ThemeFormatException.Reason.TOO_LARGE, "file")
        }
    }

    companion object {
        const val MAX_ZIP_BYTES = 10L * 1024 * 1024
        const val MAX_IMAGE_BYTES = 4L * 1024 * 1024
        const val MAX_JSON_BYTES = 256L * 1024
        const val MAX_ENTRIES = 200
        const val MAX_IMAGE_WIDTH = 1920
        private const val TAG = "Themes"
    }
}
