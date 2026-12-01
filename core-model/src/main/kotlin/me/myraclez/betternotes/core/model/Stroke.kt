package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoPacked
import kotlinx.serialization.protobuf.ProtoType

/** Brush families. Proto numbers are stored in page logs and must never change. */
@Serializable
enum class BrushKind {
    @ProtoNumber(0)
    FOUNTAIN_PEN,

    @ProtoNumber(1)
    BALLPOINT_PEN,

    @ProtoNumber(2)
    BRUSH_PEN,

    @ProtoNumber(3)
    HIGHLIGHTER,
}

/** What produced the input. Matches androidx.ink InputToolType values. */
object InputTool {
    const val UNKNOWN = 0
    const val MOUSE = 1
    const val TOUCH = 2
    const val STYLUS = 3
}

/**
 * One finished stroke, in page units. Inputs are stored as parallel packed arrays so a stroke with
 * hundreds of points stays one compact record. `id` also orders strokes on the page (higher draws on top).
 */
@Serializable
class StrokeRecord(
    @ProtoNumber(1) val id: Long,
    @ProtoNumber(2) val brush: BrushKind,
    @ProtoNumber(3)
    @ProtoType(ProtoIntegerType.FIXED)
    val color: Int,
    @ProtoNumber(4) val size: Float,
    @ProtoNumber(5)
    @ProtoPacked
    val xs: FloatArray,
    @ProtoNumber(6)
    @ProtoPacked
    val ys: FloatArray,
    /** Milliseconds since the stroke started. */
    @ProtoNumber(7)
    @ProtoPacked
    val times: IntArray,
    /** Empty when the input had no pressure. */
    @ProtoNumber(8)
    @ProtoPacked
    val pressures: FloatArray = FloatArray(0),
    @ProtoNumber(9)
    @ProtoPacked
    val tilts: FloatArray = FloatArray(0),
    @ProtoNumber(10)
    @ProtoPacked
    val orientations: FloatArray = FloatArray(0),
    @ProtoNumber(11) val inputTool: Int = InputTool.STYLUS,
    @ProtoNumber(12) val epsilon: Float = DEFAULT_EPSILON,
) {
    init {
        require(xs.size == ys.size && xs.size == times.size) { "Stroke input arrays differ in length" }
        require(pressures.isEmpty() || pressures.size == xs.size) { "Pressure array has the wrong length" }
        require(tilts.isEmpty() || tilts.size == xs.size) { "Tilt array has the wrong length" }
        require(orientations.isEmpty() || orientations.size == xs.size) { "Orientation array has the wrong length" }
    }

    val pointCount: Int get() = xs.size

    /** Bounds of the input points, grown by half the brush size. Computed once. */
    @Transient
    val bounds: Bounds = Bounds.of(xs, ys).inflate(size / 2f)

    /** Copy keeping the points from `from` (inclusive) to `to` (exclusive), with a new id. */
    fun slice(newId: Long, from: Int, to: Int): StrokeRecord {
        val start = times[from]
        return StrokeRecord(
            id = newId,
            brush = brush,
            color = color,
            size = size,
            xs = xs.copyOfRange(from, to),
            ys = ys.copyOfRange(from, to),
            times = IntArray(to - from) { times[from + it] - start },
            pressures = if (pressures.isEmpty()) pressures else pressures.copyOfRange(from, to),
            tilts = if (tilts.isEmpty()) tilts else tilts.copyOfRange(from, to),
            orientations = if (orientations.isEmpty()) orientations else orientations.copyOfRange(from, to),
            inputTool = inputTool,
            epsilon = epsilon,
        )
    }

    fun withColor(newId: Long, newColor: Int): StrokeRecord = StrokeRecord(
        newId, brush, newColor, size, xs, ys, times, pressures, tilts, orientations, inputTool, epsilon,
    )

    fun translated(newId: Long, dx: Float, dy: Float): StrokeRecord = StrokeRecord(
        newId, brush, color, size,
        FloatArray(xs.size) { xs[it] + dx }, FloatArray(ys.size) { ys[it] + dy },
        times, pressures, tilts, orientations, inputTool, epsilon,
    )

    fun contentEquals(other: StrokeRecord): Boolean =
        id == other.id && brush == other.brush && color == other.color && size == other.size &&
            xs.contentEquals(other.xs) && ys.contentEquals(other.ys) && times.contentEquals(other.times) &&
            pressures.contentEquals(other.pressures) && tilts.contentEquals(other.tilts) &&
            orientations.contentEquals(other.orientations) && inputTool == other.inputTool && epsilon == other.epsilon

    companion object {
        /** Shape accuracy in page units; smaller is smoother but heavier. */
        const val DEFAULT_EPSILON = 0.05f
    }
}

/** Axis-aligned rectangle in page units. */
data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val isEmpty: Boolean get() = right < left || bottom < top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun inflate(by: Float) = if (isEmpty) this else Bounds(left - by, top - by, right + by, bottom + by)

    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom

    fun intersects(other: Bounds) =
        !isEmpty && !other.isEmpty && left <= other.right && other.left <= right && top <= other.bottom && other.top <= bottom

    fun union(other: Bounds): Bounds = when {
        isEmpty -> other
        other.isEmpty -> this
        else -> Bounds(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))
    }

    /**
     * Limits a shift so these bounds do not leave a page of the given size. A shift is never forced: content
     * already outside the page may stay there, it only cannot be pushed further out.
     */
    fun clampShiftX(dx: Float, pageWidth: Float): Float = clampShift(dx, -left, pageWidth - right)

    fun clampShiftY(dy: Float, pageHeight: Float): Float = clampShift(dy, -top, pageHeight - bottom)

    private fun clampShift(shift: Float, towardsStart: Float, towardsEnd: Float): Float {
        if (isEmpty) return shift
        return shift.coerceIn(minOf(0f, towardsStart), maxOf(0f, towardsEnd))
    }

    companion object {
        val EMPTY = Bounds(0f, 0f, -1f, -1f)

        fun of(xs: FloatArray, ys: FloatArray): Bounds {
            if (xs.isEmpty()) return EMPTY
            var l = xs[0]
            var t = ys[0]
            var r = l
            var b = t
            for (i in 1 until xs.size) {
                val x = xs[i]
                val y = ys[i]
                if (x < l) l = x
                if (x > r) r = x
                if (y < t) t = y
                if (y > b) b = y
            }
            return Bounds(l, t, r, b)
        }

        fun ofAll(strokes: Iterable<StrokeRecord>): Bounds = strokes.fold(EMPTY) { acc, s -> acc.union(s.bounds) }
    }
}
