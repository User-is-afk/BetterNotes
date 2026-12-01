package me.myraclez.betternotes.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderTest {
    private val school = Folder("school", "School")
    private val maths = Folder("maths", "maths", parentId = "school")
    private val art = Folder("art", "Art", parentId = "school")
    private val home = Folder("home", "Home")

    private val tree = FolderTree(listOf(school, maths, art, home))

    @Test
    fun childrenAreSortedByNameIgnoringCase() {
        assertEquals(listOf("Home", "School"), tree.children(Folder.TOP_LEVEL).map { it.name })
        assertEquals(listOf("Art", "maths"), tree.children("school").map { it.name })
    }

    @Test
    fun pathGoesFromTheTopDown() {
        assertEquals(listOf("school", "maths"), tree.path("maths").map { it.id })
        assertEquals(emptyList<Folder>(), tree.path(Folder.TOP_LEVEL))
    }

    @Test
    fun unknownFoldersCountAsTopLevel() {
        val orphan = Folder("orphan", "Orphan", parentId = "gone")
        val tree = FolderTree(listOf(orphan))

        assertEquals(listOf(orphan), tree.children(Folder.TOP_LEVEL))
        assertEquals(Folder.TOP_LEVEL, tree.shownFolder("gone"))
        assertEquals("orphan", tree.shownFolder("orphan"))
    }

    @Test
    fun parentLoopIsCutSoNothingDisappears() {
        val a = Folder("a", "A", parentId = "b")
        val b = Folder("b", "B", parentId = "a")
        val tree = FolderTree(listOf(a, b))

        assertEquals(2, tree.flattened().size)
        assertEquals(listOf("A", "B"), tree.children(Folder.TOP_LEVEL).map { it.name })
    }

    @Test
    fun descendantsIncludeEveryLevel() {
        val deep = Folder("deep", "Deep", parentId = "maths")
        val tree = FolderTree(listOf(school, maths, art, home, deep))

        assertEquals(setOf("school", "maths", "art", "deep"), tree.withDescendants("school"))
        assertEquals(listOf(0, 0, 1, 1, 2), tree.flattened().map { it.second }.sorted())
    }

    @Test
    fun folderListRoundTrips() {
        val list = FolderList(listOf(school, maths.copy(createdAtMillis = 99)))
        assertEquals(list, ProtoCodec.decodeFolderList(ProtoCodec.encode(list)))
    }

    @Test
    fun notebooksAtTheTopLevelEncodeExactlyAsBeforeFolders() {
        val meta = NotebookMeta(
            id = "abc", title = "Mathe", createdAtMillis = 1, modifiedAtMillis = 2, coverColor = CoverColors.all[0],
            favorite = true, pages = listOf(PageMeta(id = "p1")), lastOpenedPageIndex = 3, lastOpenedAtMillis = 4,
        )
        // Captured from the encoder before `folderId` existed.
        val before = "0a0361626312054d61746865180120022d4f7d2eff30013a040a02703150035804"

        assertEquals(before, ProtoCodec.encode(meta).joinToString("") { "%02x".format(it) })
        assertEquals(meta, ProtoCodec.decodeNotebookMeta(hex(before)))
        assertEquals("maths", ProtoCodec.decodeNotebookMeta(ProtoCodec.encode(meta.copy(folderId = "maths"))).folderId)
    }

    private fun hex(text: String) = ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test
    fun emptyListEncodesToNothing() {
        assertArrayEquals(ByteArray(0), ProtoCodec.encode(FolderList()))
    }
}
