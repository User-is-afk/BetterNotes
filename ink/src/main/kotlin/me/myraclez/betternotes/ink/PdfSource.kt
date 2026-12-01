package me.myraclez.betternotes.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PdfBackground

/** Draws the PDF page under a page's content (decision 0013). `ink` never opens PDFs; the editor implements this. */
interface PdfSource {
    /**
     * Draws part of `background` onto `target`, filled white first: page point (x, y) lands on pixel
     * ((x - left) * scale, (y - top) * scale). Blocks until done: background threads only.
     * Returns false if the PDF cannot be drawn (missing, damaged, protected).
     */
    fun render(background: PdfBackground, target: Bitmap, left: Float, top: Float, scale: Float): Boolean
}

/**
 * Puts the PDF page under tiles and thumbnails. Keeps one scratch bitmap, so it is not thread-safe: one per thread.
 * Works in target pixels: call it before the canvas gets its page transform.
 */
internal class PdfPainter {
    private var scratch: Bitmap? = null
    private val note = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Note.MISSING_NOTE }

    /**
     * Draws the page's PDF onto `canvas` (in pixels, `widthPx` × `heightPx`) for the page area starting at page point
     * (`left`, `top`) at `scale` pixels per unit, clipped to the page. Returns false if there is no PDF to draw, so the
     * caller draws paper and [drawMissingNote] instead.
     */
    fun draw(canvas: Canvas, page: PageMeta, source: PdfSource?, widthPx: Int, heightPx: Int, left: Float, top: Float, scale: Float): Boolean {
        val background = page.pdf ?: return false
        source ?: return false
        val bitmap = scratchOf(widthPx, heightPx)
        if (!source.render(background, bitmap, left, top, scale)) return false
        canvas.save()
        // Only the page: a tile at the page edge also covers the canvas around it.
        val clip = pageAreaInPixels(page.width, page.height, left, top, scale)
        canvas.clipRect(clip.left, clip.top, clip.right, clip.bottom)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        canvas.restore()
        return true
    }

    /** A thumbnail covers exactly the page, so the PDF is drawn straight into it. */
    fun drawWholePage(bitmap: Bitmap, page: PageMeta, source: PdfSource?, scale: Float): Boolean {
        val background = page.pdf ?: return false
        return source?.render(background, bitmap, 0f, 0f, scale) == true
    }

    /** In page units, after the page transform: a short note at the top left of a PDF page that could not be drawn. */
    fun drawMissingNote(canvas: Canvas, page: PageMeta) {
        if (page.pdf == null) return
        note.textSize = Note.NOTE_SIZE
        canvas.drawText("PDF missing", Note.NOTE_MARGIN, Note.NOTE_MARGIN + Note.NOTE_SIZE, note)
    }

    private fun scratchOf(width: Int, height: Int): Bitmap {
        val current = scratch
        if (current != null && current.width == width && current.height == height) return current
        return createBitmap(width, height).also { scratch = it }
    }

    /** Where the page lies in a target that starts at page point (`left`, `top`) with `scale` pixels per unit. */
    internal data class PixelArea(val left: Float, val top: Float, val right: Float, val bottom: Float)

    internal companion object {
        fun pageAreaInPixels(pageWidth: Float, pageHeight: Float, left: Float, top: Float, scale: Float) =
            PixelArea((0f - left) * scale, (0f - top) * scale, (pageWidth - left) * scale, (pageHeight - top) * scale)
    }

    private object Note {
        const val MISSING_NOTE = 0xFF9A9A9A.toInt()
        const val NOTE_SIZE = 12f
        const val NOTE_MARGIN = 24f
    }
}
