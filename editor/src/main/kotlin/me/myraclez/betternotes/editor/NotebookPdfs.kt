package me.myraclez.betternotes.editor

import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.runBlocking
import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PdfBackground
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.ink.PdfSource
import me.myraclez.betternotes.pdf.PdfDocument
import me.myraclez.betternotes.pdf.PdfEngine
import me.myraclez.betternotes.pdf.PdfException
import me.myraclez.betternotes.pdf.PdfLink
import me.myraclez.betternotes.pdf.PdfOutlineEntry
import me.myraclez.betternotes.pdf.PdfPasswords

/**
 * The PDFs of one notebook for tiles and thumbnails (decisions 0012 and 0013). Each PDF is opened once, on first
 * use, and kept open while the notebook is open; [close] releases them.
 *
 * A protected PDF opens with the password remembered this app session. Without one it reports [onLocked] (from a
 * drawing thread) and its pages show "PDF missing" until [unlock] succeeds.
 */
internal class NotebookPdfs(
    private val notebookId: NotebookId,
    private val repository: NotebookRepository,
    private val engine: PdfEngine,
    private val passwords: PdfPasswords,
    private val onLocked: (asset: String) -> Unit,
) : PdfSource {
    private val documents = OpenOnceCache(open = ::open, release = PdfDocument::close)

    /** Called by tile and thumbnail threads; waits for the PDF thread. */
    override fun render(background: PdfBackground, target: Bitmap, left: Float, top: Float, scale: Float): Boolean =
        runBlocking {
            val document = documents.get(background.asset) ?: return@runBlocking false
            if (background.pageIndex !in 0 until document.pageCount) return@runBlocking false
            try {
                document.render(background.pageIndex, target, left, top, scale)
                true
            } catch (e: PdfException) {
                Log.w(TAG, "Cannot draw page ${background.pageIndex + 1} of ${background.asset}", e)
                false
            } catch (_: IllegalStateException) {
                false // Closed while this tile waited: the notebook is gone.
            }
        }

    /** Links on a PDF page (M2-T8); empty when the user turned them off at import or the PDF cannot be read. */
    suspend fun links(background: PdfBackground): List<PdfLink> {
        if (background.linksOff) return emptyList()
        val document = documents.get(background.asset) ?: return emptyList()
        if (background.pageIndex !in 0 until document.pageCount) return emptyList()
        return try {
            document.links(background.pageIndex)
        } catch (e: PdfException) {
            Log.w(TAG, "Cannot read links of page ${background.pageIndex + 1} of ${background.asset}", e)
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList() // Closed: the notebook is gone.
        }
    }

    suspend fun textHighlights(background: PdfBackground, query: String): List<Bounds> {
        val document = documents.get(background.asset) ?: return emptyList()
        if (background.pageIndex !in 0 until document.pageCount) return emptyList()
        return try {
            document.textHighlights(background.pageIndex, query)
        } catch (_: IllegalStateException) {
            emptyList() // The editor closed while work was queued.
        }
    }

    /** The outline of one PDF (M2-T8); empty if it has none or cannot be read. */
    suspend fun outline(asset: String): List<PdfOutlineEntry> {
        val document = documents.get(asset) ?: return emptyList()
        return try {
            document.outline()
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }

    private suspend fun open(asset: String): PdfDocument? = try {
        engine.open(repository.assetFile(notebookId, asset), passwords[asset])
    } catch (e: PdfException) {
        if (e.reason == PdfException.Reason.PASSWORD) onLocked(asset) else Log.w(TAG, "Cannot open $asset (${e.reason})", e)
        null
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "Not an asset name: $asset", e)
        null
    }

    /**
     * Tries `password` on a locked PDF. On success the password is remembered for this app session and the PDF
     * draws from now on; returns false if the password is wrong or the PDF still cannot be opened.
     */
    suspend fun unlock(asset: String, password: String): Boolean {
        val document = try {
            engine.open(repository.assetFile(notebookId, asset), password)
        } catch (e: PdfException) {
            if (e.reason != PdfException.Reason.PASSWORD) Log.w(TAG, "Cannot open $asset (${e.reason})", e)
            return false
        } catch (_: IllegalArgumentException) {
            return false
        }
        passwords.remember(asset, password)
        documents.replace(asset, document)
        return true
    }

    /** Returns at once; the PDFs are released on the PDF thread after drawing already queued. */
    fun close() = documents.close()

    private companion object {
        const val TAG = "NotebookPdfs"
    }
}
