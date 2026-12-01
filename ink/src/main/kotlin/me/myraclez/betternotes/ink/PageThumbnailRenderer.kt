package me.myraclez.betternotes.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import androidx.core.graphics.createBitmap
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import me.myraclez.betternotes.core.model.ImageBox
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.StrokeRecord
import me.myraclez.betternotes.core.model.TextBox
import kotlin.math.roundToInt

/**
 * Draws a whole page small: PDF page or paper and pattern, pictures, strokes and text. Meant for a background thread; one instance must not
 * be used by two threads at once (the renderer and paints keep state).
 */
class PageThumbnailRenderer {
    private val renderer = CanvasStrokeRenderer.create()
    private val paper = PaperPainter()
    private val text = TextPainter()
    private val image = ImagePainter()
    private val pdf = PdfPainter()
    private val pageToBitmap = Matrix()

    fun render(
        page: PageMeta,
        strokes: Collection<StrokeRecord>,
        texts: Collection<TextBox>,
        images: Collection<ImageBox>,
        imageSource: ImageSource?,
        widthPx: Int,
        pdfSource: PdfSource? = null,
    ): Bitmap {
        val width = widthPx.coerceAtLeast(1)
        val height = (width * page.height / page.width).roundToInt().coerceAtLeast(1)
        val bitmap = createBitmap(width, height)
        val scale = width / page.width
        pageToBitmap.setScale(scale, scale)
        val pdfDrawn = pdf.drawWholePage(bitmap, page, pdfSource, scale)
        val canvas = Canvas(bitmap)
        canvas.concat(pageToBitmap)
        if (!pdfDrawn) {
            paper.lineWidth = maxOf(DEFAULT_LINE_WIDTH, MIN_LINE_PX / scale)
            paper.draw(canvas, page, 0f, 0f, page.width, page.height)
            pdf.drawMissingNote(canvas, page)
        }
        canvas.clipRect(0f, 0f, page.width, page.height)
        for (box in images) image.draw(canvas, box, imageSource, scale, blocking = true)
        for (stroke in strokes) renderer.draw(canvas, StrokeConversion.toInk(stroke), pageToBitmap)
        for (box in texts) text.draw(canvas, box)
        return bitmap
    }

    private companion object {
        const val DEFAULT_LINE_WIDTH = 0.8f
        const val MIN_LINE_PX = 0.6f
    }
}
