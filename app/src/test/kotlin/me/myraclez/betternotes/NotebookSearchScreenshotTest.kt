package me.myraclez.betternotes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageLogEntry
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PaperColors
import me.myraclez.betternotes.core.model.PenColors
import me.myraclez.betternotes.core.model.TextBox
import me.myraclez.betternotes.core.storage.ImportedNotebook
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.core.storage.NotebookStore
import me.myraclez.betternotes.core.storage.PdfTextKey
import me.myraclez.betternotes.core.storage.RoomLibraryIndex
import me.myraclez.betternotes.core.storage.SearchSource
import me.myraclez.betternotes.core.storage.SearchText
import me.myraclez.betternotes.core.storage.SettingsRepository
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnSizes
import me.myraclez.betternotes.design.BnTheme
import me.myraclez.betternotes.design.TabInfo
import me.myraclez.betternotes.design.TabStrip
import me.myraclez.betternotes.design.isCompact
import me.myraclez.betternotes.editor.EditorController
import me.myraclez.betternotes.editor.EditorToolbar
import me.myraclez.betternotes.editor.MoreMenu
import me.myraclez.betternotes.editor.NotebookSearchHighlight
import me.myraclez.betternotes.editor.NotebookSearchPanel
import me.myraclez.betternotes.editor.SearchHighlightOverlay
import me.myraclez.betternotes.ink.TextPainter
import me.myraclez.betternotes.pdf.PdfPasswords
import me.myraclez.betternotes.pdf.PdfiumEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotebookSearchScreenshotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val temp = TemporaryFolder()

    private val index = RoomLibraryIndex(ApplicationProvider.getApplicationContext())
    private var requestedHighlight: NotebookSearchHighlight? = null

    @After
    fun closeIndex() = index.close()

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tabletSearchMovesInPageOrderAndWrapsBackToPdfMatches() {
        showNotebook()
        compose.onNodeWithContentDescription("Search notebook").performClick()
        search()
        compose.onNodeWithContentDescription("Next matching page").performClick()
        waitForText("1 of 2")
        compose.runOnIdle { assertEquals(setOf(SearchSource.TEXT), requestedHighlight?.sources) }
        capture("notebook-search.png")
        compose.onNodeWithContentDescription("Previous matching page").performClick()
        waitForText("2 of 2")
        compose.runOnIdle { assertEquals(setOf(SearchSource.PDF), requestedHighlight?.sources) }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port-mdpi")
    fun phoneSearchKeepsThePageVisibleAndCloses() {
        showNotebook()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Search notebook").performClick()
        search()
        compose.onNodeWithText("Page 2").performClick()
        waitForText("1 of 2")
        capture("phone-notebook-search.png")
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.onNodeWithContentDescription("Search notebook").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [35])
    fun typedHighlightsUseTheSameWrappedLayoutAsThePage() {
        val painter = TextPainter()
        val word = "Mathematikunterricht"
        val box = TextBox(1, 40f, 100f, 60f, 90f, "Intro\n$word", PenColors.BLACK)
        val ranges = SearchText.matchingWords(box.text, "mathe", limit = 10)
        val rects = painter.selectionBounds(box, ranges, limit = 10)

        assertTrue(rects.size > 1)
        assertTrue(rects.all { it.left >= box.x && it.right <= box.x + box.width && it.top > box.y })
        assertTrue(rects.zipWithNext().all { (first, second) -> first.bottom <= second.top })
    }

    private fun showNotebook() {
        val repository = NotebookRepository(NotebookStore(temp.root), Dispatchers.IO, index, index)
        val settings = SettingsRepository(temp.root, Dispatchers.IO)
        val textBox = TextBox(1, 58f, 96f, 490f, 40f, "Mathematik beschreibt Veränderung.", PenColors.BLACK, fontSize = 28f)
        val notebook = runBlocking {
            val id = NotebookId.random()
            val asset = repository.writeAsset(id, "pdf", byteArrayOf(1))
            val pages = listOf(PageMeta("first"), PageMeta("notes"), PageMeta("third"), PageMeta.fromPdf(asset, 2, 595f, 842f))
            val saved = repository.createImported(ImportedNotebook(id, "Analysis", 0, pages))
            repository.appendToPage(id, pages[1].pageId, PageLogEntry(addedTexts = listOf(textBox)))
            repository.indexPdfText(id, PdfTextKey(asset, 2)) { "In der Mathematik misst die Ableitung die lokale Steigung." }
            saved
        }
        compose.setContent {
            BnTheme {
                var page by remember { mutableStateOf(notebook.pages.first().pageId) }
                var searchOpen by remember { mutableStateOf(false) }
                var moreOpen by remember { mutableStateOf(false) }
                var highlight by remember { mutableStateOf<NotebookSearchHighlight?>(null) }
                val scope = rememberCoroutineScope()
                val controller = remember { EditorController(notebook.notebookId, repository, settings, scope, PdfiumEngine(), PdfPasswords()) }
                val panel: @Composable () -> Unit = {
                    if (searchOpen) NotebookSearchPanel(repository, notebook, page, { page = it }, {
                        requestedHighlight = it
                        highlight = it
                    }, { searchOpen = false })
                }
                Column(Modifier.fillMaxSize().background(Bn.colors.bgCanvas)) {
                    TabStrip(listOf(TabInfo(notebook.id, notebook.title)), notebook.id, onHome = {}, onSelect = {}, onClose = {})
                    EditorToolbar(
                        controller, pagesOpen = false, onTogglePages = {}, onAddPage = {}, onAddPageLong = {},
                        onMore = { moreOpen = true }, searchOpen = searchOpen, onSearch = { searchOpen = true },
                    )
                    if (isCompact()) panel()
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        val visiblePage = notebook.pages.first { it.pageId == page }
                        PagePreview(
                            visiblePage,
                            textBox.takeIf { visiblePage == notebook.pages[1] },
                            highlight?.query.orEmpty().takeIf { searchOpen && highlight?.pageId == page }.orEmpty(),
                            Modifier.weight(1f),
                        )
                        if (!isCompact()) panel()
                    }
                }
                if (moreOpen) {
                    MoreMenu(controller, onDismiss = { moreOpen = false }, onRename = {}, onDeletePage = {}, onSearch = { searchOpen = true })
                }
            }
        }
    }

    @Composable
    private fun PagePreview(page: PageMeta, box: TextBox?, query: String, modifier: Modifier) {
        BoxWithConstraints(modifier.fillMaxSize().padding(BnSizes.searchGroupSpacing), contentAlignment = Alignment.TopCenter) {
            val width = minOf(maxWidth, maxHeight * (page.width / page.height))
            val height = width * (page.height / page.width)
            val scale = with(LocalDensity.current) { width.toPx() / page.width }
            Box(Modifier.size(width, height).background(Color(PaperColors.CREAM))) {
                if (box != null) {
                    val painter = remember { TextPainter() }
                    val bounds = remember(box, query) {
                        painter.selectionBounds(box, SearchText.matchingWords(box.text, query, 10), 10)
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        drawIntoCanvas {
                            val canvas = it.nativeCanvas
                            canvas.save()
                            canvas.scale(scale, scale)
                            painter.draw(canvas, box)
                            canvas.restore()
                        }
                    }
                    SearchHighlightOverlay(bounds, origin = { Offset.Zero }, scale = { scale })
                }
            }
        }
    }

    private fun search() {
        compose.onNode(hasContentDescription("Search notebook") and hasSetTextAction()).performTextInput("Mathe")
        waitForText("Page 2")
        compose.onNodeWithText("Page 4").assertExists()
    }

    private fun waitForText(value: String) =
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }

    private fun capture(name: String) = compose.onRoot().captureRoboImage(
        "src/test/screenshots/$name",
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f)),
    )
}
