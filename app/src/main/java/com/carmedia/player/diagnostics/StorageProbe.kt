package com.carmedia.player.diagnostics

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.storage.VolumeInfo
import java.io.File

/** Storage permissions per API level (docs/03 "Storage adapters"). */
object StoragePermissions {
    val required: Array<String>
        get() = when {
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
            Build.VERSION.SDK_INT >= 30 -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }

    fun granted(context: Context): Map<String, Boolean> = required.associateWith {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

data class VolumeTest(
    val volume: VolumeInfo,
    val rootListable: Boolean?,
    val rootEntries: Int?,
    val rootWritable: Boolean?,
    val appDir: String?,
    val appDirWritable: Boolean?,
    val note: String?,
)

data class SafTest(
    val treeUri: String,
    val persisted: Boolean,
    val childCount: Int?,
    val sampleNames: List<String>,
    val createOk: Boolean?,
    val deleteOk: Boolean?,
    val error: String?,
)

/**
 * P00-07 permission spike: what can this head unit actually read and write, through the File
 * API and through SAF? Writes only a tiny temp file and deletes it again.
 */
object StorageProbe {
    private const val TAG = "StorageProbe"
    private const val PROBE_NAME = ".cmp_probe"

    /** Call off the main thread. */
    fun testVolume(context: Context, volume: VolumeInfo): VolumeTest {
        val notes = mutableListOf<String>()
        var listable: Boolean? = null
        var entries: Int? = null
        var writable: Boolean? = null
        val path = volume.path
        if (path == null) {
            notes += "no filesystem path exposed"
        } else if (volume.isMounted) {
            val root = File(path)
            val children = runCatching { root.list() }.getOrNull()
            listable = children != null
            entries = children?.size
            writable = tryWrite(root, notes)
        }
        val appDir = context.getExternalFilesDirs(null).filterNotNull()
            .firstOrNull { path != null && it.absolutePath.startsWith(path) }
        val appDirWritable = appDir?.let { tryWrite(it, notes) }
        return VolumeTest(volume, listable, entries, writable, appDir?.absolutePath, appDirWritable, notes.joinToString("; ").ifEmpty { null })
            .also { AppLog.i(TAG, "Volume test: $it") }
    }

    private fun tryWrite(dir: File, notes: MutableList<String>): Boolean {
        val f = File(dir, "$PROBE_NAME-${System.currentTimeMillis()}")
        return try {
            f.writeText("ok")
            val ok = f.readText() == "ok"
            if (!f.delete()) notes += "could not delete ${f.absolutePath}"
            ok
        } catch (e: Exception) {
            notes += "${dir.absolutePath}: ${e.javaClass.simpleName} ${e.message ?: ""}".trim()
            false
        }
    }

    /** Call off the main thread. [treeUri] comes from ACTION_OPEN_DOCUMENT_TREE. */
    fun testTree(context: Context, treeUri: Uri): SafTest {
        val cr = context.contentResolver
        var persisted = false
        var childCount: Int? = null
        val names = mutableListOf<String>()
        var createOk: Boolean? = null
        var deleteOk: Boolean? = null
        val result = runCatching {
            runCatching {
                cr.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                persisted = true
            }.onFailure { AppLog.w(TAG, "persist grant failed", it) }

            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            cr.query(children, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                childCount = c.count
                while (c.moveToNext() && names.size < 10) names += c.getString(0)
            }

            val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val created = DocumentsContract.createDocument(cr, parent, "application/octet-stream", PROBE_NAME)
            createOk = created != null
            if (created != null) {
                cr.openOutputStream(created)?.use { it.write("ok".toByteArray()) }
                deleteOk = DocumentsContract.deleteDocument(cr, created)
            }
        }
        return SafTest(
            treeUri = treeUri.toString(),
            persisted = persisted,
            childCount = childCount,
            sampleNames = names,
            createOk = createOk,
            deleteOk = deleteOk,
            error = result.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" },
        ).also { AppLog.i(TAG, "SAF test: $it") }
    }

    private val TEST_EXTENSIONS = listOf("mp3", "mp4", "m4a", "flac", "wav", "ogg")

    /**
     * Fallback when the head unit has no DocumentsUI picker: walk mounted volumes with the File
     * API and pick one file per required extension (T05 set). Bounded so it stays quick.
     */
    fun findSampleFiles(volumes: List<VolumeInfo>, maxEntries: Int = 20_000, maxDepth: Int = 6): List<File> {
        val found = linkedMapOf<String, File>()
        var visited = 0
        fun walk(dir: File, depth: Int) {
            if (depth > maxDepth || visited > maxEntries || found.size == TEST_EXTENSIONS.size) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (f in children.sortedBy { it.name }) {
                if (++visited > maxEntries) return
                if (f.isDirectory) {
                    if (!f.name.startsWith(".") && f.name != "Android") walk(f, depth + 1)
                } else {
                    val ext = f.extension.lowercase()
                    if (ext in TEST_EXTENSIONS && ext !in found) found[ext] = f
                }
                if (found.size == TEST_EXTENSIONS.size) return
            }
        }
        // Removable media first: that is where the user's music lives.
        volumes.filter { it.isMounted && it.path != null }.sortedBy { it.isPrimary }.forEach { walk(File(it.path!!), 0) }
        return TEST_EXTENSIONS.mapNotNull { found[it] }
    }
}
