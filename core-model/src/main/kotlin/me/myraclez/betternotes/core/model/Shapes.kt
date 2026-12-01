package me.myraclez.betternotes.core.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A clean shape found in a hand-drawn stroke, in page units (decision 0009). */
sealed interface Shape {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float) : Shape

    /** A closed polygon; corners in drawing order. */
    class Polygon(val xs: FloatArray, val ys: FloatArray) : Shape {
        init {
            require(xs.size == ys.size && xs.size >= 3) { "A polygon needs at least three corners" }
        }

        val corners: Int get() = xs.size
    }

    /** Axis-aligned ellipse; a circle when `rx == ry`. */
    data class Ellipse(val cx: Float, val cy: Float, val rx: Float, val ry: Float) : Shape
}

/** Finds a line, triangle, quadrilateral or ellipse in stroke points. Returns null for anything else. */
object ShapeRecognizer {
    fun recognize(xs: FloatArray, ys: FloatArray): Shape? {
        val count = xs.size
        if (count < 2 || ys.size != count) return null
        val bounds = Bounds.of(xs, ys)
        val diagonal = hypot(bounds.width, bounds.height)
        if (diagonal < MIN_SIZE) return null
        val chord = hypot(xs[count - 1] - xs[0], ys[count - 1] - ys[0])
        if (chord >= LINE_MIN_CHORD * diagonal) return line(xs, ys, chord)
        if (chord > CLOSE_MAX_GAP * diagonal || count < MIN_CLOSED_POINTS) return null
        return polygon(xs, ys, diagonal) ?: ellipse(xs, ys, bounds)
    }

    private fun line(xs: FloatArray, ys: FloatArray, chord: Float): Shape? {
        val last = xs.size - 1
        var deviation = 0f
        for (i in 1 until last) {
            deviation = max(deviation, segmentDistance(xs[i], ys[i], xs[0], ys[0], xs[last], ys[last]))
        }
        if (deviation > LINE_MAX_DEVIATION * chord) return null
        var x1 = xs[0]
        var y1 = ys[0]
        var x2 = xs[last]
        var y2 = ys[last]
        val angle = abs(atan2(y2 - y1, x2 - x1)) * DEGREES
        when {
            angle < AXIS_SNAP_DEGREES || angle > 180 - AXIS_SNAP_DEGREES -> (y1 + y2).div(2).let { y1 = it; y2 = it }
            abs(angle - 90) < AXIS_SNAP_DEGREES -> (x1 + x2).div(2).let { x1 = it; x2 = it }
        }
        return Shape.Line(x1, y1, x2, y2)
    }

    private fun polygon(xs: FloatArray, ys: FloatArray, diagonal: Float): Shape? {
        val corners = simplify(xs, ys, POLYGON_EPSILON * diagonal)
        corners.removeAt(corners.size - 1) // The stroke ends where it started.
        mergeStraightCorners(corners, xs, ys, diagonal)
        if (corners.size !in 3..4) return null
        val cx = FloatArray(corners.size) { xs[corners[it]] }
        val cy = FloatArray(corners.size) { ys[corners[it]] }
        if (!fits(xs, ys, cx, cy, diagonal)) return null
        return if (corners.size == 4 && isAxisAligned(cx, cy)) rectangle(cx, cy) else Shape.Polygon(cx, cy)
    }

    private fun ellipse(xs: FloatArray, ys: FloatArray, bounds: Bounds): Shape? {
        var rx = bounds.width / 2
        var ry = bounds.height / 2
        if (min(rx, ry) < ELLIPSE_MIN_ROUNDNESS * max(rx, ry)) return null
        val cx = bounds.centerX
        val cy = bounds.centerY
        var error = 0f
        for (i in xs.indices) {
            val dx = (xs[i] - cx) / rx
            val dy = (ys[i] - cy) / ry
            error += abs(sqrt(dx * dx + dy * dy) - 1)
        }
        if (error / xs.size > ELLIPSE_MAX_ERROR) return null
        if (abs(rx - ry) <= CIRCLE_SNAP * max(rx, ry)) (rx + ry).div(2).let { rx = it; ry = it }
        return Shape.Ellipse(cx, cy, rx, ry)
    }

    /** Ramer–Douglas–Peucker: indices of the points that keep the path within `epsilon`. */
    private fun simplify(xs: FloatArray, ys: FloatArray, epsilon: Float): MutableList<Int> {
        val keep = BooleanArray(xs.size)
        keep[0] = true
        keep[xs.size - 1] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to xs.size - 1)
        while (stack.isNotEmpty()) {
            val (from, to) = stack.removeLast()
            var farthest = -1
            var distance = epsilon
            for (i in from + 1 until to) {
                val d = segmentDistance(xs[i], ys[i], xs[from], ys[from], xs[to], ys[to])
                if (d > distance) {
                    distance = d
                    farthest = i
                }
            }
            if (farthest >= 0) {
                keep[farthest] = true
                stack.addLast(from to farthest)
                stack.addLast(farthest to to)
            }
        }
        return keep.indices.filterTo(mutableListOf()) { keep[it] }
    }

    /** Drops corners that are nearly straight or too close to the next one (the start mid-edge, small wobbles). */
    private fun mergeStraightCorners(corners: MutableList<Int>, xs: FloatArray, ys: FloatArray, diagonal: Float) {
        var changed = true
        while (changed && corners.size > 2) {
            changed = false
            for (k in corners.indices) {
                val prev = corners[(k - 1 + corners.size) % corners.size]
                val here = corners[k]
                val next = corners[(k + 1) % corners.size]
                val close = hypot(xs[next] - xs[here], ys[next] - ys[here]) < MIN_SIDE * diagonal
                if (close || turn(xs, ys, prev, here, next) < MIN_TURN_DEGREES) {
                    corners.removeAt(k)
                    changed = true
                    break
                }
            }
        }
    }

    private fun turn(xs: FloatArray, ys: FloatArray, prev: Int, here: Int, next: Int): Float {
        val a = atan2(ys[here] - ys[prev], xs[here] - xs[prev])
        val b = atan2(ys[next] - ys[here], xs[next] - xs[here])
        var d = abs(b - a) * DEGREES
        if (d > 180) d = 360 - d
        return d
    }

    /** Every drawn point lies close to the polygon outline. */
    private fun fits(xs: FloatArray, ys: FloatArray, cx: FloatArray, cy: FloatArray, diagonal: Float): Boolean {
        var total = 0f
        for (i in xs.indices) {
            var nearest = Float.MAX_VALUE
            for (k in cx.indices) {
                val n = (k + 1) % cx.size
                nearest = min(nearest, segmentDistance(xs[i], ys[i], cx[k], cy[k], cx[n], cy[n]))
            }
            if (nearest > POLYGON_MAX_DEVIATION * diagonal) return false
            total += nearest
        }
        return total / xs.size <= POLYGON_MAX_MEAN_DEVIATION * diagonal
    }

    private fun isAxisAligned(cx: FloatArray, cy: FloatArray): Boolean = cx.indices.all { k ->
        val n = (k + 1) % cx.size
        val angle = abs(atan2(cy[n] - cy[k], cx[n] - cx[k])) * DEGREES
        min(min(angle, abs(angle - 90)), 180 - angle) < RECTANGLE_SNAP_DEGREES
    }

    private fun rectangle(cx: FloatArray, cy: FloatArray): Shape.Polygon {
        val sx = cx.sorted()
        val sy = cy.sorted()
        val left = (sx[0] + sx[1]) / 2
        val right = (sx[2] + sx[3]) / 2
        val top = (sy[0] + sy[1]) / 2
        val bottom = (sy[2] + sy[3]) / 2
        return Shape.Polygon(floatArrayOf(left, right, right, left), floatArrayOf(top, top, bottom, bottom))
    }

    internal fun segmentDistance(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }

    private const val DEGREES = (180 / PI).toFloat()

    /** Smaller strokes (dots, short ticks) are never shapes. Page units. */
    private const val MIN_SIZE = 8f
    private const val MIN_CLOSED_POINTS = 8

    /** Shares of the stroke's bounding-box diagonal (or of the line length). */
    private const val LINE_MIN_CHORD = 0.8f
    private const val LINE_MAX_DEVIATION = 0.06f
    private const val CLOSE_MAX_GAP = 0.25f
    private const val POLYGON_EPSILON = 0.05f
    private const val POLYGON_MAX_DEVIATION = 0.08f
    private const val POLYGON_MAX_MEAN_DEVIATION = 0.03f
    private const val MIN_SIDE = 0.08f
    private const val ELLIPSE_MAX_ERROR = 0.12f
    private const val ELLIPSE_MIN_ROUNDNESS = 0.1f
    private const val CIRCLE_SNAP = 0.12f

    private const val AXIS_SNAP_DEGREES = 4f
    private const val RECTANGLE_SNAP_DEGREES = 10f
    private const val MIN_TURN_DEGREES = 35f
}

/** Turns a [Shape] into a stroke that the normal ink pipeline draws and stores (decision 0009). */
object ShapeStrokes {
    fun build(
        id: Long,
        shape: Shape,
        brush: BrushKind,
        color: Int,
        size: Float,
        pressure: Float? = null,
        inputTool: Int = InputTool.STYLUS,
        epsilon: Float = StrokeRecord.DEFAULT_EPSILON,
    ): StrokeRecord {
        val points = Points()
        when (shape) {
            is Shape.Line -> points.path(floatArrayOf(shape.x1, shape.x2), floatArrayOf(shape.y1, shape.y2), closed = false, corners = false)
            is Shape.Polygon -> points.path(shape.xs, shape.ys, closed = true, corners = true)
            is Shape.Ellipse -> {
                val circumference = (2 * PI * sqrt((shape.rx * shape.rx + shape.ry * shape.ry) / 2)).toFloat()
                val n = max(MIN_ELLIPSE_POINTS, ceil(circumference / STEP).toInt())
                val ex = FloatArray(n) { shape.cx + shape.rx * cos(2 * PI * it / n).toFloat() }
                val ey = FloatArray(n) { shape.cy + shape.ry * sin(2 * PI * it / n).toFloat() }
                points.path(ex, ey, closed = true, corners = false)
            }
        }
        val count = points.size
        return StrokeRecord(
            id = id,
            brush = brush,
            color = color,
            size = size,
            xs = points.xs.copyOf(count),
            ys = points.ys.copyOf(count),
            times = points.times.copyOf(count),
            pressures = if (pressure == null) FloatArray(0) else FloatArray(count) { pressure },
            inputTool = inputTool,
            epsilon = epsilon,
        )
    }

    private class Points {
        var xs = FloatArray(64)
        var ys = FloatArray(64)
        var times = IntArray(64)
        var size = 0
        private var clock = 0f

        fun path(vx: FloatArray, vy: FloatArray, closed: Boolean, corners: Boolean) {
            add(vx[0], vy[0], 0f)
            val segments = if (closed) vx.size else vx.size - 1
            for (k in 0 until segments) {
                val n = (k + 1) % vx.size
                val length = hypot(vx[n] - vx[k], vy[n] - vy[k])
                val steps = max(1, ceil(length / STEP).toInt())
                if (corners && length > 0f) {
                    // A pause just after each corner lets the brush reach it, so the corner stays sharp.
                    val t = CORNER_NUDGE / length
                    add(vx[k] + (vx[n] - vx[k]) * t, vy[k] + (vy[n] - vy[k]) * t, CORNER_PAUSE_MS)
                }
                for (s in 1..steps) {
                    val t = s.toFloat() / steps
                    add(vx[k] + (vx[n] - vx[k]) * t, vy[k] + (vy[n] - vy[k]) * t, length / steps / SPEED)
                }
            }
        }

        private fun add(x: Float, y: Float, elapsedMs: Float) {
            if (size == xs.size) {
                xs = xs.copyOf(size * 2)
                ys = ys.copyOf(size * 2)
                times = times.copyOf(size * 2)
            }
            clock += elapsedMs
            xs[size] = x
            ys[size] = y
            times[size] = if (size == 0) 0 else max(times[size - 1] + 1, clock.toInt())
            size++
        }
    }

    /** Distance between generated points, page units. */
    private const val STEP = 2f

    /** Pen speed the timestamps pretend, page units per millisecond (an ordinary writing speed). */
    private const val SPEED = 0.4f
    private const val CORNER_NUDGE = 0.05f
    private const val CORNER_PAUSE_MS = 30f
    private const val MIN_ELLIPSE_POINTS = 32
}
