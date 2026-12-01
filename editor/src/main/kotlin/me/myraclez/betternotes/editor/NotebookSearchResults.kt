package me.myraclez.betternotes.editor

import me.myraclez.betternotes.core.model.PageId
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.storage.SearchHit
import me.myraclez.betternotes.core.storage.SearchSource

data class NotebookSearchHighlight(val pageId: PageId, val query: String, val sources: Set<SearchSource>)

internal data class NotebookSearchResult(val pageId: PageId, val index: Int, val hits: List<SearchHit>)

internal fun notebookSearchResults(pages: List<PageMeta>, hits: List<SearchHit>): List<NotebookSearchResult> {
    if (hits.isEmpty()) return emptyList()
    val byPage = hits.groupBy { it.pageId }
    return pages.mapIndexedNotNull { index, page ->
        byPage[page.id]?.let { NotebookSearchResult(page.pageId, index, it) }
    }
}

internal fun adjacentSearchResult(results: List<NotebookSearchResult>, currentPage: Int, forward: Boolean): PageId? =
    if (forward) {
        (results.firstOrNull { it.index > currentPage } ?: results.firstOrNull())?.pageId
    } else {
        (results.lastOrNull { it.index < currentPage } ?: results.lastOrNull())?.pageId
    }
