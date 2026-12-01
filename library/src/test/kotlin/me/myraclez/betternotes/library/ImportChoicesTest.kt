package me.myraclez.betternotes.library

import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportChoicesTest {
    private val deutsch = notebook("deutsch")
    private val mathe = notebook("mathe")

    private fun notebook(id: String) = NotebookMeta(id = id, title = id, createdAtMillis = 0, modifiedAtMillis = 0, coverColor = 0)

    private fun fromLibrary(pageCount: Int = 24) = ImportChoices(pageCount, "Analyse", PdfImportTarget.NewNotebook("f1"), listOf(mathe, deutsch))

    private fun fromEditor() = ImportChoices(10, "Analyse", PdfImportTarget.AddTo(deutsch.notebookId, currentPage = 3), listOf(mathe, deutsch))

    @Test
    fun fromTheLibraryEveryPageMakesANewNotebook() {
        val choices = fromLibrary()

        assertEquals(ImportChoices.Mode.NEW, choices.mode)
        assertEquals(24, choices.selected.size)
        assertEquals("1–24", choices.rangeText)
        assertEquals("Import 24 pages", choices.confirmLabel)
        assertEquals("f1", choices.folderId)
        assertTrue(choices.canConfirm)
        assertTrue(choices.keepLinks)
    }

    @Test
    fun tappingAPageLeavesItOutAndUpdatesTheRange() {
        val choices = fromLibrary()

        choices.toggle(4)
        choices.toggle(11)

        assertEquals("1–4, 6–11, 13–24", choices.rangeText)
        assertEquals("Import 22 pages", choices.confirmLabel)
        choices.toggle(4)
        assertEquals("1–11, 13–24", choices.rangeText)
    }

    @Test
    fun typingARangeChoosesThosePages() {
        val choices = fromLibrary()

        choices.editRange("1-3, 7")

        assertEquals(setOf(0, 1, 2, 6), choices.selected)
        assertFalse(choices.rangeInvalid)
        assertEquals("Import 4 pages", choices.confirmLabel)
    }

    @Test
    fun anUnreadableRangeKeepsThePagesAndSaysSo() {
        val choices = fromLibrary()
        choices.editRange("1-3")

        choices.editRange("1-")

        assertTrue(choices.rangeInvalid)
        assertEquals(setOf(0, 1, 2), choices.selected)
        assertEquals("1-", choices.rangeText)
        choices.selectAll()
        assertFalse(choices.rangeInvalid)
    }

    @Test
    fun noPagesCannotBeImported() {
        val choices = fromLibrary(pageCount = 1)

        choices.toggle(0)

        assertFalse(choices.canConfirm)
        assertEquals("Import 0 pages", choices.confirmLabel)
    }

    @Test
    fun fromTheEditorPagesGoAfterTheCurrentPage() {
        val choices = fromEditor()

        assertEquals(ImportChoices.Mode.ADD, choices.mode)
        assertEquals(deutsch.notebookId, choices.notebookId)
        assertEquals(ImportChoices.Position.entries, choices.positions)
        assertEquals("After page 4", choices.positionLabel(ImportChoices.Position.AFTER_CURRENT))
        assertEquals(4, choices.insertIndex(pagesInNotebook = 8))
        assertEquals("Add 10 pages", choices.confirmLabel)
    }

    @Test
    fun anotherNotebookOffersOnlyStartAndEnd() {
        val choices = fromEditor()

        choices.chooseNotebook(mathe.notebookId)

        assertEquals(listOf(ImportChoices.Position.START, ImportChoices.Position.END), choices.positions)
        assertEquals(ImportChoices.Position.END, choices.position)
        assertEquals(5, choices.insertIndex(pagesInNotebook = 5))
        choices.position = ImportChoices.Position.START
        assertEquals(0, choices.insertIndex(pagesInNotebook = 5))
    }

    @Test
    fun addingFromTheLibraryDefaultsToTheMostRecentNotebook() {
        val choices = fromLibrary()

        choices.mode = ImportChoices.Mode.ADD

        assertEquals(mathe.notebookId, choices.notebookId)
        assertEquals(ImportChoices.Position.END, choices.position)
        assertEquals("Add 24 pages", choices.confirmLabel)
    }

    @Test
    fun withoutNotebooksNothingCanBeAdded() {
        val choices = ImportChoices(3, "x", PdfImportTarget.NewNotebook(), emptyList())

        choices.mode = ImportChoices.Mode.ADD

        assertFalse(choices.canConfirm)
        assertEquals(null as NotebookId?, choices.notebookId)
    }
}
