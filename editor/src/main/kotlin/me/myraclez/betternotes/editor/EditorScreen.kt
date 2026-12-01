package me.myraclez.betternotes.editor

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import me.myraclez.betternotes.core.model.AppSettings
import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.PageId
import me.myraclez.betternotes.core.model.Tool
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.core.storage.SettingsRepository
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnIcon
import me.myraclez.betternotes.design.BnIcons
import me.myraclez.betternotes.design.BnSizes
import me.myraclez.betternotes.design.BnType
import me.myraclez.betternotes.design.ConfirmDialog
import me.myraclez.betternotes.design.PasswordDialog
import me.myraclez.betternotes.design.RenameDialog
import me.myraclez.betternotes.design.SubButton
import me.myraclez.betternotes.design.isCompact
import me.myraclez.betternotes.ink.InkCanvasView
import me.myraclez.betternotes.pdf.PdfEngine
import me.myraclez.betternotes.pdf.PdfPasswords
import java.io.IOException
import kotlin.math.roundToInt

/**
 * The notebook editor (design: Editor). `tabStrip` is drawn by the app shell because it spans all open notebooks.
 */
@Composable
fun EditorScreen(
    notebookId: NotebookId,
    repository: NotebookRepository,
    settingsRepository: SettingsRepository,
    pdfEngine: PdfEngine,
    pdfPasswords: PdfPasswords,
    settings: AppSettings,
    tabStrip: @Composable () -> Unit,
    onNotebookMissing: () -> Unit,
    /** Starts a PDF import into this notebook after the given page (the app hosts the flow). */
    onInsertPdf: (currentPage: Int) -> Unit = {},
    /** A search hit or the first page just inserted from a PDF. */
    openAtPage: PageId? = null,
    onOpenedAtPage: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val controller = remember(notebookId) { EditorController(notebookId, repository, settingsRepository, scope, pdfEngine, pdfPasswords) }
    val colors = Bn.colors
    var canvas by remember { mutableStateOf<InkCanvasView?>(null) }
    var pagesOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var addPageMenuOpen by remember { mutableStateOf(false) }
    var confirmDeletePage by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable(notebookId.value) { mutableStateOf(false) }
    var highlightRequest by remember { mutableStateOf<NotebookSearchHighlight?>(null) }
    val focus = remember { FocusRequester() }

    val closeSearch = {
        searchOpen = false
        highlightRequest = null
    }
    val openSearch = {
        controller.finishEdits()
        pagesOpen = false
        searchOpen = true
    }
    val toggleSearch = { if (searchOpen) closeSearch() else openSearch() }
    BackHandler(enabled = searchOpen, onBack = closeSearch)

    LaunchedEffect(controller) { controller.start(openAtPage) }
    LaunchedEffect(settings) { controller.applySettings(settings) }
    LaunchedEffect(openAtPage, controller.meta?.pages, controller.pageLoaded) {
        val page = openAtPage ?: return@LaunchedEffect
        if (!controller.pageLoaded) return@LaunchedEffect
        val index = controller.meta?.pages?.indexOfFirst { it.id == page.value } ?: -1
        // An import can publish its page before the editor has received the updated notebook metadata.
        if (index < 0 && repository.find(notebookId)?.pages?.any { it.id == page.value } == true) return@LaunchedEffect
        onOpenedAtPage()
        if (index >= 0 && controller.displayedPageId != page) {
            // Loading an inserted page changes the keys above, which would cancel it here.
            scope.launch {
                val currentIndex = controller.meta?.pages?.indexOfFirst { it.id == page.value } ?: -1
                controller.goToPage(currentIndex)
            }
        }
    }
    LaunchedEffect(controller.meta) { if (controller.meta == null || controller.meta?.isTrashed == true) onNotebookMissing() }
    DisposableEffect(controller) { onDispose { controller.close() } }
    LaunchedEffect(searchOpen) { if (!searchOpen) focus.requestFocus() }

    // The system photo picker needs no storage permission; the picture is copied before the grant expires.
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val resolver = context.contentResolver
                controller.insertImage(resolver.getType(uri)) {
                    resolver.openInputStream(uri) ?: throw IOException("Cannot open the picked picture")
                }
            }
        }
    }
    DisposableEffect(controller, picker) {
        controller.onPickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        onDispose { controller.onPickImage = null }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .onPreviewKeyEvent { event ->
                when {
                    event.type != KeyEventType.KeyDown -> false
                    event.isCtrlPressed && event.key == Key.F -> {
                        openSearch()
                        true
                    }
                    searchOpen && event.key == Key.Escape -> {
                        closeSearch()
                        true
                    }
                    searchOpen -> false
                    else -> handleShortcut(controller, event)
                }
            }
            .focusRequester(focus)
            .focusable(),
    ) {
        tabStrip()
        EditorToolbar(
            controller = controller,
            pagesOpen = pagesOpen,
            onTogglePages = {
                closeSearch()
                pagesOpen = !pagesOpen
            },
            onAddPage = { scope.launch { controller.addPageAfterCurrent() } },
            onAddPageLong = { addPageMenuOpen = true },
            onMore = { moreOpen = true },
            searchOpen = searchOpen,
            onSearch = toggleSearch,
        )
        val goTo: (Int) -> Unit = { index -> scope.launch { controller.goToPage(index) } }
        val compact = isCompact()
        val notebook = controller.meta
        val searchPanel: @Composable () -> Unit = {
            if (searchOpen && notebook != null) {
                NotebookSearchPanel(
                    repository = repository,
                    notebook = notebook,
                    currentPage = controller.displayedPageId,
                    onOpenPage = { page -> scope.launch { controller.goToSearchPage(page) } },
                    onHighlightsChanged = { highlightRequest = it },
                    onClose = closeSearch,
                )
            }
        }
        if (compact) searchPanel()
        val highlights = searchHighlightBounds(controller, if (searchOpen) highlightRequest else null)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxSize()) {
                if (pagesOpen) {
                    PagesPanel(controller = controller, onSelect = goTo, onAdd = { scope.launch { controller.addPageAfterCurrent() } })
                }
                // The canvas view is created once per controller and attaches to it then; a new notebook needs a new view.
                key(controller) {
                    CanvasArea(controller, settings, onCanvas = { canvas = it }, canvas = canvas, highlights = highlights, modifier = Modifier.weight(1f))
                }
                if (!compact) searchPanel()
            }
            // Phones: the outline covers panel and page instead of squeezing the page (M2-T8).
            if (pagesOpen && isCompact() && controller.outlineOpen && controller.outline.isNotEmpty()) OutlineSheet(controller, onSelect = goTo)
        }
    }

    if (moreOpen) {
        MoreMenu(
            controller = controller,
            onDismiss = { moreOpen = false },
            onRename = { renameOpen = true },
            onDeletePage = { confirmDeletePage = true },
            onSearch = toggleSearch,
        )
    }
    if (addPageMenuOpen) {
        AddPageMenu(controller = controller, onDismiss = { addPageMenuOpen = false }, onInsertPdf = { onInsertPdf(controller.pageIndex) })
    }
    if (confirmDeletePage) {
        ConfirmDialog(
            title = "Delete this page?",
            message = "Page ${controller.pageIndex + 1} and everything on it will be deleted.",
            confirm = "Delete page",
            onConfirm = {
                confirmDeletePage = false
                scope.launch { controller.deleteCurrentPage() }
            },
            onDismiss = { confirmDeletePage = false },
        )
    }
    if (renameOpen) {
        RenameDialog(
            current = controller.meta?.title.orEmpty(),
            onRename = { title ->
                renameOpen = false
                scope.launch { repository.rename(notebookId, title) }
            },
            onDismiss = { renameOpen = false },
        )
    }
    if (controller.lockedPdf != null) {
        PasswordDialog(
            title = "Password needed",
            message = "A PDF in this notebook is protected. BetterNotes keeps the password only until the app closes.",
            wrongPassword = controller.wrongPdfPassword,
            onUnlock = controller::unlockPdf,
            onDismiss = controller::skipLockedPdf,
        )
    }
    controller.pendingWebLink?.let { address -> OpenLinkDialog(address, onDismiss = controller::dismissWebLink) }
}

/** Web links in PDFs open outside the app, and only after asking (AGENTS.md section 9). */
@Composable
private fun OpenLinkDialog(address: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ConfirmDialog(
        title = "Open link?",
        message = "$address\n\nOpens in another app.",
        confirm = "Open",
        onConfirm = {
            onDismiss()
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)).addCategory(Intent.CATEGORY_BROWSABLE))
            } catch (_: ActivityNotFoundException) {
                Log.w("EditorScreen", "No app opens $address")
            }
        },
        onDismiss = onDismiss,
        danger = false,
    )
}

private fun handleShortcut(controller: EditorController, event: androidx.compose.ui.input.key.KeyEvent): Boolean {
    // While typing in a text box, keys (Backspace, Ctrl+C, Ctrl+Z...) belong to the text field.
    if (controller.editingText != null) return false
    if (!event.isCtrlPressed) {
        return when (event.key) {
            Key.Delete, Key.Backspace -> when {
                controller.editingImage != null -> {
                    controller.deleteEditingImage()
                    true
                }
                controller.selection.isNotEmpty() -> {
                    controller.deleteSelection()
                    true
                }
                else -> false
            }
            else -> false
        }
    }
    when (event.key) {
        Key.Z -> if (event.isShiftPressed) controller.redo() else controller.undo()
        Key.Y -> controller.redo()
        Key.C -> controller.copySelection()
        Key.X -> controller.cutSelection()
        Key.V -> controller.paste()
        Key.D -> controller.duplicateSelection()
        else -> return false
    }
    return true
}

@Composable
private fun CanvasArea(
    controller: EditorController,
    settings: AppSettings,
    canvas: InkCanvasView?,
    onCanvas: (InkCanvasView?) -> Unit,
    highlights: List<Bounds>,
    modifier: Modifier = Modifier,
) {
    val colors = Bn.colors
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    Box(modifier.fillMaxSize().onSizeChanged { areaSize = it }) {
        AndroidView(
            factory = { context ->
                InkCanvasView(context).also { view ->
                    view.canvasColor = colors.bgCanvas.toArgb()
                    view.selectionColor = colors.link.toArgb()
                    controller.attach(view, settings)
                    onCanvas(view)
                }
            },
            update = { view -> view.selectionColor = colors.link.toArgb() },
            onRelease = { view ->
                controller.detach(view)
                onCanvas(null)
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (highlights.isNotEmpty() && canvas != null) {
            SearchHighlightOverlay(
                rectangles = highlights,
                origin = {
                    // Observe pan and zoom in draw so moving the canvas doesn't recompose the panel.
                    controller.viewportTick
                    val (left, top) = canvas.pageToView(0f, 0f)
                    Offset(left, top)
                },
                scale = { canvas.viewScale },
            )
        }

        val compact = isCompact()
        UndoRedoBox(
            controller,
            if (compact) Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 16.dp) else Modifier.align(Alignment.TopStart).padding(10.dp),
        )

        if (controller.optionsOpen) {
            ToolOptionsBar(controller, Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
        }

        PageCounter(controller, Modifier.align(Alignment.BottomStart).padding(start = if (compact) 12.dp else 18.dp, bottom = if (compact) 16.dp else 20.dp))

        if (controller.selection.isNotEmpty() && canvas != null) {
            // Read the tick so the menu follows zoom, scroll and drags.
            controller.viewportTick
            val bounds = canvas.selectionBoundsInView()
            SelectionMenu(controller, bounds, areaSize)
        }

        if (controller.editingText != null && canvas != null) TextEditorOverlay(controller, canvas)
        if (controller.editingImage != null && canvas != null) ImageEditorOverlay(controller, canvas)
    }
}

@Composable
private fun UndoRedoBox(controller: EditorController, modifier: Modifier = Modifier) {
    val colors = Bn.colors
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.bgGroup)
            .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
            .padding(3.dp),
    ) {
        SubButton(onClick = controller::undo, description = "Undo", enabled = controller.canUndo, width = 36.dp) {
            BnIcon(BnIcons.Undo, if (controller.canUndo) colors.textSoft else colors.textDisabled, size = 18.dp)
        }
        SubButton(onClick = controller::redo, description = "Redo", enabled = controller.canRedo, width = 36.dp) {
            BnIcon(BnIcons.Redo, if (controller.canRedo) colors.textSoft else colors.textDisabled, size = 18.dp)
        }
    }
}

@Composable
private fun PageCounter(controller: EditorController, modifier: Modifier = Modifier) {
    val colors = Bn.colors
    val scope = rememberCoroutineScope()
    val total = controller.meta?.pages?.size ?: 0
    Row(
        modifier
            .height(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.bgGroup)
            .border(1.dp, colors.divider, RoundedCornerShape(9.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(28.dp, 30.dp)
                .clickable(enabled = controller.pageIndex > 0) { scope.launch { controller.goToPage(controller.pageIndex - 1) } }
                .semantics { contentDescription = "Previous page" },
            contentAlignment = Alignment.Center,
        ) { BnIcon(BnIcons.ChevronLeft, if (controller.pageIndex > 0) colors.textDim else colors.textDisabled, size = 14.dp) }
        Text("${controller.pageIndex + 1} of $total", style = BnType.label, color = colors.textDim)
        Box(
            Modifier
                .size(28.dp, 30.dp)
                .clickable(enabled = controller.pageIndex < total - 1) { scope.launch { controller.goToPage(controller.pageIndex + 1) } }
                .semantics { contentDescription = "Next page" },
            contentAlignment = Alignment.Center,
        ) { BnIcon(BnIcons.ChevronRight, if (controller.pageIndex < total - 1) colors.textDim else colors.textDisabled, size = 14.dp) }
    }
}

@Composable
private fun SelectionMenu(controller: EditorController, bounds: android.graphics.RectF, area: IntSize) {
    var colorsOpen by remember { mutableStateOf(false) }
    var menuWidth by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val gap = with(density) { 12.dp.toPx() }
    val menuHeight = with(density) { 36.dp.toPx() }
    val y = if (bounds.top - gap - menuHeight > 0) bounds.top - gap - menuHeight else bounds.bottom + gap
    val x = (bounds.centerX() - menuWidth / 2f).coerceIn(8f, (area.width - menuWidth - 8f).coerceAtLeast(8f))
    Column(
        Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .onSizeChanged { menuWidth = it.width },
    ) {
        me.myraclez.betternotes.design.ContextMenuPill(
            items = listOf(
                me.myraclez.betternotes.design.MenuItem("Copy") { controller.copySelection() },
                me.myraclez.betternotes.design.MenuItem("Duplicate") { controller.duplicateSelection() },
                me.myraclez.betternotes.design.MenuItem("Color") { colorsOpen = !colorsOpen },
                me.myraclez.betternotes.design.MenuItem("Cut") { controller.cutSelection() },
                me.myraclez.betternotes.design.MenuItem("Delete", danger = true) { controller.deleteSelection() },
            ),
        )
        if (colorsOpen) {
            Spacer(Modifier.height(6.dp))
            PenColorRow(
                colors = me.myraclez.betternotes.core.model.PenColors.pen,
                selected = null,
                onSelect = {
                    controller.recolorSelection(it)
                    colorsOpen = false
                },
            )
        }
    }
}

/**
 * The open text box as a text field at the box's place and zoom, with a handle to move it and a Done / Delete
 * menu above. The page hides the saved box meanwhile (decision 0007).
 */
@Composable
private fun TextEditorOverlay(controller: EditorController, canvas: InkCanvasView) {
    val box = controller.editingText ?: return
    // Read the tick so the field follows zoom and scroll.
    controller.viewportTick
    val colors = Bn.colors
    val density = LocalDensity.current
    val scale = canvas.viewScale
    val (left, top) = canvas.pageToView(box.x, box.y)
    val focus = remember(box.id) { FocusRequester() }
    var value by remember(box.id) { mutableStateOf(TextFieldValue(box.text, TextRange(box.text.length))) }
    LaunchedEffect(box.id) { focus.requestFocus() }
    val handle = 22.dp
    val handlePx = with(density) { handle.toPx() }
    val menuGap = with(density) { (BnSizes.menuHeight + 10.dp).toPx() }

    me.myraclez.betternotes.design.ContextMenuPill(
        items = listOf(
            me.myraclez.betternotes.design.MenuItem("Done") { controller.finishTextEdit() },
            me.myraclez.betternotes.design.MenuItem("Delete", danger = true) { controller.deleteEditingText() },
        ),
        modifier = Modifier.offset { IntOffset(left.roundToInt(), (top - menuGap).coerceAtLeast(0f).roundToInt()) },
    )
    BasicTextField(
        value = value,
        onValueChange = {
            value = it
            controller.updateEditingText(it.text)
        },
        textStyle = TextStyle(
            color = Color(box.color),
            fontSize = with(density) { (box.fontSize * scale).toSp() },
        ),
        cursorBrush = SolidColor(colors.link),
        modifier = Modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .width(with(density) { (box.width * scale).toDp() })
            .border(1.dp, colors.link.copy(alpha = 0.6f))
            .focusRequester(focus)
            .semantics { contentDescription = "Text box" },
    )
    Box(
        Modifier
            .offset { IntOffset((left - handlePx / 2).roundToInt(), (top - handlePx / 2).roundToInt()) }
            .size(handle)
            .clip(CircleShape)
            .background(colors.link)
            .pointerInput(box.id) {
                detectDragGestures { change, drag ->
                    change.consume()
                    controller.moveEditingText(drag.x / canvas.viewScale, drag.y / canvas.viewScale)
                }
            }
            .semantics { contentDescription = "Move text box" },
    )
}

/** A frame around the picture being edited: drag inside to move, drag the corner to resize; Done / Delete above. */
@Composable
private fun ImageEditorOverlay(controller: EditorController, canvas: InkCanvasView) {
    val box = controller.editingImage ?: return
    // Read the tick so the frame follows zoom, scroll, moves and resizes.
    controller.viewportTick
    val colors = Bn.colors
    val density = LocalDensity.current
    val scale = canvas.viewScale
    val (left, top) = canvas.pageToView(box.x, box.y)
    val widthPx = box.width * scale
    val heightPx = box.height * scale
    val handle = 24.dp
    val handlePx = with(density) { handle.toPx() }
    val menuGap = with(density) { (BnSizes.menuHeight + 10.dp).toPx() }

    me.myraclez.betternotes.design.ContextMenuPill(
        items = listOf(
            me.myraclez.betternotes.design.MenuItem("Done") { controller.finishImageEdit() },
            me.myraclez.betternotes.design.MenuItem("Delete", danger = true) { controller.deleteEditingImage() },
        ),
        modifier = Modifier.offset { IntOffset(left.roundToInt(), (top - menuGap).coerceAtLeast(0f).roundToInt()) },
    )
    Box(
        Modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .size(with(density) { widthPx.toDp() }, with(density) { heightPx.toDp() })
            .border(2.dp, colors.link)
            .pointerInput(box.id) {
                detectDragGestures { change, drag ->
                    change.consume()
                    controller.moveEditingImage(drag.x / canvas.viewScale, drag.y / canvas.viewScale)
                }
            }
            .semantics { contentDescription = "Picture, drag to move" },
    )
    Box(
        Modifier
            .offset { IntOffset((left + widthPx - handlePx / 2).roundToInt(), (top + heightPx - handlePx / 2).roundToInt()) }
            .size(handle)
            .clip(CircleShape)
            .background(colors.link)
            .pointerInput(box.id) {
                detectDragGestures { change, drag ->
                    change.consume()
                    controller.resizeEditingImage(drag.x / canvas.viewScale)
                }
            }
            .semantics { contentDescription = "Resize picture" },
    )
}
