package com.carmedia.player.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Folder picked by the user through the system picker (ST-08, P02-07): works when the OEM does
 * not expose the USB stick as a volume, as long as DocumentsUI exists. Uses persisted grants.
 */
@Singleton
class SafTreeAdapter @Inject constructor(
    @ApplicationContext private val context: Context,
) : StorageAdapter {
    override val kind = AdapterKind.SAF_TREE

    override fun capabilities(root: ScanRoot): StorageCapabilities {
        val grant = context.contentResolver.persistedUriPermissions.firstOrNull { it.uri.toString() == root.location }
            ?: return StorageCapabilities.NONE
        return when {
            !grant.isReadPermission -> StorageCapabilities.NONE
            grant.isWritePermission -> StorageCapabilities.FULL
            else -> StorageCapabilities.READ_ONLY
        }
    }

    /** Persist the grant for a freshly picked tree; read+write when the provider allows it. */
    fun persist(tree: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(tree, flags) }
            .recoverCatching { context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    fun release(tree: Uri) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.recoverCatching { context.contentResolver.releasePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    override suspend fun enumerate(root: ScanRoot, excluded: List<String>, onBatch: suspend (List<FoundFile>) -> Unit) {
        val tree = Uri.parse(root.location)
        val rootDoc = DocumentsContract.getTreeDocumentId(tree)
        val stack = ArrayDeque<Pair<String, String>>().apply { add(rootDoc to root.basePath) }
        val batch = ArrayList<FoundFile>(StorageAdapter.BATCH)
        var first = true
        while (stack.isNotEmpty()) {
            coroutineContext.ensureActive()
            val (docId, rel) = stack.removeLast()
            val children = withContext(Dispatchers.IO) { listChildren(tree, docId) }
            if (children == null) {
                if (first) throw IOException("Cannot list tree $tree") else continue
            }
            first = false
            if (rel != root.basePath && children.any { it.name == ".nomedia" }) continue
            for (child in children) {
                val childRel = StorageKeys.join(rel, child.name)
                if (child.mime == Document.MIME_TYPE_DIR) {
                    if (!FolderRules.skipDirectory(childRel, child.name, excluded)) stack.add(child.id to childRel)
                    continue
                }
                val type = MediaFormats.typeOf(child.name) ?: continue
                batch += FoundFile(
                    relativePath = childRel,
                    uri = DocumentsContract.buildDocumentUriUsingTree(tree, child.id).toString(),
                    name = child.name,
                    type = type,
                    size = child.size,
                    modifiedAt = child.modified,
                    mimeType = child.mime,
                )
                if (batch.size >= StorageAdapter.BATCH) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) onBatch(batch.toList())
    }

    private data class Child(val id: String, val name: String, val mime: String?, val size: Long, val modified: Long)

    private fun listChildren(tree: Uri, docId: String): List<Child>? {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
        )
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val id = c.getString(0) ?: continue
                        add(
                            Child(
                                id = id,
                                name = c.getString(1) ?: id.substringAfterLast('/'),
                                mime = c.getString(2),
                                size = if (c.isNull(3)) 0 else c.getLong(3),
                                modified = if (c.isNull(4)) 0 else c.getLong(4),
                            ),
                        )
                    }
                }
            }
        }.getOrNull()
    }
}
