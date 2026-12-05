package com.carmedia.player.data.fileops

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale

/** One file or folder; [path] is relative to the volume, like media_items.relative_path. */
data class FsEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedAt: Long,
    val uri: String,
)

/**
 * A browsable/writable part of one storage for the file manager (P04-06/07): a whole volume
 * (File API) or a folder the user picked (SAF). Every path is volume-relative and must be
 * inside [basePath]. Operations throw [IOException] on failure; nothing is ever overwritten.
 */
interface FsRoot {
    val storageId: Long
    val basePath: String
    val writable: Boolean

    /** Children of a folder, or null if it can't be read. */
    fun list(path: String): List<FsEntry>?
    fun stat(path: String): FsEntry?
    fun exists(path: String): Boolean = stat(path) != null

    fun mkdir(parent: String, name: String): FsEntry
    fun rename(path: String, newName: String): FsEntry

    /** Same-root move without copying, or null when the provider can't (then copy + delete). */
    fun moveInside(path: String, newParent: String, newName: String): FsEntry?

    /** Deletes a file or a whole folder tree. */
    fun delete(path: String)

    fun openRead(path: String): InputStream

    /** Creates a new, empty file (fails if the name is taken). */
    fun createFile(parent: String, name: String): FsEntry
    fun openWrite(entry: FsEntry): OutputStream

    /** Free / total bytes of the volume, null if unknown. */
    fun freeBytes(): Long?
    fun totalBytes(): Long?

    fun contains(path: String): Boolean = FileNames.isSameOrUnder(path, basePath)

    /** Same physical volume and same mechanism: rename/move can stay inside. */
    fun sameRootAs(other: FsRoot): Boolean
}

/** API 28/29 with READ/WRITE_EXTERNAL_STORAGE (ST-02): plain java.io on the mount path. */
class FileApiFs(
    override val storageId: Long,
    private val mountPath: String,
    override val basePath: String = "",
) : FsRoot {
    private val volume = File(mountPath)
    private fun file(path: String) = if (path.isEmpty()) volume else File(volume, path)

    override val writable: Boolean get() = file(basePath).canWrite()

    private fun entry(path: String, f: File) = FsEntry(
        path = path,
        name = f.name,
        isDirectory = f.isDirectory,
        size = if (f.isDirectory) 0 else f.length(),
        modifiedAt = f.lastModified(),
        uri = Uri.fromFile(f).toString(),
    )

    override fun list(path: String): List<FsEntry>? =
        file(path).listFiles()?.map { entry(FileNames.join(path, it.name), it) }

    override fun stat(path: String): FsEntry? = file(path).takeIf { it.exists() }?.let { entry(path, it) }

    override fun mkdir(parent: String, name: String): FsEntry {
        val path = FileNames.join(parent, name)
        val f = file(path)
        if (f.exists()) throw IOException("Exists: $path")
        if (!f.mkdir()) throw IOException("mkdir failed: $path")
        return entry(path, f)
    }

    override fun rename(path: String, newName: String): FsEntry {
        val src = file(path)
        val newPath = FileNames.join(FileNames.parent(path), newName)
        val dst = file(newPath)
        // Case-only rename on FAT: target "exists" because it is the same file.
        val caseOnly = newName.equals(src.name, ignoreCase = true)
        if (dst.exists() && !caseOnly) throw IOException("Exists: $newPath")
        if (!src.renameTo(dst)) throw IOException("rename failed: $path")
        return entry(newPath, dst)
    }

    override fun moveInside(path: String, newParent: String, newName: String): FsEntry? {
        val src = file(path)
        val newPath = FileNames.join(newParent, newName)
        val dst = file(newPath)
        if (dst.exists()) throw IOException("Exists: $newPath")
        return if (src.renameTo(dst)) entry(newPath, dst) else null
    }

    override fun delete(path: String) {
        val f = file(path)
        if (!f.exists()) return
        if (!f.deleteRecursively() || f.exists()) throw IOException("delete failed: $path")
    }

    override fun openRead(path: String): InputStream = FileInputStream(file(path))

    override fun createFile(parent: String, name: String): FsEntry {
        val path = FileNames.join(parent, name)
        val f = file(path)
        if (!f.createNewFile()) throw IOException("Exists or not writable: $path")
        return entry(path, f)
    }

    override fun openWrite(entry: FsEntry): OutputStream = FileOutputStream(file(entry.path))

    override fun freeBytes(): Long? = runCatching { volume.usableSpace }.getOrNull()?.takeIf { volume.totalSpace > 0 }
    override fun totalBytes(): Long? = runCatching { volume.totalSpace }.getOrNull()?.takeIf { it > 0 }

    override fun sameRootAs(other: FsRoot): Boolean = other is FileApiFs && other.mountPath == mountPath
}

/**
 * A folder picked through the system picker (ST-08): works when the OEM hides USB as a volume.
 * Paths are resolved by walking child documents by name from the tree root.
 */
class SafFs(
    private val context: Context,
    override val storageId: Long,
    private val tree: Uri,
    override val basePath: String,
    private val canWrite: Boolean,
    /** Mount path if known, for free/total space only. */
    private val mountPath: String?,
) : FsRoot {
    private val resolver get() = context.contentResolver
    private val rootDoc: String = DocumentsContract.getTreeDocumentId(tree)

    override val writable: Boolean get() = canWrite

    private data class Doc(val id: String, val name: String, val mime: String?, val size: Long, val modified: Long, val flags: Int) {
        val isDir get() = mime == Document.MIME_TYPE_DIR
    }

    private fun docUri(id: String) = DocumentsContract.buildDocumentUriUsingTree(tree, id)

    private fun children(docId: String): List<Doc>? {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS,
        )
        return runCatching {
            resolver.query(uri, projection, null, null, null)?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val id = c.getString(0) ?: continue
                        add(
                            Doc(
                                id, c.getString(1) ?: id.substringAfterLast('/'), c.getString(2),
                                if (c.isNull(3)) 0 else c.getLong(3), if (c.isNull(4)) 0 else c.getLong(4), if (c.isNull(5)) 0 else c.getInt(5),
                            ),
                        )
                    }
                }
            }
        }.getOrNull()
    }

    private fun query(docId: String): Doc? {
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS,
        )
        return runCatching {
            resolver.query(docUri(docId), projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) null else Doc(
                    docId, c.getString(1) ?: docId, c.getString(2),
                    if (c.isNull(3)) 0 else c.getLong(3), if (c.isNull(4)) 0 else c.getLong(4), if (c.isNull(5)) 0 else c.getInt(5),
                )
            }
        }.getOrNull()
    }

    /** Document ID of [path], walking by display name below the tree root. */
    private fun resolve(path: String): Doc? {
        if (!contains(path)) return null
        var doc = query(rootDoc) ?: return null
        val rest = if (basePath.isEmpty()) path else path.removePrefix(basePath).trimStart('/')
        if (rest.isEmpty()) return doc
        for (part in rest.split('/')) {
            doc = children(doc.id)?.firstOrNull { it.name == part } ?: return null
        }
        return doc
    }

    private fun require(path: String): Doc = resolve(path) ?: throw IOException("Not found: $path")

    private fun entry(path: String, d: Doc) = FsEntry(path, d.name, d.isDir, if (d.isDir) 0 else d.size, d.modified, docUri(d.id).toString())

    override fun list(path: String): List<FsEntry>? {
        val dir = resolve(path) ?: return null
        return children(dir.id)?.map { entry(FileNames.join(path, it.name), it) }
    }

    override fun stat(path: String): FsEntry? = resolve(path)?.let { entry(path, it) }

    override fun mkdir(parent: String, name: String): FsEntry {
        val p = require(parent)
        if (children(p.id)?.any { it.name == name } == true) throw IOException("Exists: $name")
        val uri = DocumentsContract.createDocument(resolver, docUri(p.id), Document.MIME_TYPE_DIR, name)
            ?: throw IOException("mkdir failed: $name")
        // Providers may adjust the name ("name (1)"): report what was really created.
        val path = FileNames.join(parent, displayName(uri) ?: name)
        return stat(path) ?: throw IOException("mkdir failed: $name")
    }

    override fun rename(path: String, newName: String): FsEntry {
        val d = require(path)
        val parent = FileNames.parent(path)
        if (!newName.equals(d.name, ignoreCase = true) && children(require(parent).id)?.any { it.name == newName } == true) {
            throw IOException("Exists: $newName")
        }
        val uri = DocumentsContract.renameDocument(resolver, docUri(d.id), newName) ?: throw IOException("rename failed: $path")
        val realName = displayName(uri) ?: newName
        if (realName != newName) {
            // The provider picked another name: undo, never leave an unexpected name behind.
            runCatching { DocumentsContract.renameDocument(resolver, uri, d.name) }
            throw IOException("Provider renamed to $realName")
        }
        return stat(FileNames.join(parent, newName)) ?: throw IOException("rename failed: $path")
    }

    override fun moveInside(path: String, newParent: String, newName: String): FsEntry? {
        val d = require(path)
        if (d.flags and Document.FLAG_SUPPORTS_MOVE == 0) return null
        val src = require(FileNames.parent(path))
        val dst = require(newParent)
        val siblings = children(dst.id).orEmpty().map { it.name }
        if (newName in siblings || d.name in siblings) return null // let copy + delete pick the name safely
        val moved = runCatching { DocumentsContract.moveDocument(resolver, docUri(d.id), docUri(src.id), docUri(dst.id)) }.getOrNull()
            ?: return null
        val name = displayName(moved) ?: d.name
        val movedPath = FileNames.join(newParent, name)
        return if (name == newName) stat(movedPath) else rename(movedPath, newName)
    }

    override fun delete(path: String) {
        val d = resolve(path) ?: return
        if (!DocumentsContract.deleteDocument(resolver, docUri(d.id))) throw IOException("delete failed: $path")
    }

    override fun openRead(path: String): InputStream =
        resolver.openInputStream(docUri(require(path).id)) ?: throw IOException("Cannot read: $path")

    override fun createFile(parent: String, name: String): FsEntry {
        val p = require(parent)
        if (children(p.id)?.any { it.name == name } == true) throw IOException("Exists: $name")
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        val uri = DocumentsContract.createDocument(resolver, docUri(p.id), mime, name) ?: throw IOException("create failed: $name")
        val real = displayName(uri) ?: name
        if (real != name) {
            runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            throw IOException("Provider named the file $real")
        }
        return stat(FileNames.join(parent, name)) ?: throw IOException("create failed: $name")
    }

    override fun openWrite(entry: FsEntry): OutputStream =
        resolver.openOutputStream(Uri.parse(entry.uri), "w") ?: throw IOException("Cannot write: ${entry.path}")

    private fun displayName(uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    override fun freeBytes(): Long? = mountPath?.let { p -> runCatching { StatFs(p).availableBytes }.getOrNull() }
    override fun totalBytes(): Long? = mountPath?.let { p -> runCatching { StatFs(p).totalBytes }.getOrNull() }

    override fun sameRootAs(other: FsRoot): Boolean = other is SafFs && other.tree == tree
}
