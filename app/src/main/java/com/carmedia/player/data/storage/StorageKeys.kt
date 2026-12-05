package com.carmedia.player.data.storage

import java.util.Locale

/**
 * Stable storage identity (ST-12, docs/04 "Relationships and identity").
 *
 * The same physical volume gets the same key whichever adapter reads it — File API path,
 * MediaStore volume name or SAF tree document ID — so media IDs, favorites and playlists
 * survive replugging a USB stick and switching adapters. Relative paths are always
 * "dir/sub/file.ext" from the volume root, without a leading slash.
 */
object StorageKeys {
    const val PRIMARY = "primary"
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    fun forVolume(isPrimary: Boolean, uuid: String?, path: String?): String = when {
        isPrimary -> PRIMARY
        !uuid.isNullOrBlank() -> "uuid:" + uuid.uppercase(Locale.ROOT)
        else -> "path:" + (path ?: "unknown")
    }

    /** MediaStore volume names: "external_primary" or the lower-case FAT/exFAT UUID. */
    fun forMediaStoreVolume(volumeName: String): String =
        if (volumeName == "external_primary" || volumeName == "external") PRIMARY
        else "uuid:" + volumeName.uppercase(Locale.ROOT)

    data class TreeLocation(val storageKey: String, val relativePath: String)

    /**
     * Location of a SAF tree. ExternalStorageProvider document IDs are "<volume>:<path>"; other
     * providers (OEM USB apps) use opaque IDs, which get their own storage key.
     */
    fun forTree(authority: String?, treeDocumentId: String): TreeLocation =
        if (authority == EXTERNAL_STORAGE_AUTHORITY && treeDocumentId.contains(':')) {
            val volume = treeDocumentId.substringBefore(':')
            val key = if (volume.equals(PRIMARY, ignoreCase = true)) PRIMARY else "uuid:" + volume.uppercase(Locale.ROOT)
            TreeLocation(key, normalize(treeDocumentId.substringAfter(':')))
        } else {
            TreeLocation("saf:$authority:$treeDocumentId", "")
        }

    fun normalize(relativePath: String): String = relativePath.trim('/').replace(Regex("/+"), "/")

    fun join(parent: String, name: String): String = if (parent.isEmpty()) name else "$parent/$name"

    fun parent(relativePath: String): String = relativePath.substringBeforeLast('/', "")

    /** True if [relativePath] is [prefix] itself or inside it ("" = the whole volume). */
    fun isUnder(relativePath: String, prefix: String): Boolean =
        prefix.isEmpty() || relativePath == prefix || relativePath.startsWith("$prefix/")
}
