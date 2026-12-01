package me.myraclez.betternotes.editor

import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageId
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.storage.SearchHit
import me.myraclez.betternotes.core.storage.SearchSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotebookSearchResultsTest {
    @Test
    fun groupsBothSourcesInPageOrderAndIgnoresDeletedPages() {
        val notebook = NotebookId("note")
        val results = notebookSearchResults(
            listOf(PageMeta("first"), PageMeta("other"), PageMeta("last")),
            listOf(
                SearchHit(notebook, "last", SearchSource.TEXT, "Typed text"),
                SearchHit(notebook, "deleted", SearchSource.TEXT, "Stale hit"),
                SearchHit(notebook, "first", SearchSource.PDF, "Embedded text"),
                SearchHit(notebook, "last", SearchSource.PDF, "Both sources"),
            ),
        )

        assertEquals(listOf("first", "last"), results.map { it.pageId.value })
        assertEquals(listOf(0, 2), results.map { it.index })
        assertEquals(listOf(SearchSource.TEXT, SearchSource.PDF), results.last().hits.map { it.source })
        assertEquals(PageId("last"), adjacentSearchResult(results, 1, forward = true))
        assertEquals(PageId("first"), adjacentSearchResult(results, 1, forward = false))
        assertEquals(PageId("first"), adjacentSearchResult(results, 2, forward = true))
        assertEquals(PageId("last"), adjacentSearchResult(results, 0, forward = false))
        assertNull(adjacentSearchResult(emptyList(), 0, forward = true))
    }
}
