package me.myraclez.betternotes.core.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageContent
import java.text.Normalizer

/** Where a search hit was found (decision 0014). Stored as [code]; the order is the ranking order. */
enum class SearchSource(val code: Int) {
    TITLE(0),
    TEXT(1),
    PDF(2),
    HANDWRITING(3),
    ;

    companion object {
        fun of(code: Int): SearchSource? = entries.firstOrNull { it.code == code }
    }
}

/**
 * One search result. `pageId` is empty for a title hit. `snippet` is a short piece of the text around the hit, with
 * every matched word between [HIT_START] and [HIT_END] for highlighting.
 */
data class SearchHit(val notebookId: NotebookId, val pageId: String, val source: SearchSource, val snippet: String) {
    companion object {
        const val HIT_START = ''
        const val HIT_END = ''
    }
}

/** Searchable text of one notebook page and the stamp of its source. */
data class PageText(val pageId: String, val text: String, val stamp: String)

/**
 * Full-text search over the library (decision 0014). Titles are kept by [LibraryIndex] together with the notebook
 * rows; this interface holds page text and answers queries. Blocking calls, used only by [NotebookRepository] on its
 * IO dispatcher. Like [LibraryIndex], implementations never throw: the index is rebuilt from the packages.
 */
interface SearchIndex {
    /** Replaces the typed text of these pages of `notebookId`, in one transaction. Empty text leaves no text row. */
    fun putPageTexts(notebookId: String, pages: List<PageText>)

    /** Replaces PDF text and its source stamps without changing typed text. */
    fun putPdfPageTexts(notebookId: String, pages: List<PageText>)

    fun removePdfPages(pageIds: Collection<String>)

    fun removePages(pageIds: Collection<String>)

    /** Page id to the stamp its text was read from, for every indexed page of every notebook. */
    fun pageStamps(): Map<String, String>

    fun pdfPageStamps(): Map<String, String>

    /** Page id to notebook id, to find pages of notebooks that are gone. */
    fun pageNotebooks(): Map<String, String>

    /** Hits for `query` in notebooks that are not in the trash, best first; null if the index cannot be read. */
    fun search(query: String, limit: Int): List<SearchHit>?

    /** Page hits in this notebook, refreshed when indexing catches up. */
    fun observeNotebookSearch(id: NotebookId, query: String): Flow<List<SearchHit>>

    /** No search: nothing is indexed and nothing is found. */
    object None : SearchIndex {
        override fun putPageTexts(notebookId: String, pages: List<PageText>) = Unit
        override fun putPdfPageTexts(notebookId: String, pages: List<PageText>) = Unit
        override fun removePdfPages(pageIds: Collection<String>) = Unit
        override fun removePages(pageIds: Collection<String>) = Unit
        override fun pageStamps(): Map<String, String> = emptyMap()
        override fun pdfPageStamps(): Map<String, String> = emptyMap()
        override fun pageNotebooks(): Map<String, String> = emptyMap()
        override fun search(query: String, limit: Int): List<SearchHit>? = emptyList()
        override fun observeNotebookSearch(id: NotebookId, query: String): Flow<List<SearchHit>> = flowOf(emptyList())
    }
}

/** How text is prepared for the index and how queries become FTS4 match expressions (decision 0014). */
object SearchText {
    private val separators = Regex("""[^\p{L}\p{N}]+""")
    private val wordPattern = Regex("""[\p{L}\p{N}][\p{L}\p{N}\p{M}]*""")
    private val latinMarks = Regex("""(?<=\p{IsLatin})\p{M}+""")

    /** The tokenizer folds case, accents and umlauts but not "ß"; both sides of a search fold it the same way. */
    fun prepare(text: String): String = text.replace("ß", "ss").replace("ẞ", "SS")

    /** The searchable text of a page's text boxes, top to bottom. */
    fun ofPage(content: PageContent): String =
        prepare(content.texts.sortedWith(compareBy({ it.y }, { it.x })).joinToString("\n") { it.text }.trim())

    /**
     * Every word of `query` as a prefix term, all required: "Mathe Üb" becomes `mathe* üb*`. Null when the query
     * has no letters or digits. Lowercase words can never be FTS operators (those are uppercase), and only letters
     * and digits are kept, so no query can break the expression.
     */
    fun matchExpression(query: String): String? {
        val words = queryWords(query)
        return if (words.isEmpty()) null else words.joinToString(" ") { "$it*" }
    }

    /** UTF-16 ranges in the original text for matched word prefixes. Keeps letters like ß in the displayed text. */
    fun matchingWords(text: String, query: String, limit: Int): List<IntRange> {
        val prefixes = queryWords(query).map(::foldWord)
        if (prefixes.isEmpty()) return emptyList()
        return wordPattern.findAll(text).filter { match ->
            val word = foldWord(match.value)
            prefixes.any(word::startsWith)
        }.take(limit).map { it.range }.toList()
    }

    private fun queryWords(query: String) =
        prepare(query).lowercase().splitToSequence(separators).filter { it.isNotEmpty() }.take(MAX_WORDS).toList()

    private fun foldWord(word: String): String {
        val lower = prepare(word).lowercase()
        if (lower.all { it.code < 128 }) return lower
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replace(latinMarks, "")
    }

    private const val MAX_WORDS = 8
}
