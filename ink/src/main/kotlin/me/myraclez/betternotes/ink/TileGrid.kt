package me.myraclez.betternotes.ink

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Tile arithmetic for one zoom level, free of Android types so it can be unit-tested.
 *
 * A level renders the page at `levelScale` pixels per page unit. Its "level pixels" are cut into
 * [SIZE] × [SIZE] tiles; tile (col, row) covers level pixels [col·SIZE, (col+1)·SIZE) × [row·SIZE, (row+1)·SIZE).
 */
internal class TileGrid(val levelScale: Float, pageWidth: Float, pageHeight: Float) {
    val pageWidthPx = pageWidth * levelScale
    val pageHeightPx = pageHeight * levelScale
    val cols = ceil(pageWidthPx / SIZE).toInt().coerceAtLeast(1)
    val rows = ceil(pageHeightPx / SIZE).toInt().coerceAtLeast(1)
    val count = cols * rows

    fun index(col: Int, row: Int) = row * cols + col

    /** First column whose tile reaches past level pixel `x`, clamped to the grid. */
    fun firstCol(x: Float) = first(x, cols)

    /** Last column whose tile starts before level pixel `x`, clamped to the grid; below [firstCol] when empty. */
    fun lastCol(x: Float) = last(x, pageWidthPx, cols)

    fun firstRow(y: Float) = first(y, rows)

    fun lastRow(y: Float) = last(y, pageHeightPx, rows)

    /** Page-unit edge of tile index `i` (left or top edge; `i + 1` gives the right or bottom edge). */
    fun pageEdge(i: Int) = i * SIZE / levelScale

    private fun first(px: Float, n: Int) = floor(px.coerceAtLeast(0f) / SIZE).toInt().coerceAtMost(n)

    private fun last(px: Float, extentPx: Float, n: Int): Int {
        val end = minOf(px, extentPx)
        if (end <= 0f) return -1
        return (ceil(end / SIZE).toInt() - 1).coerceAtMost(n - 1)
    }

    companion object {
        const val SIZE = 256
    }
}
