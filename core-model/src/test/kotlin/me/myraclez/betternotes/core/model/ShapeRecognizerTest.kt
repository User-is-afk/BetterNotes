package me.myraclez.betternotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class ShapeRecognizerTest {
    /** Hand-drawn imitation: points every `step` units along the corners, with a little shake. */
    private fun drawn(vararg corners: Pair<Float, Float>, step: Float = 2f, shake: Float = 1f, seed: Int = 1): Pair<FloatArray, FloatArray> {
        val random = Random(seed)
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        for (k in 0 until corners.size - 1) {
            val (ax, ay) = corners[k]
            val (bx, by) = corners[k + 1]
            val n = maxOf(1, (hypot(bx - ax, by - ay) / step).toInt())
            for (s in 0 until n) {
                val t = s.toFloat() / n
                xs += ax + (bx - ax) * t + (random.nextFloat() - 0.5f) * shake
                ys += ay + (by - ay) * t + (random.nextFloat() - 0.5f) * shake
            }
        }
        xs += corners.last().first
        ys += corners.last().second
        return xs.toFloatArray() to ys.toFloatArray()
    }

    private fun ellipsePoints(cx: Float, cy: Float, rx: Float, ry: Float, turns: Double = 1.05, shake: Float = 1.5f): Pair<FloatArray, FloatArray> {
        val random = Random(3)
        val n = 120
        val xs = FloatArray(n + 1)
        val ys = FloatArray(n + 1)
        for (i in 0..n) {
            val a = 2 * PI * turns * i / n + 0.4
            xs[i] = cx + rx * cos(a).toFloat() + (random.nextFloat() - 0.5f) * shake
            ys[i] = cy + ry * sin(a).toFloat() + (random.nextFloat() - 0.5f) * shake
        }
        return xs to ys
    }

    private fun recognize(points: Pair<FloatArray, FloatArray>) = ShapeRecognizer.recognize(points.first, points.second)

    @Test
    fun slantedLineStaysSlanted() {
        val shape = recognize(drawn(10f to 10f, 110f to 60f)) as Shape.Line
        assertEquals(10f, shape.x1, 1f)
        assertEquals(60f, shape.y2, 1f)
    }

    @Test
    fun nearlyHorizontalLineSnapsFlat() {
        val shape = recognize(drawn(10f to 50f, 200f to 55f)) as Shape.Line
        assertEquals(shape.y1, shape.y2, 0f)
    }

    @Test
    fun nearlyVerticalLineSnapsUpright() {
        val shape = recognize(drawn(40f to 10f, 44f to 150f)) as Shape.Line
        assertEquals(shape.x1, shape.x2, 0f)
    }

    @Test
    fun rectangleStartedMidEdgeWithOvershootBecomesAxisAligned() {
        val shape = recognize(drawn(60f to 20f, 120f to 21f, 119f to 90f, 21f to 88f, 20f to 22f, 75f to 21f)) as Shape.Polygon
        assertEquals(4, shape.corners)
        val bounds = Bounds.of(shape.xs, shape.ys)
        assertEquals(20f, bounds.left, 2f)
        assertEquals(120f, bounds.right, 2f)
        assertEquals(21f, bounds.top, 2f)
        assertEquals(89f, bounds.bottom, 2f)
        assertTrue(shape.xs.toSet().size == 2 && shape.ys.toSet().size == 2)
    }

    @Test
    fun rotatedSquareKeepsItsCorners() {
        val shape = recognize(drawn(100f to 20f, 160f to 80f, 100f to 140f, 40f to 80f, 100f to 21f)) as Shape.Polygon
        assertEquals(4, shape.corners)
        assertTrue(shape.xs.toSet().size > 2)
    }

    @Test
    fun triangle() {
        val shape = recognize(drawn(50f to 10f, 100f to 100f, 0f to 100f, 49f to 12f)) as Shape.Polygon
        assertEquals(3, shape.corners)
    }

    @Test
    fun roughCircleBecomesACircle() {
        val shape = recognize(ellipsePoints(100f, 100f, 50f, 47f)) as Shape.Ellipse
        assertEquals(shape.rx, shape.ry, 0f)
        assertEquals(100f, shape.cx, 3f)
        assertEquals(48.5f, shape.rx, 3f)
    }

    @Test
    fun wideEllipseStaysWide() {
        val shape = recognize(ellipsePoints(100f, 100f, 80f, 30f)) as Shape.Ellipse
        assertEquals(80f, shape.rx, 3f)
        assertEquals(30f, shape.ry, 3f)
    }

    @Test
    fun openCornerIsNotAShape() {
        assertNull(recognize(drawn(10f to 10f, 10f to 100f, 100f to 100f)))
    }

    @Test
    fun handwritingIsNotAShape() {
        assertNull(recognize(drawn(0f to 0f, 30f to 40f, 10f to 50f, 50f to 0f, 60f to 45f, 40f to 30f, 80f to 10f, 5f to 5f)))
    }

    @Test
    fun dotIsNotAShape() {
        assertNull(recognize(drawn(10f to 10f, 12f to 11f)))
    }

    @Test
    fun pentagonIsNeverMadeATriangleOrQuadrilateral() {
        // A regular pentagon is round enough to pass as a circle; it must not lose a corner.
        val corners = (0..5).map { i ->
            val a = 2 * PI * i / 5 - PI / 2
            (100 + 60 * cos(a)).toFloat() to (100 + 60 * sin(a)).toFloat()
        }.toTypedArray()
        assertTrue(recognize(drawn(*corners)) !is Shape.Polygon)
    }
}
