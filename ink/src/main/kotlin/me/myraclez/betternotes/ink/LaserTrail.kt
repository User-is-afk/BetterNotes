package me.myraclez.betternotes.ink

import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock

/** The laser pointer: a red trail in view coordinates that fades out and is never saved. */
internal class LaserTrail(density: Float) {
    private val capacity = 256
    private val xs = FloatArray(capacity)
    private val ys = FloatArray(capacity)
    private val times = LongArray(capacity)
    private var start = 0
    private var count = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF3B30.toInt()
        strokeWidth = 4f * density
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val glow = Paint(paint).apply {
        strokeWidth = 10f * density
        alpha = 60
    }

    val isActive: Boolean get() = count > 0

    fun add(x: Float, y: Float) {
        val index = (start + count) % capacity
        xs[index] = x
        ys[index] = y
        times[index] = SystemClock.uptimeMillis()
        if (count < capacity) count++ else start = (start + 1) % capacity
    }

    /** Breaks the trail so the next point does not connect to the last one. */
    fun lift() = add(Float.NaN, Float.NaN)

    fun draw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        while (count > 0 && now - times[start] > FADE_MILLIS) {
            start = (start + 1) % capacity
            count--
        }
        for (i in 1 until count) {
            val a = (start + i - 1) % capacity
            val b = (start + i) % capacity
            if (xs[a].isNaN() || xs[b].isNaN()) continue
            val age = (now - times[b]).coerceIn(0, FADE_MILLIS)
            val alpha = (255 * (1f - age.toFloat() / FADE_MILLIS)).toInt()
            glow.alpha = alpha / 4
            paint.alpha = alpha
            canvas.drawLine(xs[a], ys[a], xs[b], ys[b], glow)
            canvas.drawLine(xs[a], ys[a], xs[b], ys[b], paint)
        }
    }

    private companion object {
        const val FADE_MILLIS = 900L
    }
}
