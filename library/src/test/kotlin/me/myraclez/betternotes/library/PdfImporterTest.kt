package me.myraclez.betternotes.library

import android.graphics.Bitmap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.core.model.PaperColors
import me.myraclez.betternotes.core.model.PaperSize
import me.myraclez.betternotes.core.model.PaperTemplate
import me.myraclez.betternotes.core.model.PdfBackground
import me.myraclez.betternotes.core.storage.NewNotebook
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.core.storage.NotebookStore
import me.myraclez.betternotes.pdf.PdfDocument
import me.myraclez.betternotes.pdf.PdfEngine
import me.myraclez.betternotes.pdf.PdfException
import me.myraclez.betternotes.pdf.PdfPageSize
import me.myraclez.betternotes.pdf.PdfPasswords
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

/** The import logic with a fake PDF engine; PDFium itself is tested on a device (`:pdf:connectedDebugAndroidTest`). */
@OptIn(ExperimentalCoroutinesApi::class)
class PdfImporterTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val pdfBytes = "%PDF-1.7 fake".toByteArray()
    private val engine = FakeEngine()
    private val passwords = PdfPasswords()
    private var coverPng: ByteArray? = byteArrayOf(1, 2, 3)
    private val coverPages = ArrayList<Int>()
    private lateinit var repository: NotebookRepository

    private fun TestScope.importer(): PdfImporter {
        val dispatcher = StandardTestDispatcher(testScheduler)
        repository = NotebookRepository(NotebookStore(temp.root), dispatcher) { 1_000L }
        return PdfImporter(repository, engine, passwords, dispatcher, renderCover = { _, page -> coverPages += page; coverPng })
    }

    private suspend fun PdfImporter.openFile(name: String? = "Lecture_3.pdf", open: () -> InputStream = { pdfBytes.inputStream() }) =
        open(displayName = { name }, open = open)

    private suspend fun PdfImporter.opened(name: String? = "Lecture_3.pdf") = (openFile(name) as PdfImporter.OpenOutcome.Ready).pdf

    private fun packages() = File(temp.root, "notebooks").listFiles()?.toList().orEmpty()

    @Test
    fun openingCopiesThePdfButListsNothing() = runTest {
        engine.sizes = List(3) { PdfPageSize(595f, 842f) }
        val importer = importer()

        val pdf = importer.opened()

        assertEquals(3, pdf.pageCount)
        assertEquals("Lecture 3", pdf.title)
        assertEquals("Lecture_3.pdf", pdf.fileName)
        assertEquals(pdfBytes.size.toLong(), pdf.fileSize)
        assertTrue(repository.notebooks.value.isEmpty())
        assertEquals(1, packages().size)
    }

    @Test
    fun aNewNotebookGetsTheChosenPagesInTheirOwnSizes() = runTest {
        engine.sizes = listOf(PdfPageSize(595f, 842f), PdfPageSize(842f, 595f), PdfPageSize(300f, 400f))
        val importer = importer()
        val pdf = importer.opened()

        val notebook = importer.createNotebook(pdf, pages = listOf(2, 1), title = "Analyse", cover = PdfImporter.Cover.FirstPage, folderId = "f1")

        assertEquals("Analyse", notebook.title)
        assertEquals("f1", notebook.folderId)
        assertEquals("PDF order, not tap order", listOf(1, 2), notebook.pages.map { it.pdf?.pageIndex })
        assertEquals(listOf(842f to 595f, 300f to 400f), notebook.pages.map { it.width to it.height })
        val asset = notebook.pages.first().pdf?.asset.orEmpty()
        assertTrue(notebook.pages.all { it.pdf == PdfBackground(asset, it.pdf?.pageIndex ?: -1) })
        assertArrayEquals("the PDF is copied unchanged", pdfBytes, repository.assetFile(notebook.notebookId, asset).readBytes())
        assertEquals(listOf(notebook), repository.notebooks.value)
        assertEquals(1, engine.closed)
    }

    @Test
    fun theFirstChosenPageBecomesTheCoverPicture() = runTest {
        val importer = importer()
        engine.sizes = List(4) { PdfPageSize(595f, 842f) }

        val notebook = importer.createNotebook(importer.opened(), listOf(3, 2), "x", PdfImporter.Cover.FirstPage)

        assertEquals(listOf(2), coverPages)
        assertTrue(notebook.coverImage.endsWith(".png"))
        assertArrayEquals(coverPng, repository.readAsset(notebook.notebookId, notebook.coverImage))
    }

    @Test
    fun aCoverColorNeedsNoPicture() = runTest {
        val importer = importer()
        val color = CoverColors.all[5]

        val notebook = importer.createNotebook(importer.opened(), listOf(0), "x", PdfImporter.Cover.Color(color))

        assertEquals("", notebook.coverImage)
        assertEquals(color, notebook.coverColor)
        assertTrue(coverPages.isEmpty())
    }

    @Test
    fun withoutACoverPictureTheDefaultColorStays() = runTest {
        coverPng = null
        val importer = importer()

        val notebook = importer.createNotebook(importer.opened(), listOf(0), "x", PdfImporter.Cover.FirstPage)

        assertEquals("", notebook.coverImage)
        assertEquals(PdfImporter.DEFAULT_COVER_COLOR, notebook.coverColor)
    }

    @Test
    fun aPageWithoutASizeShowsAsA4() = runTest {
        engine.sizes = listOf(PdfPageSize(0f, 0f))
        val importer = importer()

        val page = importer.createNotebook(importer.opened(), listOf(0), "x", PdfImporter.Cover.FirstPage).pages.single()

        assertEquals(PaperSize.A4.width to PaperSize.A4.height, page.width to page.height)
    }

    @Test
    fun linksCanBeTurnedOffForNewAndAddedPages() = runTest {
        engine.sizes = List(2) { PdfPageSize(595f, 842f) }
        val importer = importer()

        val created = importer.createNotebook(importer.opened(), listOf(0, 1), "x", PdfImporter.Cover.FirstPage, keepLinks = false)
        val kept = importer.createNotebook(importer.opened(), listOf(0), "y", PdfImporter.Cover.FirstPage)
        val added = importer.addToNotebook(importer.opened(), listOf(1), kept.notebookId, at = 1, keepLinks = false)

        assertEquals(listOf(true, true), created.pages.map { it.pdf?.linksOff })
        assertEquals(listOf(false, true), added?.pages.orEmpty().map { it.pdf?.linksOff })
    }

    @Test
    fun pagesAreAddedToANotebookWhereChosen() = runTest {
        engine.sizes = List(5) { PdfPageSize(595f, 842f) }
        val importer = importer()
        val target = repository.create(NewNotebook("Deutsch", 0, PaperTemplate.RULED, PaperSize.A4, PaperColors.CREAM))
        repository.addPage(target.notebookId, 1, target.pages.first().nextPaperPage())
        val pdf = importer.opened()

        val updated = importer.addToNotebook(pdf, pages = listOf(4, 1), notebookId = target.notebookId, at = 1)

        val pages = updated?.pages.orEmpty()
        assertEquals(4, pages.size)
        assertEquals(listOf(null, 1, 4, null), pages.map { it.pdf?.pageIndex })
        val asset = pages[1].pdf?.asset.orEmpty()
        assertArrayEquals(pdfBytes, repository.assetFile(target.notebookId, asset).readBytes())
        assertEquals("the staging copy is gone", 1, packages().size)
        assertEquals(1, engine.closed)
    }

    @Test
    fun addingToADeletedNotebookCleansUp() = runTest {
        val importer = importer()
        val target = repository.create(NewNotebook("Gone", 0, PaperTemplate.RULED, PaperSize.A4, PaperColors.CREAM))
        val pdf = importer.opened()
        repository.deletePermanently(target.notebookId)

        assertNull(importer.addToNotebook(pdf, listOf(0), target.notebookId, at = 0))
        assertTrue(packages().isEmpty())
    }

    @Test
    fun cancellingTheDialogLeavesNothingBehind() = runTest {
        val importer = importer()
        val pdf = importer.opened()

        importer.discard(pdf)

        assertTrue(packages().isEmpty())
        assertTrue(repository.notebooks.value.isEmpty())
        assertEquals(1, engine.closed)
    }

    @Test
    fun aDamagedPdfLeavesNothingBehind() = runTest {
        engine.openError = PdfException.Reason.DAMAGED

        val outcome = importer().openFile()

        assertEquals(PdfImporter.OpenOutcome.Failed(PdfException.Reason.DAMAGED), outcome)
        assertTrue(packages().isEmpty())
    }

    @Test
    fun aPdfWithoutPagesCountsAsDamaged() = runTest {
        engine.sizes = emptyList()

        assertEquals(PdfImporter.OpenOutcome.Failed(PdfException.Reason.DAMAGED), importer().openFile())
        assertTrue(packages().isEmpty())
        assertEquals(1, engine.closed)
    }

    @Test
    fun anUnreadableFileFailsWithoutANotebook() = runTest {
        val outcome = importer().openFile(open = { throw IOException("gone") })

        assertEquals(PdfImporter.OpenOutcome.Failed(PdfException.Reason.FILE), outcome)
        assertTrue(packages().isEmpty())
    }

    @Test
    fun aProtectedPdfAsksUntilThePasswordIsRight() = runTest {
        engine.password = "secret"
        val importer = importer()

        val first = importer.openFile() as PdfImporter.OpenOutcome.NeedsPassword
        assertFalse(first.wrongPassword)
        assertEquals("Lecture 3", first.pending.title)

        val wrong = importer.retry(first.pending, "guess") as PdfImporter.OpenOutcome.NeedsPassword
        assertTrue(wrong.wrongPassword)

        val ready = importer.retry(wrong.pending, "secret") as PdfImporter.OpenOutcome.Ready
        assertEquals("remembered for this session", "secret", passwords[ready.pdf.asset])
    }

    @Test
    fun aPasswordFromEarlierThisSessionIsUsedAgain() = runTest {
        engine.password = "secret"
        val importer = importer()
        val pending = (importer.openFile() as PdfImporter.OpenOutcome.NeedsPassword).pending
        importer.retry(pending, "secret")

        assertTrue(importer.openFile() is PdfImporter.OpenOutcome.Ready)
    }

    @Test
    fun cancellingThePasswordPromptRemovesTheCopy() = runTest {
        engine.password = "secret"
        val importer = importer()
        val pending = (importer.openFile() as PdfImporter.OpenOutcome.NeedsPassword).pending
        assertEquals(1, packages().size)

        importer.cancel(pending)

        assertTrue(packages().isEmpty())
    }

    @Test
    fun titlesComeFromTheFileName() {
        assertEquals("Lecture 3", PdfImporter.titleFromFileName("Lecture 3.pdf"))
        assertEquals("Orwell 1984 Analyse", PdfImporter.titleFromFileName("Orwell_1984_Analyse.pdf"))
        assertEquals("Scan", PdfImporter.titleFromFileName("Scan.PDF"))
        assertEquals("notes.v2", PdfImporter.titleFromFileName(" notes.v2 "))
        assertEquals("a b", PdfImporter.titleFromFileName("a__b"))
        assertEquals("", PdfImporter.titleFromFileName(null))
        assertEquals("", PdfImporter.titleFromFileName(".pdf"))
    }

    @Test
    fun everyProblemHasAMessage() {
        PdfException.Reason.entries.forEach { assertTrue(problemText(it).isNotBlank()) }
    }

    @Test
    fun fileSizesReadNaturally() {
        assertEquals("512 B", FileSizes.format(512))
        assertEquals("820 KB", FileSizes.format(820L * 1024))
        assertEquals("3.1 MB", FileSizes.format(3_250_000))
    }

    private class FakeEngine : PdfEngine {
        var sizes = listOf(PdfPageSize(595f, 842f))
        var openError: PdfException.Reason? = null
        var password: String? = null
        var closed = 0

        override suspend fun open(file: File, password: String?): PdfDocument {
            if (!file.isFile) throw PdfException(PdfException.Reason.FILE, "missing")
            openError?.let { throw PdfException(it, "fake") }
            if (this.password != null && password != this.password) throw PdfException(PdfException.Reason.PASSWORD, "locked")
            val pages = sizes
            return object : PdfDocument {
                override val pageCount = pages.size

                override fun pageSize(index: Int) = pages[index]

                override suspend fun render(pageIndex: Int, bitmap: Bitmap, left: Float, top: Float, scale: Float) = Unit

                override fun close() {
                    closed++
                }
            }
        }
    }
}
