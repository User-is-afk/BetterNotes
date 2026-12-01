package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * A picture on a page (decision 0008). Coordinates and sizes are page units; (x, y) is the top-left corner.
 * `asset` is the file name of the unchanged original in the notebook's `assets/` folder.
 */
@Serializable
data class ImageBox(
    @ProtoNumber(1) val id: Long,
    @ProtoNumber(2) val x: Float,
    @ProtoNumber(3) val y: Float,
    @ProtoNumber(4) val width: Float,
    @ProtoNumber(5) val height: Float,
    @ProtoNumber(6) val asset: String,
) {
    @Transient
    val bounds: Bounds = Bounds(x, y, x + width, y + height)

    fun contains(px: Float, py: Float) = bounds.contains(px, py)

    fun moved(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)

    /** Same top-left corner, new width, height following the aspect ratio. */
    fun resizedToWidth(newWidth: Float): ImageBox {
        val w = newWidth.coerceAtLeast(MIN_SIZE)
        return copy(width = w, height = if (width > 0f) height * w / width else height)
    }

    companion object {
        const val MIN_SIZE = 24f

        /** A new picture takes at most this share of the page width and height. */
        const val INITIAL_PAGE_SHARE = 0.6f

        /** Size for a picture of `pixelWidth` × `pixelHeight` so it fits `maxWidth` × `maxHeight` page units. */
        fun fittedSize(pixelWidth: Int, pixelHeight: Int, maxWidth: Float, maxHeight: Float): Pair<Float, Float> {
            if (pixelWidth <= 0 || pixelHeight <= 0) return maxWidth to maxHeight
            val scale = minOf(maxWidth / pixelWidth, maxHeight / pixelHeight)
            return pixelWidth * scale to pixelHeight * scale
        }
    }
}
