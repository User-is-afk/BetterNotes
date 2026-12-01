package me.myraclez.betternotes.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtoCodecTest {
    @Test
    fun pageLogEntryRoundTrips() {
        val entry = PageLogEntry(added = listOf(line(1, 0f, 100f, 50f), line(2, 10f, 20f, 30f)), removedIds = longArrayOf(7, 9), atMillis = 1234)

        val decoded = ProtoCodec.decodePageLogEntry(ProtoCodec.encode(entry))

        assertEquals(2, decoded.added.size)
        assertTrue(decoded.added[0].contentEquals(entry.added[0]))
        assertTrue(decoded.added[1].contentEquals(entry.added[1]))
        assertArrayEquals(longArrayOf(7, 9), decoded.removedIds)
        assertEquals(1234, decoded.atMillis)
    }

    @Test
    fun strokeWithoutPressureKeepsEmptyArrays() {
        val stroke = StrokeRecord(1, BrushKind.HIGHLIGHTER, PenColors.HIGHLIGHT_YELLOW, 12f, floatArrayOf(1f, 2f), floatArrayOf(3f, 4f), intArrayOf(0, 5))

        val decoded = ProtoCodec.decodePageLogEntry(ProtoCodec.encode(PageLogEntry(added = listOf(stroke)))).added.single()

        assertTrue(decoded.contentEquals(stroke))
        assertEquals(0, decoded.pressures.size)
    }

    @Test
    fun negativeColorsSurvive() {
        val stroke = line(1, 0f, 1f, 0f).withColor(1, 0xFFE5322D.toInt())

        val decoded = ProtoCodec.decodePageLogEntry(ProtoCodec.encode(PageLogEntry(added = listOf(stroke)))).added.single()

        assertEquals(0xFFE5322D.toInt(), decoded.color)
    }

    @Test
    fun notebookMetaRoundTrips() {
        val meta = NotebookMeta(
            id = "abc",
            title = "Deutsch",
            createdAtMillis = 1,
            modifiedAtMillis = 2,
            coverColor = CoverColors.all[3],
            favorite = true,
            pages = listOf(PageMeta(id = "p1"), PageMeta(id = "p2", template = PaperTemplate.GRID, paperColor = PaperColors.WHITE)),
        )

        assertEquals(meta, ProtoCodec.decodeNotebookMeta(ProtoCodec.encode(meta)))
    }

    @Test
    fun emptyEntryEncodesToNothing() {
        // Defaults are not written, so an empty record costs only its frame header in the log.
        assertEquals(0, ProtoCodec.encode(PageLogEntry()).size)
    }

    // --- Decision 0007: text boxes, and logs written before they existed ---------------------------------

    /** An entry written by the version before text boxes (one 3-point stroke, removed ids 1 and 2). */
    private val oldFormat = (
        "0a3d080310011d111111ff25000000402a0c00000000000048420000c842320c0000484200004842000048423a03000810420c" +
            "0000003f0000003f0000003f120201021880d095ffbc31"
        ).chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun logsFromBeforeTextBoxesStillDecode() {
        val decoded = ProtoCodec.decodePageLogEntry(oldFormat)

        assertTrue(decoded.added.single().contentEquals(line(3, 0f, 100f, 50f, points = 3)))
        assertArrayEquals(longArrayOf(1, 2), decoded.removedIds)
        assertEquals(1_700_000_000_000, decoded.atMillis)
        assertTrue(decoded.addedTexts.isEmpty())
        assertEquals(0, decoded.removedTextIds.size)
    }

    @Test
    fun entriesWithoutTextBoxesEncodeExactlyAsBefore() {
        val entry = PageLogEntry(added = listOf(line(3, 0f, 100f, 50f, points = 3)), removedIds = longArrayOf(1, 2), atMillis = 1_700_000_000_000)

        assertArrayEquals(oldFormat, ProtoCodec.encode(entry))
    }

    @Test
    fun textBoxesRoundTrip() {
        val box = TextBox(id = 5, x = 10f, y = 20f, width = 200f, height = 38.5f, text = "Grüße\nzwei Zeilen", color = 0xFFE5322D.toInt(), fontSize = 18f)
        val entry = PageLogEntry(addedTexts = listOf(box), removedTextIds = longArrayOf(4))

        val decoded = ProtoCodec.decodePageLogEntry(ProtoCodec.encode(entry))

        assertEquals(box, decoded.addedTexts.single())
        assertArrayEquals(longArrayOf(4), decoded.removedTextIds)
    }
}
