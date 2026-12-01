package me.myraclez.betternotes.core.storage

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageMeta
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Notebooks made from imported pages (M2-T5). */
class ImportedNotebookTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val store by lazy { NotebookStore(temp.root) }

    private fun TestScope.repository() = NotebookRepository(store, StandardTestDispatcher(testScheduler)) { 2_000L }

    @Test
    fun anImportedNotebookIsListedAndSurvivesReload() = runTest {
        val id = NotebookId.random()
        val repository = repository()
        val asset = repository.writeAsset(id, "pdf", byteArrayOf(9, 9))
        val pages = listOf(PageMeta.fromPdf(asset, 0, 300f, 400f), PageMeta.fromPdf(asset, 1, 400f, 300f))

        val created = repository.createImported(ImportedNotebook(id, " Scan ", CoverColors.all[1], pages, coverImage = "", folderId = "f"))

        assertEquals("Scan", created.title)
        assertEquals(id.value, created.id)
        assertEquals(pages, created.pages)
        assertEquals(listOf(created), repository().apply { load() }.notebooks.value)
    }

    @Test
    fun anImportNeedsPages() = runTest {
        val repository = repository()
        val error = runCatching { repository.createImported(ImportedNotebook(NotebookId.random(), "x", 0, emptyList())) }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun assetsReadBackAndMissingOnesAreNull() = runTest {
        val id = NotebookId.random()
        val repository = repository()
        val name = repository.writeAsset(id, "png", byteArrayOf(1, 2, 3))

        assertArrayEquals(byteArrayOf(1, 2, 3), repository.readAsset(id, name))
        assertNull(repository.readAsset(id, "0".repeat(64) + ".png"))
        assertNull("not an asset name", repository.readAsset(id, "../notebook.pb"))
    }

    @Test
    fun discardingAnImportRemovesItsPackage() = runTest {
        val id = NotebookId.random()
        val repository = repository()
        repository.writeAsset(id, "pdf", byteArrayOf(1))
        assertTrue(store.packageDir(id).exists())

        repository.discardImport(id)

        assertFalse(store.packageDir(id).exists())
    }

    @Test
    fun aListedNotebookIsNeverDiscarded() = runTest {
        val id = NotebookId.random()
        val repository = repository()
        repository.createImported(ImportedNotebook(id, "Kept", 0, listOf(PageMeta.fromPdf("a".repeat(64) + ".pdf", 0, 1f, 1f))))

        val error = runCatching { repository.discardImport(id) }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        assertTrue(store.packageDir(id).exists())
    }
}
