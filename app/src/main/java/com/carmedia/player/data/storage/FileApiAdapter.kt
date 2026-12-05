package com.carmedia.player.data.storage

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Plain java.io walk of a mounted volume. Primary adapter on Android 9/10 (legacy storage with
 * READ/WRITE_EXTERNAL_STORAGE), where USB sticks usually appear as /storage/<UUID>.
 */
@Singleton
class FileApiAdapter @Inject constructor() : StorageAdapter {
    override val kind = AdapterKind.FILE_API

    override fun capabilities(root: ScanRoot): StorageCapabilities {
        val dir = File(root.location, root.basePath)
        return when {
            !dir.canRead() -> StorageCapabilities.NONE
            dir.canWrite() -> StorageCapabilities.FULL
            else -> StorageCapabilities.READ_ONLY
        }
    }

    override suspend fun enumerate(root: ScanRoot, excluded: List<String>, onBatch: suspend (List<FoundFile>) -> Unit) {
        val volumeRoot = File(root.location)
        val start = File(volumeRoot, root.basePath)
        if (!start.isDirectory || !start.canRead()) throw IOException("Not readable: ${start.path}")

        val stack = ArrayDeque<Pair<File, String>>().apply { add(start to root.basePath) }
        val visited = HashSet<String>()
        val batch = ArrayList<FoundFile>(StorageAdapter.BATCH)
        while (stack.isNotEmpty()) {
            coroutineContext.ensureActive()
            val (dir, rel) = stack.removeLast()
            // Guard against symlink loops.
            val canonical = withContext(Dispatchers.IO) { runCatching { dir.canonicalPath }.getOrDefault(dir.path) }
            if (!visited.add(canonical)) continue
            val children = withContext(Dispatchers.IO) { dir.listFiles() }
                ?: if (dir == start) throw IOException("Cannot list ${dir.path}") else continue
            if (dir != start && children.any { it.name == ".nomedia" }) continue
            for (f in children) {
                val childRel = StorageKeys.join(rel, f.name)
                if (f.isDirectory) {
                    if (!FolderRules.skipDirectory(childRel, f.name, excluded)) stack.add(f to childRel)
                    continue
                }
                val type = MediaFormats.typeOf(f.name) ?: continue
                batch += FoundFile(
                    relativePath = childRel,
                    uri = Uri.fromFile(f).toString(),
                    name = f.name,
                    type = type,
                    size = f.length(),
                    modifiedAt = f.lastModified(),
                )
                if (batch.size >= StorageAdapter.BATCH) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
        }
        if (batch.isNotEmpty()) onBatch(batch.toList())
    }
}
