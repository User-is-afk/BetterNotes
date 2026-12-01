package me.myraclez.betternotes.ink

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPainterTest {
    @Test
    fun aTileInsideThePageIsCoveredCompletely() {
        // 256 px tile at 2× zoom starting at page point (64, 64) of an A4 page.
        val area = PdfPainter.pageAreaInPixels(595f, 842f, left = 64f, top = 64f, scale = 2f)

        assertEquals(PdfPainter.PixelArea(-128f, -128f, 1062f, 1556f), area)
    }

    @Test
    fun aTileAtThePageEdgeStopsWhereThePageEnds() {
        // The last column of a 100-unit-wide page at 1×: the tile starts at 64, the page ends 36 px in.
        val area = PdfPainter.pageAreaInPixels(100f, 100f, left = 64f, top = 0f, scale = 1f)

        assertEquals(36f, area.right)
        assertEquals(100f, area.bottom)
    }

    @Test
    fun aThumbnailCoversExactlyThePage() {
        val area = PdfPainter.pageAreaInPixels(300f, 400f, left = 0f, top = 0f, scale = 0.5f)

        assertEquals(PdfPainter.PixelArea(0f, 0f, 150f, 200f), area)
    }
}
