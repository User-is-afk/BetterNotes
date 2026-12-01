package me.myraclez.betternotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ShapeStrokesTest {
    private fun build(shape: Shape, pressure: Float? = null) =
        ShapeStrokes.build(7, shape, BrushKind.BALLPOINT_PEN, PenColors.BLUE, 2f, pressure)

    private fun StrokeRecord.assertSmooth() {
        for (i in 1 until pointCount) {
            assertTrue("time must grow", times[i] > times[i - 1])
            assertTrue("points must be close", hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]) <= 2.01f)
        }
    }

    @Test
    fun lineKeepsStyleAndEnds() {
        val stroke = build(Shape.Line(10f, 20f, 110f, 20f))
        assertEquals(7L, stroke.id)
        assertEquals(BrushKind.BALLPOINT_PEN, stroke.brush)
        assertEquals(PenColors.BLUE, stroke.color)
        assertEquals(10f, stroke.xs.first(), 0f)
        assertEquals(110f, stroke.xs.last(), 0.001f)
        assertTrue(stroke.pressures.isEmpty())
        stroke.assertSmooth()
    }

    @Test
    fun polygonClosesAtItsFirstCorner() {
        val stroke = build(Shape.Polygon(floatArrayOf(0f, 50f, 50f, 0f), floatArrayOf(0f, 0f, 30f, 30f)), pressure = 0.6f)
        assertEquals(0f, stroke.xs.last(), 0.001f)
        assertEquals(0f, stroke.ys.last(), 0.001f)
        assertEquals(Bounds(0f, 0f, 50f, 30f), Bounds.of(stroke.xs, stroke.ys))
        assertTrue(stroke.pressures.all { it == 0.6f })
        stroke.assertSmooth()
    }

    @Test
    fun ellipseStaysOnItsOutline() {
        val stroke = build(Shape.Ellipse(100f, 100f, 40f, 20f))
        for (i in 0 until stroke.pointCount) {
            val dx = (stroke.xs[i] - 100f) / 40f
            val dy = (stroke.ys[i] - 100f) / 20f
            assertEquals(1f, dx * dx + dy * dy, 0.01f)
        }
        stroke.assertSmooth()
    }
}
