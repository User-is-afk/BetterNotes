package me.myraclez.betternotes.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import me.myraclez.betternotes.core.model.ImageBox
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PdfBackground
import me.myraclez.betternotes.core.model.StrokeRecord
import me.myraclez.betternotes.core.model.TextBox
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.ink.ImageSource
import me.myraclez.betternotes.ink.PageThumbnailRenderer
import me.myraclez.betternotes.ink.PdfSource
import java.io.ByteArrayOutputStream

/**
 * Page pictures for the pages panel, in three layers:
 *
 * 1. Memory, while the notebook is open. The editor removes a page's entry whenever it changes the page.
 * 2. Disk (`thumbs/` in the package), keyed by the page log's size and time, so an old picture is never shown
 *    for a changed page. Used for pages not edited since the notebook was opened.
 * 3. Rendering on one background lane. The page being edited is rendered from memory, not from disk, because
 *    its newest strokes may still be on their way to the log.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PageThumbnails(
    private val notebookId: NotebookId,
    private val repository: NotebookRepository,
    renderDispatcher: CoroutineDispatcher,
    private val imageSource: ImageSource,
    pdfSource: PdfSource,
    private val awaitPendingWrites: suspend () -> Unit,
) {
    private val lane = renderDispatcher.limitedParallelism(1)
    // Created on first use: it loads the native ink library, which opening the editor does not need yet.
    private val renderer by lazy { PageThumbnailRenderer() }
    private val memory = object : LruCache<String, Entry>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: Entry) = value.bitmap.byteCount
    }

    private class Entry(val variant: String, val bitmap: Bitmap, val image: ImageBitmap)

    /**
     * Notes whether a PDF failed to draw (locked or missing), so that picture is not cached on disk: it would
     * outlive the password prompt under the same key. Used only on the single render lane.
     */
    private class WatchedPdfSource(private val source: PdfSource) : PdfSource {
        var failed = false

        override fun render(background: PdfBackground, target: Bitmap, left: Float, top: Float, scale: Float): Boolean =
            source.render(background, target, left, top, scale).also { if (!it) failed = true }
    }

    private val pdfSource = WatchedPdfSource(pdfSource)

    fun invalidate(pageId: String) {
        memory.remove(pageId)
    }

    /** After a PDF became drawable: every page picture may show it now. */
    fun invalidateAll() {
        memory.evictAll()
    }

    /** A copy of the page being edited, taken on the main thread. */
    class LivePage(val strokes: List<StrokeRecord>, val texts: List<TextBox>, val images: List<ImageBox>)

    /** [live] is the content of the page being edited, or null to use the saved page. */
    suspend fun thumbnail(page: PageMeta, widthPx: Int, live: LivePage?): ImageBitmap {
        val variant = variantOf(page, widthPx)
        memory.get(page.id)?.takeIf { it.variant == variant }?.let { return it.image }
        val bitmap = if (live != null) {
            withContext(lane) { renderer.render(page, live.strokes, live.texts, live.images, imageSource, widthPx, pdfSource) }
        } else {
            fromDisk(page, widthPx, variant)
        }
        val entry = Entry(variant, bitmap, bitmap.asImageBitmap())
        memory.put(page.id, entry)
        return entry.image
    }

    private suspend fun fromDisk(page: PageMeta, widthPx: Int, variant: String): Bitmap {
        // A page just left may still have records queued; its stamp must include them.
        awaitPendingWrites()
        val pageId = page.pageId
        val key = variant + "-" + repository.pageStamp(notebookId, pageId)
        val cached = repository.readThumbnail(notebookId, pageId, key)
        if (cached != null) {
            withContext(lane) { BitmapFactory.decodeByteArray(cached, 0, cached.size) }?.let { return it }
        }
        val content = repository.readPage(notebookId, pageId)
        val (bitmap, bytes) = withContext(lane) {
            pdfSource.failed = false
            val rendered = renderer.render(page, content.strokes, content.texts, content.images, imageSource, widthPx, pdfSource)
            rendered to (if (pdfSource.failed) null else encode(rendered))
        }
        bytes?.let { repository.writeThumbnail(notebookId, pageId, key, it) }
        return bitmap
    }

    private fun encode(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }

    private companion object {
        /** Enough for about 60 phone or 45 tablet thumbnails. */
        const val MEMORY_BYTES = 12 * 1024 * 1024

        /** Everything besides strokes that changes the picture. Only letters, digits and dashes (file name). */
        fun variantOf(page: PageMeta, widthPx: Int): String =
            "$widthPx-${page.template.name.lowercase().replace('_', '-')}-${Integer.toHexString(page.paperColor)}-" +
                "${page.width.toInt()}x${page.height.toInt()}" + pdfVariant(page)

        /** Which PDF page lies under it: a short hash prefix and the page number. */
        fun pdfVariant(page: PageMeta): String = page.pdf?.let { "-pdf${it.asset.take(PDF_KEY_LENGTH)}p${it.pageIndex}" }.orEmpty()

        const val PDF_KEY_LENGTH = 12
    }
}
