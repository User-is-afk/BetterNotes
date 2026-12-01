package me.myraclez.betternotes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.storage.ImportedNotebook
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.core.storage.NotebookStore
import me.myraclez.betternotes.core.storage.RoomLibraryIndex
import me.myraclez.betternotes.pdf.PdfException
import me.myraclez.betternotes.pdf.PdfTextDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PdfTextIndexerTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun indexingUsesTheImportedPagesAndPausesBetweenThemDuringInput() = runBlocking(Dispatchers.IO) {
        // Run the virtual dispatcher off Robolectric's main thread so Room's real database can stay enabled.
        checkIndexingDuringInput()
    }

    private fun checkIndexingDuringInput() = runTest {
        val index = RoomLibraryIndex(ApplicationProvider.getApplicationContext())
        try {
            val repository = NotebookRepository(NotebookStore(temp.root), StandardTestDispatcher(testScheduler), index, index)
            val asset = "a".repeat(64) + ".pdf"
            val protectedAsset = "b".repeat(64) + ".pdf"
            val damagedAsset = "c".repeat(64) + ".pdf"
            val first = PageMeta.fromPdf(asset, 1, 300f, 400f)
            val second = PageMeta.fromPdf(asset, 3, 300f, 400f)
            val protected = PageMeta.fromPdf(protectedAsset, 0, 300f, 400f)
            val damaged = PageMeta.fromPdf(damagedAsset, 0, 300f, 400f)
            val notebook = repository.createImported(ImportedNotebook(NotebookId.random(), "PDF", 0, listOf(damaged, first, second, protected)))
            val input = EditorInputIdle { testScheduler.currentTime }
            val readPages = mutableListOf<Int>()
            var opened = 0
            var closed = 0
            val indexer = PdfTextIndexer(
                repository,
                openPdf = { file ->
                    when (file.name) {
                        damagedAsset -> throw PdfException(PdfException.Reason.DAMAGED, "Unreadable fixture")
                        protectedAsset -> null
                        else -> {
                            opened++
                            object : PdfTextDocument {
                                override val pageCount = 4

                                override suspend fun pageText(pageIndex: Int): String {
                                    readPages += pageIndex
                                    if (pageIndex == 1) input.touchStarted()
                                    return "Vektorrechnung"
                                }

                                override fun close() {
                                    closed++
                                }
                            }
                        }
                    }
                },
                awaitIdle = input::awaitIdle,
            )

            input.touchStarted()
            launch { indexer.run() }
            advanceTimeBy(1_000)
            assertTrue(readPages.isEmpty())
            input.touchEnded()
            advanceTimeBy(501)
            assertEquals(listOf(1), readPages)
            advanceTimeBy(1_000)
            assertEquals(listOf(1), readPages)
            input.touchEnded()
            input.markInput()
            runCurrent()
            advanceUntilIdle()

            assertEquals(listOf(1, 3), readPages)
            assertEquals(1, opened)
            assertEquals(1, closed)
            assertEquals(setOf(first.id, second.id), repository.search("vektor").map { it.pageId }.toSet())
            assertEquals(setOf(damagedAsset), repository.pendingPdfText().getValue(notebook.notebookId).map { it.asset }.toSet())
        } finally {
            index.close()
        }
    }
}
