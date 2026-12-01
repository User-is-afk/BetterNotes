package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** Editor tools in toolbar order (see docs/design/artboards/Editor.dc.html). */
enum class Tool {
    LASSO,
    PEN,
    HIGHLIGHTER,
    ERASER,
    RULER,
    TEXT,
    IMAGE,
    SHAPES,
    STICKERS,
    STICKY_NOTE,
    TAPE,
    LASER,
    ;

    /** Tools that put ink on the page through the low-latency canvas. */
    val drawsInk: Boolean get() = this == PEN || this == HIGHLIGHTER
}

@Serializable
enum class EraserMode {
    @ProtoNumber(0)
    STROKE,

    @ProtoNumber(1)
    PRECISE,
}

/** Line widths offered in the pen options row: thin, medium, thick. */
@Serializable
enum class StrokeWidth {
    @ProtoNumber(0)
    THIN,

    @ProtoNumber(1)
    MEDIUM,

    @ProtoNumber(2)
    THICK,
}

/** The pen the user writes with: brush, color and width. */
data class PenStyle(val brush: BrushKind, val color: Int, val width: StrokeWidth) {
    /** Brush size in page units. */
    val size: Float get() = sizeOf(brush, width)

    companion object {
        fun sizeOf(brush: BrushKind, width: StrokeWidth): Float {
            val sizes = when (brush) {
                BrushKind.FOUNTAIN_PEN -> floatArrayOf(1.4f, 2.2f, 3.4f)
                BrushKind.BALLPOINT_PEN -> floatArrayOf(1.0f, 1.6f, 2.6f)
                BrushKind.BRUSH_PEN -> floatArrayOf(2.0f, 3.4f, 5.6f)
                BrushKind.HIGHLIGHTER -> floatArrayOf(8f, 12f, 18f)
            }
            return sizes[width.ordinal]
        }

        val DEFAULT_PEN = PenStyle(BrushKind.FOUNTAIN_PEN, PenColors.BLACK, StrokeWidth.THIN)
        val DEFAULT_HIGHLIGHTER = PenStyle(BrushKind.HIGHLIGHTER, PenColors.HIGHLIGHT_YELLOW, StrokeWidth.MEDIUM)
    }
}

/** Ink colors from the pen options row in the design, as ARGB. */
object PenColors {
    const val BLACK: Int = 0xFF111111.toInt()
    const val RED: Int = 0xFFE5322D.toInt()
    const val BLUE: Int = 0xFF1F7CF0.toInt()
    const val ORANGE: Int = 0xFFF59A23.toInt()
    const val YELLOW: Int = 0xFFF7EE6B.toInt()
    const val GREEN: Int = 0xFF5DBB3F.toInt()
    const val HIGHLIGHT_YELLOW: Int = 0xFFFAD63C.toInt()

    val pen: List<Int> = listOf(BLACK, RED, BLUE, ORANGE, YELLOW, GREEN)
    val highlighter: List<Int> = listOf(HIGHLIGHT_YELLOW, 0xFF8CE07A.toInt(), 0xFF7FC8F8.toInt(), 0xFFF79AC0.toInt(), 0xFFFFB36B.toInt())
}
