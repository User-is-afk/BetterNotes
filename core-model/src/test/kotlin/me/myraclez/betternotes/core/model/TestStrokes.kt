package me.myraclez.betternotes.core.model

/** A straight horizontal stroke from (x0, y) to (x1, y) with `points` evenly spaced inputs. */
fun line(id: Long, x0: Float, x1: Float, y: Float, points: Int = 11, size: Float = 2f): StrokeRecord {
    val step = (x1 - x0) / (points - 1)
    return StrokeRecord(
        id = id,
        brush = BrushKind.BALLPOINT_PEN,
        color = PenColors.BLACK,
        size = size,
        xs = FloatArray(points) { x0 + it * step },
        ys = FloatArray(points) { y },
        times = IntArray(points) { it * 8 },
        pressures = FloatArray(points) { 0.5f },
    )
}
