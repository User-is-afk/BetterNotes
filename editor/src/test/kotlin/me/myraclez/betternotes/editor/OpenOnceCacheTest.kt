package me.myraclez.betternotes.editor

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenOnceCacheTest {
    private val opened = ArrayList<String>()
    private val released = ArrayList<String>()
    private var broken = setOf<String>()

    private val cache = OpenOnceCache(
        open = { key -> opened += key; if (key in broken) null else "open:$key" },
        release = { released += it },
    )

    @Test
    fun opensEachKeyOnce() = runBlocking {
        assertEquals("open:a", cache.get("a"))
        assertEquals("open:a", cache.get("a"))
        assertEquals("open:b", cache.get("b"))

        assertEquals(listOf("a", "b"), opened)
    }

    @Test
    fun aFailedKeyIsNotTriedAgain() = runBlocking {
        broken = setOf("damaged")
        assertNull(cache.get("damaged"))
        broken = emptySet()
        assertNull(cache.get("damaged"))

        assertEquals(listOf("damaged"), opened)
    }

    @Test
    fun closeReleasesEverythingAndRefusesLaterGets() = runBlocking {
        cache.get("a")
        cache.get("b")

        cache.close()

        assertEquals(listOf("open:a", "open:b"), released.sorted())
        assertNull(cache.get("a"))
        assertEquals(listOf("a", "b"), opened)
    }

    @Test
    fun aValueOpenedWhileClosingIsReleased() = runBlocking {
        val closing = OpenOnceCache(
            open = { key -> cacheToClose?.close(); "open:$key" },
            release = { released += it },
        )
        cacheToClose = closing

        assertNull(closing.get("late"))
        assertEquals(listOf("open:late"), released)
    }

    @Test
    fun replaceTurnsAFailedKeyIntoAnOpenOne() = runBlocking {
        broken = setOf("locked")
        assertNull(cache.get("locked"))

        cache.replace("locked", "unlocked")

        assertEquals("unlocked", cache.get("locked"))
        assertEquals(listOf("locked"), opened)
    }

    @Test
    fun replaceReleasesTheValueItReplaces() = runBlocking {
        cache.get("a")

        cache.replace("a", "again")

        assertEquals(listOf("open:a"), released)
        assertEquals("again", cache.get("a"))
    }

    @Test
    fun replaceAfterCloseReleasesTheNewValue() = runBlocking {
        cache.close()

        cache.replace("a", "late")

        assertEquals(listOf("late"), released)
        assertNull(cache.get("a"))
    }

    private var cacheToClose: OpenOnceCache<String>? = null
}
