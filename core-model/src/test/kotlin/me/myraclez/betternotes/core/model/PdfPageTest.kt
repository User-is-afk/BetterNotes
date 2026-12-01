package me.myraclez.betternotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PDF pages in `notebook.pb` (decision 0013). */
class PdfPageTest {
    private val asset = "a".repeat(64) + ".pdf"

    private val paperNotebook = NotebookMeta(
        id = "n", title = "PDF", createdAtMillis = 5, modifiedAtMillis = 6, coverColor = CoverColors.all[3],
        pages = listOf(
            PageMeta(id = "p1", template = PaperTemplate.GRID, width = 612f, height = 792f, paperColor = PaperColors.WHITE),
            PageMeta(id = "p2"),
        ),
    )

    @Test
    fun paperPagesEncodeExactlyAsBeforePdfPages() {
        // Captured from the encoder before `PageMeta.pdf` existed.
        val before = "0a016e1203504446180520062d934e1cff3a150a02703110021d0000194425000046442dffffffff3a040a027032"

        assertEquals(before, hex(ProtoCodec.encode(paperNotebook)))
        assertEquals(paperNotebook, ProtoCodec.decodeNotebookMeta(bytes(before)))
    }

    @Test
    fun pdfPagesRoundTrip() {
        val pdfPage = PageMeta.fromPdf(asset, pageIndex = 4, width = 595.28f, height = 841.89f)
        val notebook = paperNotebook.copy(pages = paperNotebook.pages + pdfPage)

        val decoded = ProtoCodec.decodeNotebookMeta(ProtoCodec.encode(notebook))

        assertEquals(notebook, decoded)
        assertEquals(PdfBackground(asset, 4), decoded.pages.last().pdf)
    }

    @Test
    fun firstPdfPageStillRecordsItsBackground() {
        // Page index 0 is the default and is not written; the background message itself must still be there.
        val page = PageMeta.fromPdf(asset, pageIndex = 0, width = 100f, height = 200f)

        assertEquals(PdfBackground(asset, 0), ProtoCodec.decodeNotebookMeta(ProtoCodec.encode(paperNotebook.copy(pages = listOf(page)))).pages.single().pdf)
    }

    @Test
    fun pdfPagesAreBlankWhitePaperInThePdfSize() {
        val page = PageMeta.fromPdf(asset, pageIndex = 2, width = 300f, height = 400f)

        assertTrue(page.isPdfPage)
        assertEquals(PaperTemplate.BLANK, page.template)
        assertEquals(PaperColors.WHITE, page.paperColor)
        assertEquals(300f, page.width)
        assertEquals(400f, page.height)
    }

    @Test
    fun theNextPageIsPaperOfTheSameSize() {
        val pdfPage = PageMeta.fromPdf(asset, pageIndex = 2, width = 300f, height = 400f)

        val next = pdfPage.nextPaperPage()

        assertFalse(next.isPdfPage)
        assertNull(next.pdf)
        assertNotEquals(pdfPage.id, next.id)
        assertEquals(pdfPage.copy(id = next.id, pdf = null), next)
    }

    @Test
    fun linksAreOnUnlessTurnedOffAndPagesFromBeforeKeepThem() {
        val kept = PageMeta.fromPdf(asset, pageIndex = 1, width = 100f, height = 200f)
        val off = PageMeta.fromPdf(asset, pageIndex = 1, width = 100f, height = 200f, keepLinks = false)

        assertEquals(false, kept.pdf?.linksOff)
        assertEquals(true, off.pdf?.linksOff)
        val decoded = ProtoCodec.decodeNotebookMeta(ProtoCodec.encode(paperNotebook.copy(pages = listOf(kept, off)))).pages
        assertEquals(listOf(kept, off), decoded)
        // The flag adds bytes only when it is on: a page with links is encoded as before M2-T8.
        assertEquals(
            ProtoCodec.encode(paperNotebook.copy(pages = listOf(kept))).size + 2,
            ProtoCodec.encode(paperNotebook.copy(pages = listOf(kept.copy(id = off.id, pdf = off.pdf)))).size,
        )
    }

    @Test
    fun aCoverPictureRoundTripsAndIsAbsentByDefault() {
        val withCover = paperNotebook.copy(coverImage = "b".repeat(64) + ".png")

        assertEquals(withCover, ProtoCodec.decodeNotebookMeta(ProtoCodec.encode(withCover)))
        assertEquals("", paperNotebook.coverImage)
    }

    private fun hex(data: ByteArray) = data.joinToString("") { "%02x".format(it) }

    private fun bytes(text: String) = ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
