package me.myraclez.betternotes.core.storage

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PageMeta
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RoomLibraryIndexTest {
    private val index = RoomLibraryIndex.inMemory(ApplicationProvider.getApplicationContext())

    @After
    fun close() = index.close()

    private fun meta(n: Int, pages: Int = 1) = NotebookMeta(
        id = "notebook-$n",
        title = "Notebook $n",
        createdAtMillis = n.toLong(),
        modifiedAtMillis = n * 2L,
        coverColor = CoverColors.all[n % CoverColors.all.size],
        favorite = n % 3 == 0,
        pages = List(pages) { PageMeta(id = "page-$n-$it") },
        folderId = if (n % 2 == 0) "" else "folder",
    )

    @Test
    fun rowsRoundTripExactly() {
        index.put(meta(1, pages = 3), "10-1")
        index.put(meta(2), "20-2")
        index.put(meta(1).copy(title = "Renamed"), "11-3")
        index.remove("notebook-2")

        assertEquals(listOf(meta(1).copy(title = "Renamed")), index.readAll())
        assertEquals(mapOf("notebook-1" to "11-3"), index.stamps())
    }

    @Test
    fun replaceAllDropsEverythingElse() {
        index.put(meta(1), "1")
        index.replaceAll(listOf(meta(2) to "2", meta(3) to "3"))

        assertEquals(setOf("notebook-2", "notebook-3"), index.stamps().keys)
    }

    @Test
    fun rowsThatDoNotDecodeAreLeftOut() {
        index.put(meta(1), "1")
        index.database().notebooks().upsert(NotebookRow("notebook-2", "Broken", "", 0, 0, false, "2", byteArrayOf(0x0a, 0x7f)))

        assertEquals(listOf(meta(1)), index.readAll())
        assertEquals(setOf("notebook-1", "notebook-2"), index.stamps().keys)
    }

    @Test
    fun twoThousandNotebooksLoadInOneQuery() {
        val all = List(2_000) { meta(it, pages = 1 + it % 40) }
        index.replaceAll(all.map { it to "stamp-${it.id}" })

        val started = System.nanoTime()
        val read = index.readAll()
        val millis = (System.nanoTime() - started) / 1_000_000
        println("Read 2,000 notebooks from the index in $millis ms (JVM, not the device budget)")

        assertEquals(all.toSet(), read?.toSet())
        assertEquals(2_000, index.stamps().size)
    }
}
