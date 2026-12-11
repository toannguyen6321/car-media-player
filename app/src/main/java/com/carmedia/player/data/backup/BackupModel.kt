package com.carmedia.player.data.backup

import com.carmedia.player.core.model.MediaType

/*
 * P06-02 (T21): versioned backup of the app's own data — favorites, playlists, history, video
 * bookmarks, excluded folders, settings, language. Never media files or caches, and never SAF
 * tree URIs: a grant from another install/device is not trusted, folders must be picked again.
 *
 * Media are referenced by (storage stable key, volume-relative path), not by row ID, so a restore
 * on a fresh install maps onto whatever the scanner finds (or will find once the USB is plugged).
 */

/** One media reference; lists below point into [Backup.media] by index. */
data class BackupMedia(
    val storageKey: String,
    val path: String,
    val type: MediaType,
    val title: String?,
)

data class BackupFavorite(val media: Int, val addedAt: Long)

data class BackupPlaylist(val name: String, val createdAt: Long, val updatedAt: Long, val items: List<Int>)

data class BackupHistory(val media: Int, val playedAt: Long, val listenedMs: Long)

data class BackupBookmark(val media: Int, val positionMs: Long, val updatedAt: Long)

data class BackupExcluded(val storageKey: String, val path: String)

data class Backup(
    val version: Int = BackupCodec.VERSION,
    val createdAt: Long,
    val appVersion: String,
    val media: List<BackupMedia>,
    val favorites: List<BackupFavorite>,
    val playlists: List<BackupPlaylist>,
    val history: List<BackupHistory>,
    val bookmarks: List<BackupBookmark>,
    val excluded: List<BackupExcluded>,
    /** Settings as stored key → value; unknown keys/values fall back to defaults on restore. */
    val settings: Map<String, String>,
    /** AppCompat language tag; "" = follow the system. */
    val language: String,
)

/** A file that is not a backup we can restore. Nothing has been written when this is thrown. */
class BackupFormatException(val reason: Reason, message: String) : Exception(message) {
    enum class Reason { NOT_A_BACKUP, NEWER_VERSION, CORRUPT }
}
