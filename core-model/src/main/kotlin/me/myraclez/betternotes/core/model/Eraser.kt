package me.myraclez.betternotes.core.model

import kotlin.math.sqrt

/** Eraser hit testing on page content. Pure functions, so they are unit-tested without a device. */
object Eraser {
    /** Whole-stroke eraser: every stroke the eraser segment from (x0, y0) to (x1, y1) with `radius` touches. */
    fun eraseStrokes(page: PageContent, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float): PageChange {
        val area = segmentBounds(x0, y0, x1, y1).inflate(radius)
        val hit = page.strokesIn(area).filter { StrokeHitTest.touchesSegment(it, x0, y0, x1, y1, radius) }
        return PageChange(added = emptyList(), removed = hit)
    }

    /**
     * Precise eraser: removes the points within reach of the eraser path and splits strokes into the pieces
     * that remain. Pieces with fewer than two points are dropped. New pieces get ids from `page`.
     */
    fun erasePrecise(page: PageContent, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float): PageChange {
        val area = segmentBounds(x0, y0, x1, y1).inflate(radius)
        val removed = ArrayList<StrokeRecord>()
        val added = ArrayList<StrokeRecord>()
        for (stroke in page.strokesIn(area)) {
            val reach = radius + stroke.size / 2f
            val erased = BooleanArray(stroke.pointCount) { i ->
                Geometry.distanceToSegment(stroke.xs[i], stroke.ys[i], x0, y0, x1, y1) <= reach
            }
            if (erased.none { it }) continue
            removed += stroke
            var runStart = -1
            for (i in 0..stroke.pointCount) {
                val keep = i < stroke.pointCount && !erased[i]
                if (keep && runStart < 0) runStart = i
                if (!keep && runStart >= 0) {
                    if (i - runStart >= 2) added += stroke.slice(page.nextStrokeId(), runStart, i)
                    runStart = -1
                }
            }
        }
        return PageChange(added = added, removed = removed)
    }

    private fun segmentBounds(x0: Float, y0: Float, x1: Float, y1: Float) =
        Bounds(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1))
}

object StrokeHitTest {
    /** True when the eraser segment, grown by `radius`, touches the stroke's centre line grown by half its size. */
    fun touchesSegment(stroke: StrokeRecord, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float): Boolean {
        val reach = radius + stroke.size / 2f
        val xs = stroke.xs
        val ys = stroke.ys
        if (xs.size == 1) return Geometry.distanceToSegment(xs[0], ys[0], x0, y0, x1, y1) <= reach
        for (i in 0 until xs.size - 1) {
            if (Geometry.segmentDistance(xs[i], ys[i], xs[i + 1], ys[i + 1], x0, y0, x1, y1) <= reach) return true
        }
        return false
    }

    /** True when most input points of the stroke lie inside the closed polygon (lasso selection). */
    fun insidePolygon(stroke: StrokeRecord, polygonXs: FloatArray, polygonYs: FloatArray): Boolean {
        if (polygonXs.size < 3 || stroke.pointCount == 0) return false
        var inside = 0
        for (i in 0 until stroke.pointCount) {
            if (Geometry.pointInPolygon(stroke.xs[i], stroke.ys[i], polygonXs, polygonYs)) inside++
        }
        // Goodnotes-style tolerance: a stroke counts when at least 80% of it is inside the loop.
        return inside * 5 >= stroke.pointCount * 4
    }
}

object Geometry {
    fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        val cx = ax + t * dx - px
        val cy = ay + t * dy - py
        return sqrt(cx * cx + cy * cy)
    }

    /** Shortest distance between segments AB and CD. */
    @Suppress("LongParameterList") // Eight floats avoid allocating point objects on the eraser path.
    fun segmentDistance(
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        cx: Float,
        cy: Float,
        dx: Float,
        dy: Float,
    ): Float {
        if (segmentsCross(ax, ay, bx, by, cx, cy, dx, dy)) return 0f
        return minOf(
            minOf(distanceToSegment(ax, ay, cx, cy, dx, dy), distanceToSegment(bx, by, cx, cy, dx, dy)),
            minOf(distanceToSegment(cx, cy, ax, ay, bx, by), distanceToSegment(dx, dy, ax, ay, bx, by)),
        )
    }

    private fun cross(ox: Float, oy: Float, ax: Float, ay: Float, bx: Float, by: Float) =
        (ax - ox) * (by - oy) - (ay - oy) * (bx - ox)

    @Suppress("LongParameterList")
    private fun segmentsCross(
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        cx: Float,
        cy: Float,
        dx: Float,
        dy: Float,
    ): Boolean {
        val d1 = cross(cx, cy, dx, dy, ax, ay)
        val d2 = cross(cx, cy, dx, dy, bx, by)
        val d3 = cross(ax, ay, bx, by, cx, cy)
        val d4 = cross(ax, ay, bx, by, dx, dy)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }

    /** Even-odd rule. */
    fun pointInPolygon(x: Float, y: Float, xs: FloatArray, ys: FloatArray): Boolean {
        var inside = false
        var j = xs.size - 1
        for (i in xs.indices) {
            if ((ys[i] > y) != (ys[j] > y) && x < (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i]) + xs[i]) {
                inside = !inside
            }
            j = i
        }
        return inside
    }
}
