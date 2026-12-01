package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/**
 * Typed text on a page (decision 0007). Coordinates and sizes are page units; (x, y) is the top-left corner.
 * `height` is measured when the box is saved, so hit testing and redraw areas need no text layout.
 */
@Serializable
data class TextBox(
    @ProtoNumber(1) val id: Long,
    @ProtoNumber(2) val x: Float,
    @ProtoNumber(3) val y: Float,
    @ProtoNumber(4) val width: Float,
    @ProtoNumber(5) val height: Float,
    @ProtoNumber(6) val text: String,
    @ProtoNumber(7)
    @ProtoType(ProtoIntegerType.FIXED)
    val color: Int,
    @ProtoNumber(8) val fontSize: Float = DEFAULT_FONT_SIZE,
) {
    @Transient
    val bounds: Bounds = Bounds(x, y, x + width, y + height)

    fun contains(px: Float, py: Float) = bounds.contains(px, py)

    fun moved(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)

    companion object {
        const val DEFAULT_FONT_SIZE = 16f
        const val DEFAULT_WIDTH = 260f
        const val MIN_WIDTH = 60f
    }
}
