package me.myraclez.betternotes.core.storage

import me.myraclez.betternotes.core.model.PageContent
import me.myraclez.betternotes.core.model.PageLogEntry
import me.myraclez.betternotes.core.model.TextBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchTextTest {
    @Test
    fun everyWordBecomesARequiredPrefix() {
        assertEquals("mathe* üb*", SearchText.matchExpression("Mathe Üb"))
        assertEquals("analysis* 2026*", SearchText.matchExpression("  Analysis, 2026! "))
    }

    @Test
    fun operatorsQuotesAndStarsCannotBreakTheExpression() {
        assertEquals("a* or* b* not* c*", SearchText.matchExpression("a OR b NOT c"))
        assertEquals("x* y* near*", SearchText.matchExpression("\"x\" -y* (NEAR"))
    }

    @Test
    fun queriesWithoutLettersOrDigitsMatchNothing() {
        assertNull(SearchText.matchExpression(""))
        assertNull(SearchText.matchExpression(" *-\"() "))
    }

    @Test
    fun sharpSIsFoldedOnBothSides() {
        assertEquals("Strasse GROSS", SearchText.prepare("Straße GROẞ"))
        assertEquals("strasse*", SearchText.matchExpression("Straße"))
    }

    @Test
    fun aPageReadsTopToBottom() {
        val content = PageContent.replay(
            listOf(PageLogEntry(addedTexts = listOf(text(1, y = 300f, "Ende"), text(2, y = 40f, "Anfang"), text(3, y = 120f, "Mitte")))),
        )

        assertEquals("Anfang\nMitte\nEnde", SearchText.ofPage(content))
        assertEquals("", SearchText.ofPage(PageContent()))
    }

    @Test
    fun manyWordsAreCapped() {
        assertEquals(8, SearchText.matchExpression((1..20).joinToString(" ") { "w$it" })?.split(" ")?.size)
    }

    @Test
    fun highlightsOriginalWordsByPrefixWithUmlautsSharpSAndCombiningMarks() {
        val text = "📚 Übungen, Übung und Straße am A\u0308rmel"
        val ranges = SearchText.matchingWords(text, "ubung strass ar", limit = 10)

        assertEquals(listOf("Übungen", "Übung", "Straße", "A\u0308rmel"), ranges.map(text::substring))
        assertEquals(listOf("Übungen"), SearchText.matchingWords(text, "ub", limit = 1).map(text::substring))
        assertEquals(emptyList<IntRange>(), SearchText.matchingWords(text, "bung", limit = 10))
    }

    private fun text(id: Long, y: Float, value: String) = TextBox(id, x = 10f, y = y, width = 200f, height = 20f, text = value, color = 0)
}
