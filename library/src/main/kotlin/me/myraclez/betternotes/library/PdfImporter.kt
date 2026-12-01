package me.myraclez.betternotes.library

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.core.model.Folder
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PaperSize
import me.myraclez.betternotes.core.storage.ImportedNotebook
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.pdf.PdfDocument
import me.myraclez.betternotes.pdf.PdfEngine
import me.myraclez.betternotes.pdf.PdfException
import me.myraclez.betternotes.pdf.PdfPasswords
import java.io.IOException
import java.io.InputStream

/**
 * Imports a picked PDF (M2-T5, M2-T6, decision 0013) in two steps:
 *
 * 1. [open] copies the file unchanged into a staging package (a package without `notebook.pb`, never listed) and
 *    opens it, asking for a password if needed. The import dialog then shows its pages.
 * 2. [createNotebook] turns the staging package into a new notebook with the chosen pages, or [addToNotebook]
 *    copies the PDF into an existing notebook and inserts the pages there. [discard] drops the staging package.
 *
 * So a damaged PDF, a cancelled prompt or a cancelled dialog leaves nothing behind.
 */
class PdfImporter(
    private val repository: NotebookRepository,
    private val engine: PdfEngine,
    private val passwords: PdfPasswords,
    /** For the cover picture (drawing and PNG encoding) and file names, never the main thread. */
    private val work: CoroutineDispatcher,
    private val renderCover: suspend (PdfDocument, Int) -> ByteArray? = PdfCover::render,
) {
    /** A PDF copied into its staging package but not opened yet: it waits for a password. */
    class Pending internal constructor(
        internal val id: NotebookId,
        internal val asset: String,
        val title: String,
        internal val fileName: String,
    )

    /** An open PDF for the import dialog. Finish it with [createNotebook], [addToNotebook] or [discard]. */
    class Opened internal constructor(
        internal val id: NotebookId,
        internal val asset: String,
        /** From the file name; the dialog's default title. */
        val title: String,
        /** As picked, "Lecture_3.pdf"; "" if the picker did not say. */
        val fileName: String,
        val fileSize: Long,
        val document: PdfDocument,
    ) {
        val pageCount: Int get() = document.pageCount
    }

    sealed interface OpenOutcome {
        data class Ready(val pdf: Opened) : OpenOutcome

        /** Ask for the password, then call [retry] or [cancel]. */
        data class NeedsPassword(val pending: Pending, val wrongPassword: Boolean) : OpenOutcome

        data class Failed(val reason: PdfException.Reason) : OpenOutcome
    }

    /** The cover of a new notebook: a page of the PDF, or a plain cover color. */
    sealed interface Cover {
        /** The first chosen page. */
        data object FirstPage : Cover

        data class Color(val color: Int) : Cover
    }

    /**
     * `displayName` and `open` are called once each, on a background thread, while the picked file's read grant
     * is still valid.
     */
    suspend fun open(displayName: () -> String?, open: () -> InputStream): OpenOutcome {
        val id = NotebookId.random()
        return cleanUpIfCancelled(id) { copyAndOpen(id, displayName, open) }
    }

    private suspend fun copyAndOpen(id: NotebookId, displayName: () -> String?, open: () -> InputStream): OpenOutcome {
        val fileName = try {
            withContext(work) { displayName() }.orEmpty().trim()
        } catch (_: SecurityException) {
            ""
        }
        val asset = try {
            repository.importAsset(id, PDF_EXTENSION, open)
        } catch (_: IOException) {
            repository.discardImport(id)
            return OpenOutcome.Failed(PdfException.Reason.FILE)
        } catch (_: SecurityException) {
            // The picker's read grant was revoked before the copy.
            repository.discardImport(id)
            return OpenOutcome.Failed(PdfException.Reason.FILE)
        }
        return openStaged(Pending(id, asset, titleFromFileName(fileName), fileName), password = passwords[asset])
    }

    suspend fun retry(pending: Pending, password: String): OpenOutcome = cleanUpIfCancelled(pending.id) { openStaged(pending, password) }

    suspend fun cancel(pending: Pending) = repository.discardImport(pending.id)

    private suspend fun openStaged(pending: Pending, password: String?): OpenOutcome {
        val file = repository.assetFile(pending.id, pending.asset)
        val document = try {
            engine.open(file, password)
        } catch (e: PdfException) {
            if (e.reason == PdfException.Reason.PASSWORD) return OpenOutcome.NeedsPassword(pending, wrongPassword = password != null)
            repository.discardImport(pending.id)
            return OpenOutcome.Failed(e.reason)
        }
        if (document.pageCount == 0) {
            document.close()
            repository.discardImport(pending.id)
            return OpenOutcome.Failed(PdfException.Reason.DAMAGED)
        }
        if (password != null) passwords.remember(pending.asset, password)
        val size = withContext(work) { file.length() }
        return OpenOutcome.Ready(Opened(pending.id, pending.asset, pending.title, pending.fileName, size, document))
    }

    /** Lists the staging package as a new notebook with `pages` (indexes from 0, shown in PDF order). */
    suspend fun createNotebook(
        pdf: Opened,
        pages: List<Int>,
        title: String,
        cover: Cover,
        folderId: String = Folder.TOP_LEVEL,
        keepLinks: Boolean = true,
    ): NotebookMeta = cleanUpIfCancelled(pdf) {
        val chosen = chosenPages(pdf, pages)
        val coverImage = if (cover == Cover.FirstPage) coverOf(pdf, chosen.first()) else ""
        val color = (cover as? Cover.Color)?.color ?: DEFAULT_COVER_COLOR
        val notebook = repository.createImported(
            ImportedNotebook(
                id = pdf.id,
                title = title,
                coverColor = color,
                pages = chosen.map { pageOf(pdf, it, keepLinks = keepLinks) },
                coverImage = coverImage,
                folderId = folderId,
            ),
        )
        pdf.document.close()
        notebook
    }

    /**
     * Copies the PDF into `notebookId` (stored once even if imported there before) and inserts `pages` at `at`.
     * Returns null if the notebook is gone; the staging package is removed either way.
     */
    suspend fun addToNotebook(pdf: Opened, pages: List<Int>, notebookId: NotebookId, at: Int, keepLinks: Boolean = true): NotebookMeta? =
        cleanUpIfCancelled(pdf) {
            try {
                val chosen = chosenPages(pdf, pages)
                if (repository.find(notebookId) == null) {
                    null
                } else {
                    val source = repository.assetFile(pdf.id, pdf.asset)
                    val asset = repository.importAsset(notebookId, PDF_EXTENSION) { source.inputStream() }
                    repository.addPages(notebookId, at, chosen.map { pageOf(pdf, it, asset, keepLinks) })
                }
            } finally {
                discard(pdf)
            }
        }

    /** Closes the PDF and removes its staging package (dialog cancelled). */
    suspend fun discard(pdf: Opened) {
        pdf.document.close()
        withContext(NonCancellable) { if (repository.find(pdf.id) == null) repository.discardImport(pdf.id) }
    }

    private fun chosenPages(pdf: Opened, pages: List<Int>): List<Int> {
        val chosen = pages.filter { it in 0 until pdf.pageCount }.distinct().sorted()
        require(chosen.isNotEmpty()) { "Choose at least one page" }
        return chosen
    }

    private fun pageOf(pdf: Opened, index: Int, asset: String = pdf.asset, keepLinks: Boolean): PageMeta {
        val size = pdf.document.pageSize(index)
        // A page whose size PDFium could not read still gets a page; it shows as A4 rather than vanishing.
        val usable = size.width > 0f && size.height > 0f
        return PageMeta.fromPdf(
            asset,
            index,
            width = if (usable) size.width else PaperSize.A4.width,
            height = if (usable) size.height else PaperSize.A4.height,
            keepLinks = keepLinks,
        )
    }

    /** The cover is a nicety: if it cannot be drawn or saved, the notebook keeps its cover color. */
    private suspend fun coverOf(pdf: Opened, pageIndex: Int): String {
        val png = try {
            withContext(work) { renderCover(pdf.document, pageIndex) }
        } catch (_: PdfException) {
            null
        } ?: return ""
        return try {
            repository.writeAsset(pdf.id, COVER_EXTENSION, png)
        } catch (_: IOException) {
            ""
        }
    }

    /** Leaving mid-import must not leave a half-imported package behind. */
    private suspend fun <T> cleanUpIfCancelled(id: NotebookId, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        withContext(NonCancellable) { if (repository.find(id) == null) repository.discardImport(id) }
        throw e
    }

    private suspend fun <T> cleanUpIfCancelled(pdf: Opened, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        discard(pdf)
        throw e
    }

    companion object {
        private const val PDF_EXTENSION = "pdf"
        private const val COVER_EXTENSION = "png"

        /** Behind a cover picture, and the cover when no picture is wanted or it cannot be drawn: dark grey. */
        val DEFAULT_COVER_COLOR = CoverColors.all[2]

        /** "Orwell_1984_Analyse.pdf" becomes "Orwell 1984 Analyse". The repository turns "" into "Untitled". */
        fun titleFromFileName(name: String?): String {
            val trimmed = name.orEmpty().trim()
            val base = if (trimmed.endsWith(".pdf", ignoreCase = true)) trimmed.dropLast(".pdf".length) else trimmed
            return base.replace('_', ' ').replace(SPACES, " ").trim()
        }

        private val SPACES = Regex(" {2,}")
    }
}
