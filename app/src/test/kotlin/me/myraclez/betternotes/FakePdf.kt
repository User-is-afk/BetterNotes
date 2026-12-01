package me.myraclez.betternotes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.library.ImportChoices
import me.myraclez.betternotes.library.PdfImportTarget
import me.myraclez.betternotes.pdf.PdfDocument
import me.myraclez.betternotes.pdf.PdfOutlineEntry
import me.myraclez.betternotes.pdf.PdfPageSize

/** A stand-in PDF for screenshots (PDFium does not run on the JVM): A4 pages with a heading and lines of text. */
class FakePdf(override val pageCount: Int) : PdfDocument {
    override fun pageSize(index: Int) = PdfPageSize(595f, 842f)

    override suspend fun render(pageIndex: Int, bitmap: Bitmap, left: Float, top: Float, scale: Float) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.scale(scale, scale)
        canvas.translate(-left, -top)
        val ink = Paint().apply { color = 0xFF3A3A3A.toInt() }
        if (pageIndex == 0) {
            canvas.drawRect(80f, 260f, 515f, 300f, ink)
            ink.color = 0xFF9A9A9A.toInt()
            canvas.drawRect(140f, 330f, 455f, 345f, ink)
            return
        }
        canvas.drawRect(60f, 60f, 60f + 120f + (pageIndex * 37) % 150, 80f, ink)
        ink.color = 0xFFC4C4C4.toInt()
        val lines = 24 + (pageIndex * 7) % 12
        for (line in 0 until lines) canvas.drawRect(60f, 110f + line * 22f, 535f, 118f + line * 22f, ink)
        if (pageIndex % 4 == 3) {
            ink.color = 0xFFE3E3E3.toInt()
            canvas.drawRect(60f, 680f, 535f, 790f, ink)
        }
    }

    override suspend fun outline() = listOf(
        PdfOutlineEntry("Introduction", 0, 0),
        PdfOutlineEntry("Part one: Big Brother", 0, 2),
        PdfOutlineEntry("Winston's diary", 1, 3),
        PdfOutlineEntry("The Ministry of Truth", 1, 6),
        PdfOutlineEntry("Part two: Julia", 0, 9),
        PdfOutlineEntry("The room above the shop", 1, 11),
        PdfOutlineEntry("Part three: Room 101", 0, 15),
        PdfOutlineEntry("Sources", 0, 22),
    )

    override fun close() = Unit

    companion object {
        /** As in the ImportPDF artboard: 24 pages, pages 5 and 12 left out. */
        fun choices(target: PdfImportTarget = PdfImportTarget.NewNotebook(), notebooks: List<NotebookMeta> = emptyList()) =
            ImportChoices(pageCount = 24, defaultTitle = "Orwell 1984 Analyse", target = target, notebooks = notebooks).apply {
                toggle(4)
                toggle(11)
            }
    }
}
