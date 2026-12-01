package me.myraclez.betternotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageContentTest {
    @Test
    fun replayAppliesAddsAndRemovesInOrder() {
        val page = PageContent.replay(
            listOf(
                PageLogEntry(added = listOf(line(1, 0f, 10f, 0f), line(2, 0f, 10f, 10f))),
                PageLogEntry(removedIds = longArrayOf(1)),
                PageLogEntry(added = listOf(line(3, 0f, 10f, 20f))),
            ),
        )

        assertEquals(listOf(2L, 3L), page.strokes.map { it.id })
        assertNull(page[1])
        assertEquals(3, page.appliedEntries)
    }

    @Test
    fun nextIdIsAboveEveryIdSeenEvenAfterRemoval() {
        val page = PageContent.replay(listOf(PageLogEntry(added = listOf(line(5, 0f, 1f, 0f))), PageLogEntry(removedIds = longArrayOf(5))))

        assertEquals(6L, page.nextStrokeId())
        assertEquals(7L, page.nextStrokeId())
    }

    @Test
    fun snapshotRecreatesThePage() {
        val page = PageContent.replay(listOf(PageLogEntry(added = listOf(line(1, 0f, 1f, 0f), line(2, 0f, 1f, 5f))), PageLogEntry(removedIds = longArrayOf(1))))

        val copy = PageContent.replay(listOf(page.snapshot(0)))

        assertEquals(page.strokes.map { it.id }, copy.strokes.map { it.id })
    }

    @Test
    fun strokesInReturnsOnlyOverlappingStrokes() {
        val page = PageContent.replay(listOf(PageLogEntry(added = listOf(line(1, 0f, 10f, 0f), line(2, 100f, 110f, 100f)))))

        assertEquals(listOf(1L), page.strokesIn(Bounds(5f, -1f, 6f, 1f)).map { it.id })
    }

    @Test
    fun undoAndRedoInvertChanges() {
        val page = PageContent()
        val history = UndoHistory()
        val stroke = line(page.nextStrokeId(), 0f, 10f, 0f)
        val change = PageChange(added = listOf(stroke), removed = emptyList())
        page.apply(change, 0)
        history.record(change)

        page.apply(requireNotNull(history.undo()), 0)
        assertEquals(0, page.size)
        assertTrue(history.canRedo)

        page.apply(requireNotNull(history.redo()), 0)
        assertEquals(1, page.size)
        assertFalse(history.canRedo)
    }

    @Test
    fun newEditClearsRedo() {
        val history = UndoHistory()
        history.record(PageChange(listOf(line(1, 0f, 1f, 0f)), emptyList()))
        history.undo()

        history.record(PageChange(listOf(line(2, 0f, 1f, 0f)), emptyList()))

        assertFalse(history.canRedo)
    }

    @Test
    fun historyIsBounded() {
        val history = UndoHistory(limit = 3)
        repeat(5) { history.record(PageChange(listOf(line(it.toLong(), 0f, 1f, 0f)), emptyList())) }

        var undos = 0
        while (history.undo() != null) undos++

        assertEquals(3, undos)
    }

    @Test
    fun mergedChangeCancelsStrokesAddedThenRemoved() {
        val a = line(1, 0f, 1f, 0f)
        val piece = line(2, 0f, 1f, 0f)
        val first = PageChange(added = listOf(piece), removed = listOf(a))
        val second = PageChange(added = emptyList(), removed = listOf(piece))

        val merged = first.then(second)

        assertEquals(emptyList<Long>(), merged.added.map { it.id })
        assertEquals(listOf(1L), merged.removed.map { it.id })
    }
}
