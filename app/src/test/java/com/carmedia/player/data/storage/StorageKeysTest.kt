package com.carmedia.player.data.storage

import com.carmedia.player.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ST-12: one key per physical volume whichever adapter reads it (T14 replug keeps media IDs). */
class StorageKeysTest {

    @Test
    fun sameVolumeSameKeyAcrossAdapters() {
        val fromStorageManager = StorageKeys.forVolume(isPrimary = false, uuid = "1a2b-3c4d", path = "/storage/1A2B-3C4D")
        val fromMediaStore = StorageKeys.forMediaStoreVolume("1a2b-3c4d")
        val fromSaf = StorageKeys.forTree("com.android.externalstorage.documents", "1A2B-3C4D:Music/Rock")
        assertEquals("uuid:1A2B-3C4D", fromStorageManager)
        assertEquals(fromStorageManager, fromMediaStore)
        assertEquals(fromStorageManager, fromSaf.storageKey)
        assertEquals("Music/Rock", fromSaf.relativePath)
    }

    @Test
    fun primaryVolume() {
        assertEquals(StorageKeys.PRIMARY, StorageKeys.forVolume(true, null, "/storage/emulated/0"))
        assertEquals(StorageKeys.PRIMARY, StorageKeys.forMediaStoreVolume("external_primary"))
        val tree = StorageKeys.forTree("com.android.externalstorage.documents", "primary:")
        assertEquals(StorageKeys.PRIMARY, tree.storageKey)
        assertEquals("", tree.relativePath)
    }

    @Test
    fun opaqueProviderGetsOwnKey() {
        val t = StorageKeys.forTree("com.oem.usb", "dev7/root")
        assertEquals("saf:com.oem.usb:dev7/root", t.storageKey)
        assertEquals("", t.relativePath)
    }

    @Test
    fun pathHelpers() {
        assertEquals("a/b/c", StorageKeys.normalize("/a//b/c/"))
        assertEquals("a/x.mp3", StorageKeys.join("a", "x.mp3"))
        assertEquals("x.mp3", StorageKeys.join("", "x.mp3"))
        assertEquals("a/b", StorageKeys.parent("a/b/x.mp3"))
        assertEquals("", StorageKeys.parent("x.mp3"))
        assertTrue(StorageKeys.isUnder("Music/a.mp3", "Music"))
        assertTrue(StorageKeys.isUnder("anything", ""))
        assertFalse(StorageKeys.isUnder("Music2/a.mp3", "Music"))
    }

    @Test
    fun formats() {
        assertEquals(MediaType.AUDIO, MediaFormats.typeOf("Song.FLAC"))
        assertEquals(MediaType.VIDEO, MediaFormats.typeOf("clip.mkv"))
        assertNull(MediaFormats.typeOf("cover.jpg"))
        assertNull(MediaFormats.typeOf("noext"))
    }

    @Test
    fun folderRules() {
        assertTrue(FolderRules.skipDirectory("x/.thumbnails", ".thumbnails", emptyList()))
        assertTrue(FolderRules.skipDirectory("Android", "Android", emptyList()))
        assertTrue(FolderRules.skipDirectory("Music/Rock", "Rock", listOf("Music/Rock")))
        assertFalse(FolderRules.skipDirectory("Music/Rock", "Rock", listOf("Music/Roc")))
    }
}
