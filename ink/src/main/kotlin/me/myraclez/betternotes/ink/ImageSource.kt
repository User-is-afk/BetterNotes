package me.myraclez.betternotes.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import me.myraclez.betternotes.core.model.ImageBox

/**
 * Decoded pictures for the canvas (decision 0008). `ink` never reads files; the editor implements this.
 */
interface ImageSource {
    /** A software bitmap of `asset` about `widthPx` wide, decoding it if needed. Blocks: background threads only. */
    fun bitmap(asset: String, widthPx: Int): Bitmap?

    /** A bitmap of `asset` already decoded at any size, or null. Never blocks. */
    fun cached(asset: String, widthPx: Int): Bitmap?
}

/** Draws image boxes; shared by tiles, thumbnails and the canvas. Not thread-safe: one per thread. */
internal class ImagePainter {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val placeholder = Paint().apply { color = PLACEHOLDER }
    private val rect = RectF()

    /** `pixelsPerUnit` is the current page-to-pixel scale, used to pick a decode size. */
    fun draw(canvas: Canvas, box: ImageBox, source: ImageSource?, pixelsPerUnit: Float, blocking: Boolean) {
        rect.set(box.x, box.y, box.x + box.width, box.y + box.height)
        val widthPx = (box.width * pixelsPerUnit).toInt().coerceAtLeast(1)
        val bitmap = if (blocking) source?.bitmap(box.asset, widthPx) else source?.cached(box.asset, widthPx)
        if (bitmap == null) canvas.drawRect(rect, placeholder) else canvas.drawBitmap(bitmap, null, rect, paint)
    }

    private companion object {
        /** Light grey while a picture is decoded or when its file is missing. */
        const val PLACEHOLDER = 0x22000000
    }
}
