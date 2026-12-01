package me.myraclez.betternotes.library

import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PageId
import me.myraclez.betternotes.core.storage.SearchHit
import me.myraclez.betternotes.core.storage.SearchSource

internal data class LibrarySearchGroup(val id: NotebookId, val title: String, val pages: List<LibrarySearchPage>)

internal data class LibrarySearchPage(val id: PageId, val number: Int, val snippet: String)

/** The index ranks hits. Current metadata supplies page numbers and drops anything deleted since the query. */
internal fun groupSearchHits(notebooks: List<NotebookMeta>, hits: List<SearchHit>): List<LibrarySearchGroup> {
    if (hits.isEmpty()) return emptyList()
    val byId = notebooks.associateBy { it.id }
    return hits.groupBy { it.notebookId }.mapNotNull { (id, notebookHits) ->
        val notebook = byId[id.value]?.takeUnless { it.isTrashed } ?: return@mapNotNull null
        val pageHits = notebookHits.filter { it.source != SearchSource.TITLE }.distinctBy { it.pageId }
        val pageNumbers = pageNumbers(notebook, pageHits)
        val pages = pageHits.mapNotNull pageHit@{ hit ->
            val number = pageNumbers[hit.pageId] ?: return@pageHit null
            LibrarySearchPage(PageId(hit.pageId), number, hit.snippet)
        }
        if (pages.isEmpty() && notebookHits.none { it.source == SearchSource.TITLE }) return@mapNotNull null
        LibrarySearchGroup(id, notebook.title, pages)
    }
}

private fun pageNumbers(notebook: NotebookMeta, hits: List<SearchHit>): Map<String, Int> {
    if (hits.isEmpty()) return emptyMap()
    val wanted = hits.mapTo(HashSet()) { it.pageId }
    val numbers = HashMap<String, Int>(wanted.size)
    for ((index, page) in notebook.pages.withIndex()) {
        if (wanted.remove(page.id)) numbers[page.id] = index + 1
        if (wanted.isEmpty()) break
    }
    return numbers
}
