package me.myraclez.betternotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextBoxTest {
    private fun box(id: Long, x: Float = 0f, y: Float = 0f, text: String = "Hallo") =
        TextBox(id, x, y, width = 100f, height = 20f, text = text, color = PenColors.BLACK)

    @Test
    fun textsReplayAndShareTheIdCounterWithStrokes() {
        val page = PageContent.replay(listOf(PageLogEntry(added = listOf(line(1, 0f, 10f, 0f)), addedTexts = listOf(box(4)))))

        assertEquals(listOf(4L), page.texts.map { it.id })
        assertEquals(5L, page.nextStrokeId())
    }

    @Test
    fun editingATextReplacesItUnderTheSameId() {
        val page = PageContent.replay(listOf(PageLogEntry(addedTexts = listOf(box(1)))))
        val before = requireNotNull(page.text(1))

        page.apply(PageChange(emptyList(), emptyList(), addedTexts = listOf(before.copy(text = "Neu")), removedTexts = listOf(before)), 0)

        assertEquals("Neu", page.text(1)?.text)
        assertEquals(1, page.texts.size)
    }

    @Test
    fun undoOfATextEditRestoresTheOldText() {
        val page = PageContent.replay(listOf(PageLogEntry(addedTexts = listOf(box(1)))))
        val before = requireNotNull(page.text(1))
        val edit = PageChange(emptyList(), emptyList(), addedTexts = listOf(before.moved(5f, 5f)), removedTexts = listOf(before))
        page.apply(edit, 0)

        page.apply(edit.inverse(), 0)

        assertEquals(before, page.text(1))
    }

    @Test
    fun textAtFindsTheTopMostBox() {
        val page = PageContent.replay(listOf(PageLogEntry(addedTexts = listOf(box(1, text = "unten"), box(2, x = 50f, text = "oben")))))

        assertEquals("oben", page.textAt(60f, 10f)?.text)
        assertEquals("unten", page.textAt(10f, 10f)?.text)
        assertNull(page.textAt(500f, 500f))
    }

    @Test
    fun snapshotKeepsTexts() {
        val page = PageContent.replay(listOf(PageLogEntry(addedTexts = listOf(box(1)), added = listOf(line(2, 0f, 1f, 0f)))))

        val restored = PageContent.replay(listOf(page.snapshot(0)))

        assertEquals(page.texts.toList(), restored.texts.toList())
        assertEquals(1, restored.size)
    }

    @Test
    fun mergedChangesCancelATextAddedThenRemoved() {
        val added = PageChange(emptyList(), emptyList(), addedTexts = listOf(box(1)))
        val removed = PageChange(emptyList(), emptyList(), removedTexts = listOf(box(1)))

        assertTrue(added.then(removed).isEmpty)
    }

    @Test
    fun changeBoundsIncludeTexts() {
        val change = PageChange(emptyList(), emptyList(), addedTexts = listOf(box(1, x = 10f, y = 30f)))

        assertEquals(Bounds(10f, 30f, 110f, 50f), change.bounds())
    }
}
