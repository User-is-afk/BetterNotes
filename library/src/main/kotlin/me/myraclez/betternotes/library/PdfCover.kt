package me.myraclez.betternotes.library

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import me.myraclez.betternotes.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/** A PDF page (the first one imported) as a small PNG for the library cover. */
internal object PdfCover {
    /** About 2.5× the tablet cover width (124 dp), sharp on high-density screens and still only a few dozen KB. */
    private const val WIDTH_PX = 320

    /** Very tall pages (receipts, scrolls) are cut off; the cover only shows the top anyway. */
    private const val MAX_HEIGHT_PX = WIDTH_PX * 3

    suspend fun render(document: PdfDocument, pageIndex: Int): ByteArray? {
        val size = document.pageSize(pageIndex)
        if (size.width <= 0f || size.height <= 0f) return null
        val scale = WIDTH_PX / size.width
        val height = (size.height * scale).roundToInt().coerceIn(1, MAX_HEIGHT_PX)
        val bitmap = createBitmap(WIDTH_PX, height)
        try {
            document.render(pageIndex, bitmap, left = 0f, top = 0f, scale = scale)
            return ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
