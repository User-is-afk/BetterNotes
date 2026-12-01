package me.myraclez.betternotes.core.storage

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import me.myraclez.betternotes.core.model.BrushKind
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PageLogEntry
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PaperColors
import me.myraclez.betternotes.core.model.PaperSize
import me.myraclez.betternotes.core.model.PaperTemplate
import me.myraclez.betternotes.core.model.StrokeRecord
import me.myraclez.betternotes.core.model.TextBox
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Page text in the search index follows the page logs (decision 0014). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SearchRepositoryTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val index = RoomLibraryIndex.inMemory(ApplicationProvider.getApplicationContext())
    private val store by lazy { NotebookStore(temp.root) }
    private val request = NewNotebook("Heft", CoverColors.all[0], PaperTemplate.RULED, PaperSize.A4, PaperColors.CREAM)

    @After
    fun close() = index.close()

    private fun TestScope.repository(background: CoroutineScope? = backgroundScope, onPdfPagesAdded: (() -> Unit)? = null) =
        NotebookRepository(store, StandardTestDispatcher(testScheduler), index, index, background, onPdfPagesAdded) { 1_000L }

    private fun text(id: Long, value: String) = TextBox(id, x = 10f, y = 10f * id, width = 200f, height = 20f, text = value, color = 0)

    private fun typed(vararg boxes: TextBox) = PageLogEntry(addedTexts = boxes.toList())

    private suspend fun NotebookRepository.found(query: String) = search(query).map { it.notebookId.value to it.pageId }

    private val NotebookMeta.firstPage get() = pages.first().pageId

    @Test
    fun typedTextIsIndexedOnceAfterThePause() = runTest {
        val repository = repository()
        val notebook = repository.create(request)
        repository.appendToPage(notebook.notebookId, notebook.firstPage, typed(text(1, "Ablei")))
        repository.appendToPage(notebook.notebookId, notebook.firstPage, typed(text(1, "Ableitung")))

        advanceTimeBy(NotebookRepository.TEXT_INDEX_DELAY_MILLIS - 1)
        runCurrent()
        assertEquals("not before the pause", emptyList<Pair<String, String>>(), repository.found("ableitung"))

        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf(notebook.id to notebook.firstPage.value), repository.found("ableitung"))
        assertEquals(store.pageStamp(notebook.notebookId, notebook.firstPage), index.pageStamps()[notebook.firstPage.value])
    }

    @Test
    fun withoutABackgroundScopeTextIsIndexedAtOnce() = runTest {
        val repository = repository(background = null)
        val notebook = repository.create(request)

        repository.appendToPage(notebook.notebookId, notebook.firstPage, typed(text(1, "Vektoren")))

        assertEquals(listOf(notebook.id to notebook.firstPage.value), repository.found("vektor"))
    }

    @Test
    fun strokesDoNotReadThePage() = runTest {
        val repository = repository(background = null)
        val notebook = repository.create(request)

        repository.appendToPage(notebook.notebookId, notebook.firstPage, PageLogEntry(added = listOf(StrokeRecord(1, BrushKind.FOUNTAIN_PEN, 0, 2f, floatArrayOf(0f, 1f), floatArrayOf(0f, 1f), intArrayOf(0, 1)))))

        assertEquals(emptyMap<String, String>(), index.pageStamps())
    }

    @Test
    fun titlesFollowRenameTrashAndDelete() = runTest {
        val repository = repository()
        val notebook = repository.create(request.copy(title = "Mathematik"))

        assertEquals(listOf(notebook.id to ""), repository.found("Mathe"))
        repository.rename(notebook.notebookId, "Physik")
        assertEquals(listOf(notebook.id to ""), repository.found("phys"))
        repository.moveToTrash(notebook.notebookId)
        assertEquals("trash is left out", emptyList<Pair<String, String>>(), repository.found("phys"))
        repository.restore(notebook.notebookId)
        assertEquals(listOf(notebook.id to ""), repository.found("phys"))
        repository.deletePermanently(notebook.notebookId)
        assertEquals(emptyList<Pair<String, String>>(), repository.found("phys"))
    }

    @Test
    fun deletedPagesLeaveTheIndexAndDuplicatesJoinIt() = runTest {
        val repository = repository(background = null)
        val notebook = repository.create(request)
        val withSecond = repository.addPage(notebook.notebookId, 1, notebook.pages.first().nextPaperPage()) ?: error("no notebook")
        val second = withSecond.pages[1].pageId
        repository.appendToPage(notebook.notebookId, second, typed(text(1, "Zweite Seite")))
        val copy = repository.duplicate(notebook.notebookId) ?: error("no copy")

        assertEquals(setOf(notebook.id to second.value, copy.id to copy.pages[1].id), repository.found("zweite").toSet())
        repository.deletePage(notebook.notebookId, second)
        assertEquals(listOf(copy.id to copy.pages[1].id), repository.found("zweite"))
    }

    @Test
    fun theCheckRepairsTextWrittenBehindTheIndexAndDropsWhatIsGone() = runTest {
        val repository = repository(background = null)
        val kept = repository.create(request)
        val gone = repository.create(request.copy(title = "Weg"))
        repository.appendToPage(gone.notebookId, gone.firstPage, typed(text(1, "Verschwunden")))
        // As after a crash before the debounce, or a restored backup: the log has text the index never saw.
        store.pageLog(kept.notebookId, kept.firstPage).append(typed(text(1, "Integralrechnung")))
        store.deletePackage(gone.notebookId)

        val reloaded = repository().apply { load() }
        reloaded.checkSearch()

        assertEquals(listOf(kept.id to kept.firstPage.value), reloaded.found("integral"))
        assertEquals(emptyList<Pair<String, String>>(), reloaded.found("verschwunden"))
        assertEquals(setOf(kept.firstPage.value), index.pageStamps().keys)

        // A second check finds nothing to read: every stamp matches.
        val before = index.pageStamps()
        reloaded.checkSearch()
        assertEquals(before, index.pageStamps())
        assertTrue(store.pageStamp(kept.notebookId, kept.firstPage) == before[kept.firstPage.value])
    }

    @Test
    fun pdfTextIsIndexedForEachImportedPageAndCanBeRebuiltFromThePackage() = runTest {
        var queued = 0
        val repository = repository(background = null, onPdfPagesAdded = { queued++ })
        val asset = "a".repeat(64) + ".pdf"
        val source = PdfTextKey(asset, 5)
        val blank = PdfTextKey(asset, 2)
        val first = PageMeta.fromPdf(asset, 5, 400f, 300f)
        val empty = PageMeta.fromPdf(asset, 2, 400f, 300f)
        val notebook = repository.createImported(ImportedNotebook(NotebookId.random(), "PDF", 0, listOf(first, empty)))
        assertEquals(setOf(source, blank), repository.pendingPdfText()[notebook.notebookId])
        repository.indexPdfText(notebook.notebookId, source) { "Übungen zur Straße" }
        repository.indexPdfText(notebook.notebookId, blank) { "" }
        repository.appendToPage(notebook.notebookId, first.pageId, typed(text(1, "Eigene Notiz")))
        assertTrue(repository.pendingPdfText().isEmpty())
        assertEquals(SearchSource.PDF, repository.search("ubung straß").single().source)

        val repeated = PageMeta.fromPdf(asset, 5, 400f, 300f, keepLinks = false)
        repository.addPages(notebook.notebookId, 0, listOf(repeated))
        repository.indexPdfText(notebook.notebookId, source) { error("PDF source page already cached") }
        repository.movePage(notebook.notebookId, 2, 0)
        assertEquals(2, queued)
        assertEquals(setOf(first.id, repeated.id), repository.search("strass").map { it.pageId }.toSet())
        assertEquals(SearchSource.TEXT, repository.search("eigene").single().source)

        index.remove(notebook.id)
        val rebuilt = repository().apply { load() }
        assertEquals(setOf(source, blank), rebuilt.pendingPdfText()[notebook.notebookId])
        rebuilt.indexPdfText(notebook.notebookId, source) { error("Rebuilding does not need PDFium") }
        rebuilt.indexPdfText(notebook.notebookId, blank) { error("Empty results are cached too") }
        assertEquals(setOf(first.id, repeated.id), rebuilt.search("strass").map { it.pageId }.toSet())

        rebuilt.deletePage(notebook.notebookId, repeated.pageId)
        assertEquals(first.id, rebuilt.search("strass").single().pageId)
        assertTrue(repeated.id !in index.pdfPageStamps())
        val copy = requireNotNull(rebuilt.duplicate(notebook.notebookId))
        rebuilt.indexPdfText(copy.notebookId, source) { error("Duplicated package keeps its cache") }
        assertEquals(setOf(notebook.id, copy.id), rebuilt.search("strass").map { it.notebookId.value }.toSet())
        rebuilt.moveToTrash(notebook.notebookId)
        assertEquals(copy.id, rebuilt.search("strass").single().notebookId.value)
    }

    @Test
    fun extractionFinishingAfterDeletionDoesNotRecreateAPackage() = runTest {
        val repository = repository()
        val key = PdfTextKey("b".repeat(64) + ".pdf", 0)
        val page = PageMeta.fromPdf(key.asset, key.pageIndex, 400f, 300f)
        val notebook = repository.createImported(ImportedNotebook(NotebookId.random(), "PDF", 0, listOf(page)))
        repository.indexPdfText(notebook.notebookId, key) {
            repository.deletePermanently(notebook.notebookId)
            "Gelöscht"
        }
        assertTrue(repository.search("gelo").isEmpty())
        assertTrue(index.pdfPageStamps().isEmpty())
        assertTrue(!store.packageDir(notebook.notebookId).exists())
    }
}
