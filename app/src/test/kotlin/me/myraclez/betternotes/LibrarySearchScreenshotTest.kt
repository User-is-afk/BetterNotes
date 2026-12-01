package me.myraclez.betternotes

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.runBlocking
import me.myraclez.betternotes.core.model.AppSettings
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageId
import me.myraclez.betternotes.core.model.PageLogEntry
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PaperColors
import me.myraclez.betternotes.core.model.PaperSize
import me.myraclez.betternotes.core.model.PaperTemplate
import me.myraclez.betternotes.core.model.TextBox
import me.myraclez.betternotes.core.storage.ImportedNotebook
import me.myraclez.betternotes.core.storage.NewNotebook
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.core.storage.NotebookStore
import me.myraclez.betternotes.core.storage.PdfTextKey
import me.myraclez.betternotes.core.storage.RoomLibraryIndex
import me.myraclez.betternotes.core.storage.SettingsRepository
import me.myraclez.betternotes.design.BnTheme
import me.myraclez.betternotes.design.TabStrip
import me.myraclez.betternotes.editor.EditorController
import me.myraclez.betternotes.library.CoverImages
import me.myraclez.betternotes.library.LibraryScreen
import me.myraclez.betternotes.pdf.PdfPasswords
import me.myraclez.betternotes.pdf.PdfiumEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibrarySearchScreenshotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val temp = TemporaryFolder()

    private val index = RoomLibraryIndex(ApplicationProvider.getApplicationContext())
    private var openedPage: Pair<NotebookId, PageId>? = null

    @After
    fun closeIndex() = index.close()

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tabletShortcutFindsMatchesAndOpensTheMovedPage() {
        val fixture = showLibrary()
        compose.onRoot().performKeyInput {
            keyDown(Key.CtrlLeft)
            pressKey(Key.F)
            keyUp(Key.CtrlLeft)
        }
        findMatches("library-search.png")
        compose.onNodeWithText("Page 3").performClick()
        assertEquals(fixture.notebook to fixture.page, openedPage)
        val (id, page) = requireNotNull(openedPage)
        runBlocking {
            val controller = EditorController(id, fixture.repository, fixture.settings, this, PdfiumEngine(), PdfPasswords())
            try {
                controller.start(page)
                assertEquals(2, controller.pageIndex)
                assertEquals(2, fixture.repository.find(id)?.lastOpenedPageIndex)
            } finally {
                controller.close()
                coroutineContext.cancelChildren()
            }
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port-mdpi")
    fun phoneSearchCanBeClearedAndClosed() {
        showLibrary()
        compose.onNodeWithContentDescription("Search").performClick()
        findMatches("phone-library-search.png")
        compose.onNodeWithContentDescription("Search notebooks").performTextReplacement("xyz123")
        waitForText("No results")
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("No results").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.onNodeWithContentDescription("Search").assertExists()
    }

    private fun findMatches(screenshot: String) {
        val field = compose.onNodeWithContentDescription("Search notebooks")
        field.performTextInput("Mathe")
        waitForText("Page 3")
        compose.onNodeWithText("Page 2").assertExists()
        compose.onNodeWithText("Mathematik Überblick").assertExists()
        compose.onNodeWithText("Mathematik Alt").assertDoesNotExist()
        field.performImeAction()
        compose.onRoot().captureRoboImage(
            "src/test/screenshots/$screenshot",
            roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f)),
        )
    }

    private fun waitForText(value: String) =
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }

    private fun showLibrary(): Fixture {
        val repository = NotebookRepository(NotebookStore(temp.root), Dispatchers.IO, index, index) { 10_000L }
        val settings = SettingsRepository(temp.root, Dispatchers.IO)
        val fixture = runBlocking {
            val note = repository.create(NewNotebook("Analysis", CoverColors.all[0], PaperTemplate.RULED, PaperSize.A4, PaperColors.CREAM))
            val hitPage = note.pages.first().nextPaperPage()
            repository.addPages(note.notebookId, 1, listOf(hitPage, hitPage.nextPaperPage()))
            repository.appendToPage(note.notebookId, hitPage.pageId, PageLogEntry(addedTexts = listOf(
                TextBox(1, 0f, 0f, 200f, 20f, "Mathematik verbindet Skizzen mit klaren Beweisen.", 0),
            )))
            repository.movePage(note.notebookId, 1, 2)
            val title = NewNotebook("Mathematik Überblick", CoverColors.all[1], PaperTemplate.RULED, PaperSize.A4, PaperColors.CREAM)
            repository.create(title)
            repository.moveToTrash(repository.create(title.copy(title = "Mathematik Alt")).notebookId)
            val pdfId = NotebookId.random()
            val asset = repository.writeAsset(pdfId, "pdf", byteArrayOf(1))
            val pdfPage = PageMeta.fromPdf(asset, 6, 595f, 842f)
            repository.createImported(ImportedNotebook(pdfId, "Formelsammlung", CoverColors.all[2], listOf(pdfPage.nextPaperPage(), pdfPage)))
            repository.indexPdfText(pdfId, PdfTextKey(asset, 6)) { "In der Mathematik beschreibt die Ableitung die lokale Steigung." }
            Fixture(repository, settings, note.notebookId, hitPage.pageId)
        }
        compose.setContent {
            BnTheme {
                LibraryScreen(
                    repository, settings, AppSettings(), CoverImages(repository, Dispatchers.IO),
                    onImportPdf = {},
                    tabStrip = { TabStrip(emptyList(), activeId = null, onHome = {}, onSelect = {}, onClose = {}) },
                    onOpen = {}, onSettings = {}, onOpenSearchHit = { id, page -> openedPage = id to page },
                )
            }
        }
        return fixture
    }

    private data class Fixture(
        val repository: NotebookRepository,
        val settings: SettingsRepository,
        val notebook: NotebookId,
        val page: PageId,
    )
}
