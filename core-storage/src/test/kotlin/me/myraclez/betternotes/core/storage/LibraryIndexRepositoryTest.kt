package me.myraclez.betternotes.core.storage

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PaperColors
import me.myraclez.betternotes.core.model.PaperSize
import me.myraclez.betternotes.core.model.PaperTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The repository with a library index (decision 0011): the files stay the truth. */
class LibraryIndexRepositoryTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val index = FakeIndex()
    private val store by lazy { NotebookStore(temp.root) }
    private val request = NewNotebook("Deutsch", CoverColors.all[0], PaperTemplate.RULED, PaperSize.A4, PaperColors.CREAM)

    private fun TestScope.repository(index: LibraryIndex = this@LibraryIndexRepositoryTest.index) =
        NotebookRepository(store, StandardTestDispatcher(testScheduler), index) { 1_000L }

    private fun titles(repository: NotebookRepository) = repository.notebooks.value.map { it.title }.sorted()

    @Test
    fun writesKeepTheIndexEqualToTheFiles() = runTest {
        val repository = repository()
        val first = repository.create(request)
        val second = repository.create(request.copy(title = "Mathe"))
        repository.rename(first.notebookId, "Deutsch LK")
        repository.duplicate(second.notebookId)
        repository.moveToTrash(second.notebookId)
        repository.deletePermanently(second.notebookId)

        assertEquals(store.metaStamps(), index.stamps())
        assertEquals(repository.notebooks.value.toSet(), index.rows.values.map { it.first }.toSet())
        assertEquals(listOf("Deutsch LK", "Mathe copy"), titles(repository))
    }

    @Test
    fun anEmptyIndexIsBuiltFromTheFiles() = runTest {
        repository(LibraryIndex.None).apply {
            create(request)
            create(request.copy(title = "Mathe"))
        }

        val loaded = repository().apply { load() }

        assertEquals(listOf("Deutsch", "Mathe"), titles(loaded))
        assertEquals(store.metaStamps(), index.stamps())
    }

    @Test
    fun aFileChangedBehindTheIndexIsReadAgain() = runTest {
        val created = repository().create(request)
        // As after a crash between the file write and the row, or a restored backup.
        store.writeMeta(created.copy(title = "Deutsch, changed elsewhere"))

        val loaded = repository().apply { load() }

        assertEquals(listOf("Deutsch, changed elsewhere"), titles(loaded))
        assertEquals("Deutsch, changed elsewhere", index.rows.getValue(created.id).first.title)
    }

    @Test
    fun newPackagesAreAddedAndMissingOnesDropped() = runTest {
        val repository = repository()
        val kept = repository.create(request)
        val removed = repository.create(request.copy(title = "Gone"))
        store.deletePackage(removed.notebookId)
        store.writeMeta(kept.copy(id = NotebookId.random().value, title = "Copied in"))

        val loaded = repository().apply { load() }

        assertEquals(listOf("Copied in", "Deutsch"), titles(loaded))
        assertEquals(store.metaStamps(), index.stamps())
    }

    @Test
    fun anUnreadableIndexMeansReadingTheFiles() = runTest {
        repository().create(request)
        index.broken = true

        val loaded = repository().apply { load() }

        assertEquals(listOf("Deutsch"), titles(loaded))
        assertTrue(loaded.loaded.value)
    }

    @Test
    fun aRowThatDoesNotDecodeIsReadFromItsFile() = runTest {
        val repository = repository()
        val first = repository.create(request)
        repository.create(request.copy(title = "Mathe"))
        index.undecodable += first.id

        val loaded = repository().apply { load() }

        assertEquals(listOf("Deutsch", "Mathe"), titles(loaded))
    }

    @Test
    fun aDamagedFileIsLeftOutButNotDeleted() = runTest {
        val repository = repository()
        val damaged = repository.create(request)
        repository.create(request.copy(title = "Mathe"))
        store.packageDir(damaged.notebookId).resolve(NotebookStore.META_FILE).writeBytes(byteArrayOf(0x0a, 0x7f))

        val loaded = repository().apply { load() }

        assertEquals(listOf("Mathe"), titles(loaded))
        assertTrue(store.packageDir(damaged.notebookId).exists())
    }

    /** In memory. `undecodable` rows are left out of [readAll] like rows whose bytes do not decode. */
    private class FakeIndex : LibraryIndex {
        val rows = LinkedHashMap<String, Pair<NotebookMeta, String>>()
        val undecodable = HashSet<String>()
        var broken = false

        override fun readAll() = if (broken) null else rows.filterKeys { it !in undecodable }.values.map { it.first }

        override fun stamps() = rows.mapValues { it.value.second }

        override fun put(meta: NotebookMeta, stamp: String) {
            rows[meta.id] = meta to stamp
            undecodable -= meta.id
        }

        override fun remove(id: String) {
            rows.remove(id)
        }

        override fun replaceAll(entries: List<Pair<NotebookMeta, String>>) {
            rows.clear()
            entries.forEach { (meta, stamp) -> rows[meta.id] = meta to stamp }
        }
    }
}
