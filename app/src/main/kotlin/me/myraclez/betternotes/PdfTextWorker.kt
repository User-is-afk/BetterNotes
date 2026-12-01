package me.myraclez.betternotes

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.delay
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.core.storage.PdfTextKey
import me.myraclez.betternotes.pdf.PdfException
import me.myraclez.betternotes.pdf.PdfTextDocument
import java.io.File
import java.io.IOException

class PdfTextWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as BetterNotesApplication).container
        return try {
            container.loadLibrary()
            container.pdfTextIndexer.run()
            Result.success()
        } catch (e: IOException) {
            Log.w("PdfTextWorker", "PDF text cache is temporarily unavailable", e)
            Result.retry()
        }
    }
}

internal class PdfTextIndexer(
    private val repository: NotebookRepository,
    private val openPdf: suspend (File) -> PdfTextDocument?,
    private val awaitIdle: suspend () -> Unit,
) {
    suspend fun run() {
        for ((id, keys) in repository.pendingPdfText()) {
            for ((asset, pages) in keys.groupBy { it.asset }) indexAsset(id, asset, pages)
        }
    }

    private suspend fun indexAsset(id: NotebookId, asset: String, pages: List<PdfTextKey>) {
        var document: PdfTextDocument? = null
        var opened = false
        try {
            for (page in pages) {
                awaitIdle()
                repository.indexPdfText(id, page) {
                    if (!opened) {
                        document = openPdf(repository.assetFile(id, asset))
                        opened = true
                    }
                    // Encrypted PDFs and out-of-range page references produce no searchable text.
                    val pdf = document
                    if (pdf == null || page.pageIndex >= pdf.pageCount) "" else readPage(pdf, page.pageIndex)
                }
                // Let foreground rendering queue its next work before requesting another page.
                delay(PAGE_YIELD_MILLIS)
            }
        } catch (_: PdfException) {
            // The source file is missing or unreadable. A later repair can try it again.
        } finally {
            document?.close()
        }
    }

    private suspend fun readPage(pdf: PdfTextDocument, page: Int): String? = try {
        pdf.pageText(page)
    } catch (_: PdfException) {
        null // A broken page can be skipped while the remaining pages are indexed.
    }

    private companion object {
        const val PAGE_YIELD_MILLIS = 20L
    }
}
