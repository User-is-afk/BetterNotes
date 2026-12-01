package me.myraclez.betternotes.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileGridTest {
    // A4 at 2 px per unit: 1190 × 1684 level pixels → 5 × 7 tiles.
    private val grid = TileGrid(levelScale = 2f, pageWidth = 595f, pageHeight = 842f)

    @Test
    fun gridCoversThePage() {
        assertEquals(5, grid.cols)
        assertEquals(7, grid.rows)
        assertEquals(35, grid.count)
        assertEquals(34, grid.index(4, 6))
    }

    @Test
    fun visibleRangeIsClampedToThePage() {
        assertEquals(0, grid.firstCol(-500f))
        assertEquals(4, grid.lastCol(10_000f))
        assertEquals(0, grid.firstRow(0f))
        assertEquals(6, grid.lastRow(1684f))
    }

    @Test
    fun tileEdgesAreExclusiveAtTheEnd() {
        assertEquals(1, grid.firstCol(256f))
        assertEquals(0, grid.lastCol(256f))
        assertEquals(1, grid.lastCol(256.5f))
    }

    @Test
    fun pageScrolledAwayGivesAnEmptyRange() {
        // Viewport entirely left of the page: from -900 to -10.
        assertTrue(grid.lastCol(-10f) < grid.firstCol(-900f))
        // Viewport entirely below the page: from 2000 to 10000.
        assertTrue(grid.lastRow(10_000f) < grid.firstRow(2_000f))
    }

    @Test
    fun pageEdgesConvertBackToPageUnits() {
        assertEquals(128f, grid.pageEdge(1), 0f)
        assertEquals(0f, grid.pageEdge(0), 0f)
    }
}
