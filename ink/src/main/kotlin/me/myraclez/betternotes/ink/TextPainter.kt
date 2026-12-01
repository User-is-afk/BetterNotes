package me.myraclez.betternotes.ink

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.model.TextBox

/**
 * Lays out and draws text boxes in page units (decision 0007). Tiles, thumbnails, the overlay and the editor's
 * height measurement all use this, so a saved height matches what is drawn. Not thread-safe: one per thread.
 */
class TextPainter {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        // Linear, subpixel text lays out the same at every zoom, so line breaks do not jump when zooming.
        isLinearText = true
        isSubpixelText = true
    }

    /** Height in page units of `text` at this width and size; at least one line, even when empty. */
    fun measureHeight(text: String, width: Float, fontSize: Float): Float {
        val layout = layout(text.ifEmpty { " " }, width, fontSize)
        return layout.height.toFloat()
    }

    /** Draws the box at its page position. The caller has set the page-to-pixel transform on the canvas. */
    fun draw(canvas: Canvas, box: TextBox) {
        if (box.text.isEmpty()) return
        paint.color = box.color
        val layout = layout(box.text, box.width, box.fontSize)
        canvas.save()
        canvas.translate(box.x, box.y)
        layout.draw(canvas)
        canvas.restore()
    }

    /** Bounds for matched UTF-16 ranges. Uses the same wrapping and direction as the page text. */
    fun selectionBounds(box: TextBox, ranges: List<IntRange>, limit: Int): List<Bounds> {
        if (ranges.isEmpty() || limit <= 0) return emptyList()
        val layout = layout(box.text, box.width, box.fontSize)
        val path = Path()
        val lineClip = Path()
        val bounds = RectF()
        return buildList {
            for (range in ranges) {
                var start = range.first.coerceAtLeast(0)
                val end = range.last.coerceAtMost(box.text.lastIndex) + 1
                while (start < end && size < limit) {
                    val line = layout.getLineForOffset(start)
                    val lineEnd = minOf(end, layout.getLineEnd(line))
                    if (lineEnd <= start) break
                    layout.getSelectionPath(start, lineEnd, path)
                    // An end offset at a wrap can add a rectangle on the following line.
                    lineClip.rewind()
                    lineClip.addRect(0f, layout.getLineTop(line).toFloat(), layout.width.toFloat(), layout.getLineBottom(line).toFloat(), Path.Direction.CW)
                    path.op(lineClip, Path.Op.INTERSECT)
                    path.computeBounds(bounds, true)
                    if (!bounds.isEmpty) {
                        add(Bounds(box.x + bounds.left, box.y + bounds.top, box.x + bounds.right, box.y + bounds.bottom))
                    }
                    start = lineEnd
                }
                if (size == limit) break
            }
        }
    }

    private fun layout(text: String, width: Float, fontSize: Float): StaticLayout {
        paint.textSize = fontSize
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
    }
}
