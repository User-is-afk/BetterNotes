package me.myraclez.betternotes.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenPageCacheTest {
    private val opened = ArrayList<Int>()
    private val closed = ArrayList<Long>()
    private var failing = setOf<Int>()

    private val cache = OpenPageCache(
        capacity = 2,
        open = { index -> opened += index; if (index in failing) 0L else 100L + index },
        close = { closed += it },
    )

    @Test
    fun keepsRecentPagesOpenAndClosesTheLeastRecentlyUsed() {
        cache.get(0)
        cache.get(1)
        cache.get(0) // 1 is now the oldest
        cache.get(2)

        assertEquals(listOf(0, 1, 2), opened)
        assertEquals(listOf(101L), closed)
    }

    @Test
    fun aFailedOpenIsTriedAgainNextTime() {
        failing = setOf(3)
        assertEquals(0L, cache.get(3))
        failing = emptySet()
        assertEquals(103L, cache.get(3))

        assertEquals(listOf(3, 3), opened)
    }

    @Test
    fun clearClosesEverything() {
        cache.get(0)
        cache.get(1)
        cache.clear()
        cache.get(0)

        assertEquals(listOf(100L, 101L), closed.sorted())
        assertEquals(listOf(0, 1, 0), opened)
    }
}
