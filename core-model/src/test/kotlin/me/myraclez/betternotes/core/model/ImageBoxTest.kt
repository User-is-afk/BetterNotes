package me.myraclez.betternotes.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageBoxTest {
    private fun image(id: Long, x: Float = 0f, y: Float = 0f) = ImageBox(id, x, y, width = 200f, height = 100f, asset = "ab12.jpg")

    @Test
    fun imagesRoundTripThroughTheCodec() {
        val entry = PageLogEntry(addedImages = listOf(image(3, 10f, 20f)), removedImageIds = longArrayOf(2))

        val decoded = ProtoCodec.decodePageLogEntry(ProtoCodec.encode(entry))

        assertEquals(image(3, 10f, 20f), decoded.addedImages.single())
        assertArrayEquals(longArrayOf(2), decoded.removedImageIds)
    }

    @Test
    fun imagesReplayShareIdsAndSurviveSnapshots() {
        val page = PageContent.replay(listOf(PageLogEntry(addedImages = listOf(image(7)), addedTexts = emptyList())))

        assertEquals(8L, page.nextStrokeId())
        assertEquals(listOf(image(7)), PageContent.replay(listOf(page.snapshot(0))).images.toList())
    }

    @Test
    fun moveIsUndoable() {
        val page = PageContent.replay(listOf(PageLogEntry(addedImages = listOf(image(1)))))
        val before = requireNotNull(page.image(1))
        val move = PageChange(emptyList(), emptyList(), addedImages = listOf(before.moved(30f, 40f)), removedImages = listOf(before))
        page.apply(move, 0)
        assertEquals(30f, page.image(1)?.x)

        page.apply(move.inverse(), 0)

        assertEquals(before, page.image(1))
    }

    @Test
    fun resizeKeepsTheAspectRatioAndAMinimum() {
        assertEquals(50f, image(1).resizedToWidth(100f).height)
        assertEquals(ImageBox.MIN_SIZE, image(1).resizedToWidth(1f).width)
    }

    @Test
    fun fittedSizeKeepsAspectWithinTheBox() {
        val (w, h) = ImageBox.fittedSize(4000, 3000, maxWidth = 300f, maxHeight = 300f)

        assertEquals(300f, w, 0.01f)
        assertEquals(225f, h, 0.01f)
    }

    @Test
    fun imageAtFindsTheTopMostAndMergedChangesCancel() {
        val page = PageContent.replay(listOf(PageLogEntry(addedImages = listOf(image(1), image(2, x = 100f)))))
        assertEquals(2L, page.imageAt(150f, 50f)?.id)
        assertNull(page.imageAt(500f, 500f))

        val added = PageChange(emptyList(), emptyList(), addedImages = listOf(image(5)))
        val removed = PageChange(emptyList(), emptyList(), removedImages = listOf(image(5)))
        assertTrue(added.then(removed).isEmpty)
    }
}
