package me.myraclez.betternotes.library

import me.myraclez.betternotes.core.model.Folder
import me.myraclez.betternotes.core.model.FolderTree
import me.myraclez.betternotes.core.model.LibrarySort
import me.myraclez.betternotes.core.model.NotebookMeta
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFoldersTest {
    private val tree = FolderTree(listOf(Folder("school", "School"), Folder("maths", "Maths", "school"), Folder("art", "Art", "school")))

    private fun notebook(id: String, folder: String = "", trashed: Boolean = false, favorite: Boolean = false) =
        NotebookMeta(id, id, 0, 0, 0, favorite = favorite, trashedAtMillis = if (trashed) 1 else 0, folderId = folder)

    private val all = listOf(
        notebook("top"),
        notebook("lost", folder = "deleted-folder"),
        notebook("inSchool", folder = "school", favorite = true),
        notebook("inMaths", folder = "maths"),
        notebook("trashedInMaths", folder = "maths", trashed = true),
    )

    private fun ids(section: LibrarySection, folder: String = "") =
        visibleNotebooks(all, section, LibrarySort.NAME, tree, folder).map { it.id }

    @Test
    fun documentsShowOnlyTheOpenFolderAndLostNotebooksAtTheTop() {
        assertEquals(listOf("lost", "top"), ids(LibrarySection.DOCUMENTS))
        assertEquals(listOf("inSchool"), ids(LibrarySection.DOCUMENTS, "school"))
        assertEquals(listOf("inMaths"), ids(LibrarySection.DOCUMENTS, "maths"))
    }

    @Test
    fun otherSectionsIgnoreFolders() {
        assertEquals(listOf("inSchool"), ids(LibrarySection.FAVORITES))
        assertEquals(listOf("trashedInMaths"), ids(LibrarySection.TRASH))
    }

    @Test
    fun folderCountsHoldSubfoldersAndNotebooksButNotTrash() {
        val counts = folderItemCounts(all, tree)

        assertEquals(3, counts["school"]) // Maths, Art and one notebook
        assertEquals(1, counts["maths"])
        assertEquals(null, counts["art"])
    }
}
