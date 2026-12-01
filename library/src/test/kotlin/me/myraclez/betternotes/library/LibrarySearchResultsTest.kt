package me.myraclez.betternotes.library

import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.storage.SearchHit
import me.myraclez.betternotes.core.storage.SearchSource
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySearchResultsTest {
    @Test
    fun groupsByRankAndKeepsTheHighestRankedHitForEachCurrentPage() {
        val paper = notebook("paper", listOf("moved", "first"))
        val titleMatch = notebook("title", listOf("title-page"))
        val groups = groupSearchHits(
            listOf(paper, titleMatch),
            listOf(
                SearchHit(titleMatch.notebookId, "", SearchSource.TITLE, "title"),
                SearchHit(paper.notebookId, "first", SearchSource.TEXT, "typed result"),
                SearchHit(paper.notebookId, "moved", SearchSource.PDF, "PDF result"),
                SearchHit(paper.notebookId, "first", SearchSource.PDF, "lower ranked result"),
            ),
        )

        assertEquals(listOf(titleMatch.notebookId, paper.notebookId), groups.map { it.id })
        assertEquals(emptyList<LibrarySearchPage>(), groups.first().pages)
        assertEquals(listOf(2, 1), groups.last().pages.map { it.number })
        assertEquals(listOf("typed result", "PDF result"), groups.last().pages.map { it.snippet })
    }

    @Test
    fun dropsStaleHitsAndTrashedNotebooks() {
        val alive = notebook("alive", listOf("present"))
        val trash = notebook("trash", listOf("trash-page")).copy(trashedAtMillis = 10)

        assertEquals(
            emptyList<LibrarySearchGroup>(),
            groupSearchHits(
                listOf(alive, trash),
                listOf(
                    SearchHit(alive.notebookId, "deleted-page", SearchSource.TEXT, "stale"),
                    SearchHit(trash.notebookId, "", SearchSource.TITLE, "trashed"),
                    SearchHit(NotebookId("deleted"), "", SearchSource.TITLE, "deleted"),
                ),
            ),
        )
    }

    private fun notebook(id: String, pages: List<String>) = NotebookMeta(
        id = id,
        title = id,
        createdAtMillis = 0,
        modifiedAtMillis = 0,
        coverColor = 0,
        pages = pages.map { PageMeta(it) },
    )
}
