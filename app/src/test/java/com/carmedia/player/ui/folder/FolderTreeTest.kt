package com.carmedia.player.ui.folder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderTreeTest {
    private val tree = FolderTree.build(mapOf("Music/Tre" to 3, "Music/Tru Tinh" to 2, "Music" to 1, "Video/Phim/2024" to 4, "" to 5))

    @Test fun totalsIncludeSubtree() {
        assertEquals(15, tree.root.total)
        assertEquals(5, tree.root.direct)
        assertEquals(6, tree["Music"]!!.total)
        assertEquals(1, tree["Music"]!!.direct)
    }

    @Test fun intermediateFoldersExistWithoutDirectMedia() {
        val phim = tree["Video/Phim"]!!
        assertEquals(0, phim.direct)
        assertEquals(4, phim.total)
        assertEquals(listOf("Video/Phim/2024"), phim.children)
    }

    @Test fun childrenSortedCaseInsensitive() {
        assertEquals(listOf("Music", "Video"), tree.root.children)
        assertEquals(listOf("Music/Tre", "Music/Tru Tinh"), tree["Music"]!!.children)
        assertNull(tree["Nope"])
    }

    @Test fun pathHelpers() {
        assertEquals(listOf("", "a", "a/b", "a/b/c"), FolderTree.chain("a/b/c"))
        assertEquals(listOf(""), FolderTree.chain(""))
        assertEquals("a/b", FolderTree.parent("a/b/c"))
        assertEquals("", FolderTree.parent("a"))
        assertEquals("c", FolderTree.name("a/b/c"))
    }
}
