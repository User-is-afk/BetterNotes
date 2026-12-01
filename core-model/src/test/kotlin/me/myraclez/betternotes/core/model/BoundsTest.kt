package me.myraclez.betternotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BoundsTest {
    private val bounds = Bounds(100f, 200f, 300f, 400f)

    @Test
    fun shiftInsidePageIsKept() {
        assertEquals(50f, bounds.clampShiftX(50f, pageWidth = 600f), 0f)
        assertEquals(-50f, bounds.clampShiftY(-50f, pageHeight = 800f), 0f)
    }

    @Test
    fun shiftStopsAtPageEdges() {
        assertEquals(300f, bounds.clampShiftX(1_000f, pageWidth = 600f), 0f)
        assertEquals(-100f, bounds.clampShiftX(-1_000f, pageWidth = 600f), 0f)
        assertEquals(400f, bounds.clampShiftY(1_000f, pageHeight = 800f), 0f)
        assertEquals(-200f, bounds.clampShiftY(-1_000f, pageHeight = 800f), 0f)
    }

    @Test
    fun contentAlreadyOutsideIsNotPulledBackButCannotGoFurther() {
        val outside = Bounds(500f, 0f, 700f, 10f) // right edge 100 past a 600 wide page
        assertEquals(0f, outside.clampShiftX(0f, pageWidth = 600f), 0f)
        assertEquals(0f, outside.clampShiftX(40f, pageWidth = 600f), 0f)
        assertEquals(-40f, outside.clampShiftX(-40f, pageWidth = 600f), 0f)
    }

    @Test
    fun emptyBoundsDoNotLimit() {
        assertEquals(1_000f, Bounds.EMPTY.clampShiftX(1_000f, pageWidth = 600f), 0f)
    }
}
