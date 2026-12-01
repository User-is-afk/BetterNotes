package me.myraclez.betternotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EraserTest {
    private fun pageWith(vararg strokes: StrokeRecord) = PageContent.replay(listOf(PageLogEntry(added = strokes.toList())))

    @Test
    fun strokeEraserRemovesTouchedStrokeOnly() {
        val page = pageWith(line(1, 0f, 100f, 50f), line(2, 0f, 100f, 200f))

        val change = Eraser.eraseStrokes(page, 50f, 40f, 50f, 60f, radius = 2f)

        assertEquals(listOf(1L), change.removed.map { it.id })
        assertTrue(change.added.isEmpty())
    }

    @Test
    fun strokeEraserMissesStrokeOutOfReach() {
        val page = pageWith(line(1, 0f, 100f, 50f, size = 2f))

        // Stroke edge is at y = 51; eraser circle reaches down to y = 55 - 3 = 52.
        assertTrue(Eraser.eraseStrokes(page, 50f, 55f, 60f, 55f, radius = 3f).removed.isEmpty())
    }

    @Test
    fun eraserCrossingBetweenInputPointsStillHits() {
        // Inputs are 100 apart; the eraser crosses the middle of the segment, far from any input point.
        val page = pageWith(line(1, 0f, 100f, 50f, points = 2))

        assertEquals(1, Eraser.eraseStrokes(page, 50f, 0f, 50f, 100f, radius = 1f).removed.size)
    }

    @Test
    fun preciseEraserSplitsStrokeInTwo() {
        val page = pageWith(line(1, 0f, 100f, 50f, points = 11, size = 2f))

        val change = Eraser.erasePrecise(page, 50f, 0f, 50f, 100f, radius = 1f)

        assertEquals(listOf(1L), change.removed.map { it.id })
        assertEquals(2, change.added.size)
        val left = change.added[0]
        val right = change.added[1]
        assertTrue(left.xs.all { it < 50f })
        assertTrue(right.xs.all { it > 50f })
        assertEquals(0, right.times[0])
        assertTrue(left.id > 1 && right.id > left.id)
    }

    @Test
    fun preciseEraserDropsTinyPieces() {
        val page = pageWith(line(1, 0f, 20f, 50f, points = 3, size = 2f))

        // Erases the middle point; each side keeps one point, which is too small to keep.
        val change = Eraser.erasePrecise(page, 10f, 40f, 10f, 60f, radius = 1f)

        assertEquals(1, change.removed.size)
        assertTrue(change.added.isEmpty())
    }

    @Test
    fun lassoNeedsMostOfTheStrokeInside() {
        val stroke = line(1, 0f, 100f, 50f)
        val squareXs = floatArrayOf(-10f, 110f, 110f, -10f)
        val squareYs = floatArrayOf(0f, 0f, 100f, 100f)
        val halfXs = floatArrayOf(-10f, 50f, 50f, -10f)

        assertTrue(StrokeHitTest.insidePolygon(stroke, squareXs, squareYs))
        assertFalse(StrokeHitTest.insidePolygon(stroke, halfXs, squareYs))
    }

    @Test
    fun segmentDistanceIsZeroWhenSegmentsCross() {
        assertEquals(0f, Geometry.segmentDistance(0f, 0f, 10f, 10f, 0f, 10f, 10f, 0f), 0f)
    }

    @Test
    fun boundsIncludeHalfTheBrushSize() {
        val stroke = line(1, 0f, 10f, 5f, size = 4f)

        assertEquals(Bounds(-2f, 3f, 12f, 7f), stroke.bounds)
    }
}
