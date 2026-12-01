package me.myraclez.betternotes.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.myraclez.betternotes.core.model.BrushKind
import me.myraclez.betternotes.core.model.EraserMode
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PaperColors
import me.myraclez.betternotes.core.model.PaperGeometry
import me.myraclez.betternotes.core.model.PaperTemplate
import me.myraclez.betternotes.core.model.PenColors
import me.myraclez.betternotes.core.model.PenStyle
import me.myraclez.betternotes.core.model.StrokeWidth
import me.myraclez.betternotes.core.model.Tool
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnIcon
import me.myraclez.betternotes.design.BnIcons
import me.myraclez.betternotes.design.BnType
import me.myraclez.betternotes.design.MenuPanel
import me.myraclez.betternotes.design.MenuPanelDivider
import me.myraclez.betternotes.design.MenuPanelItem
import me.myraclez.betternotes.design.PillButton
import me.myraclez.betternotes.design.Segmented
import me.myraclez.betternotes.design.SubButton
import me.myraclez.betternotes.design.isCompact

/** The floating options row under the toolbar (design: pen sub-toolbar). */
@Composable
fun ToolOptionsBar(controller: EditorController, modifier: Modifier = Modifier) {
    val colors = Bn.colors
    Row(
        modifier
            .shadow(14.dp, RoundedCornerShape(12.dp))
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgMenu)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        when (controller.tool) {
            Tool.PEN, Tool.SHAPES -> PenOptions(controller.pen, onChange = controller::updatePen)
            Tool.HIGHLIGHTER -> HighlighterOptions(controller.highlighter, onChange = controller::updateHighlighter)
            Tool.ERASER -> EraserOptions(controller)
            else -> Unit
        }
    }
}

@Composable
private fun PenOptions(style: PenStyle, onChange: (PenStyle) -> Unit) {
    val colors = Bn.colors
    listOf(
        BrushKind.FOUNTAIN_PEN to BnIcons.FountainPen,
        BrushKind.BALLPOINT_PEN to BnIcons.Pen,
        BrushKind.BRUSH_PEN to BnIcons.BrushPen,
    ).forEach { (kind, icon) ->
        SubButton(onClick = { onChange(style.copy(brush = kind)) }, description = brushName(kind), selected = style.brush == kind) {
            BnIcon(icon, colors.textSoft, size = 18.dp)
        }
    }
    OptionsSeparator()
    WidthButtons(style.width) { onChange(style.copy(width = it)) }
    OptionsSeparator()
    PenColorRow(PenColors.pen, style.color) { onChange(style.copy(color = it)) }
}

@Composable
private fun HighlighterOptions(style: PenStyle, onChange: (PenStyle) -> Unit) {
    WidthButtons(style.width) { onChange(style.copy(width = it)) }
    OptionsSeparator()
    PenColorRow(PenColors.highlighter, style.color) { onChange(style.copy(color = it)) }
}

@Composable
private fun EraserOptions(controller: EditorController) {
    val colors = Bn.colors
    listOf(EraserMode.STROKE to "Whole stroke", EraserMode.PRECISE to "Precise").forEach { (value, label) ->
        SubButton(
            onClick = { controller.updateEraserMode(value) },
            description = label,
            selected = controller.eraserMode == value,
            width = 104.dp,
        ) { Text(label, style = BnType.label, color = colors.text) }
    }
}

@Composable
private fun WidthButtons(selected: StrokeWidth, onSelect: (StrokeWidth) -> Unit) {
    val colors = Bn.colors
    listOf(StrokeWidth.THIN to 2.dp, StrokeWidth.MEDIUM to 3.dp, StrokeWidth.THICK to 5.dp).forEach { (width, thickness) ->
        SubButton(
            onClick = { onSelect(width) },
            description = width.name.lowercase().replaceFirstChar { it.uppercase() },
            selected = selected == width,
            width = 34.dp,
        ) {
            Box(Modifier.size(18.dp, thickness).clip(RoundedCornerShape(2.dp)).background(colors.textSoft))
        }
    }
}

/** Round color swatches; the selected one gets a ring. */
@Composable
fun PenColorRow(colors: List<Int>, selected: Int?, onSelect: (Int) -> Unit) {
    val theme = Bn.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(theme.bgMenu)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach { argb ->
            val isSelected = argb == selected
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.RadioButton) { onSelect(argb) }
                    .semantics {
                        contentDescription = colorName(argb)
                        this.selected = isSelected
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(if (isSelected) 26.dp else 22.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .then(if (isSelected) Modifier.border(2.dp, Color(0xFF4A4A4A), CircleShape) else Modifier),
                )
            }
        }
    }
}

@Composable
private fun OptionsSeparator() {
    Box(Modifier.padding(horizontal = 6.dp).size(1.dp, 22.dp).background(Bn.colors.controlOff))
}

private fun brushName(kind: BrushKind) = when (kind) {
    BrushKind.FOUNTAIN_PEN -> "Fountain pen"
    BrushKind.BALLPOINT_PEN -> "Ballpoint pen"
    BrushKind.BRUSH_PEN -> "Brush pen"
    BrushKind.HIGHLIGHTER -> "Highlighter"
}

private fun colorName(argb: Int) = when (argb) {
    PenColors.BLACK -> "Black"
    PenColors.RED -> "Red"
    PenColors.BLUE -> "Blue"
    PenColors.ORANGE -> "Orange"
    PenColors.YELLOW, PenColors.HIGHLIGHT_YELLOW -> "Yellow"
    PenColors.GREEN -> "Green"
    else -> "Color"
}

/**
 * Left panel listing the notebook's pages with a small paper preview. On tablets it can show the outline of the
 * notebook's PDFs instead (M2-T8); phones open the outline as [OutlineSheet], which is too wide for this panel.
 */
@Composable
fun PagesPanel(controller: EditorController, onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    val colors = Bn.colors
    val pages = controller.meta?.pages.orEmpty()
    val listState = rememberLazyListState()
    LaunchedEffect(controller.pageIndex) { listState.animateScrollToItem(controller.pageIndex.coerceAtLeast(0)) }
    val compact = isCompact()
    // PDF outlines (M2-T8): read once per PDF; the outline controls show only when a PDF has one.
    LaunchedEffect(pages, controller.pdfVersion) { controller.loadOutline() }
    val sections = controller.outline
    val showOutline = !compact && controller.outlineOpen && sections.isNotEmpty()
    val width = when {
        showOutline -> 240.dp
        compact -> 112.dp
        else -> 180.dp
    }
    Column(Modifier.width(width).fillMaxHeight().background(colors.bgSidebar)) {
        when {
            sections.isEmpty() -> Unit
            compact -> PillButton("Outline", onClick = { controller.outlineOpen = true }, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp).fillMaxWidth())
            else -> OutlineSwitch(controller)
        }
        if (showOutline) {
            OutlineList(sections, controller.pageIndex, onSelect, Modifier.weight(1f))
        } else LazyColumn(
            Modifier.weight(1f),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    PageThumbnail(
                        controller,
                        page,
                        isCurrent = index == controller.pageIndex,
                        width = if (compact) 72.dp else 110.dp,
                        Modifier
                            .border(if (index == controller.pageIndex) 2.dp else 0.dp, if (index == controller.pageIndex) colors.link else Color.Transparent)
                            .clickable { onSelect(index) }
                            .semantics { contentDescription = "Page ${index + 1}" },
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("${index + 1}", style = BnType.small, color = if (index == controller.pageIndex) colors.text else colors.textMuted)
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clickable(onClick = onAdd)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BnIcon(BnIcons.Plus, colors.textSoft, size = 16.dp)
            if (!compact) Text("Add page", style = BnType.label, color = colors.textSoft)
        }
    }
}

/** Phones: the outline covers the editor below the toolbar; picking an entry jumps there and closes it. */
@Composable
fun OutlineSheet(controller: EditorController, onSelect: (Int) -> Unit) {
    BackHandler { controller.outlineOpen = false }
    Column(Modifier.fillMaxSize().background(Bn.colors.bgSidebar)) {
        OutlineSwitch(controller)
        OutlineList(
            controller.outline,
            controller.pageIndex,
            onSelect = { page ->
                controller.outlineOpen = false
                onSelect(page)
            },
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun OutlineSwitch(controller: EditorController) {
    Segmented(
        options = listOf(false, true),
        selected = controller.outlineOpen,
        label = { if (it) "Outline" else "Pages" },
        onSelect = { controller.outlineOpen = it },
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp).fillMaxWidth(),
        fill = true,
    )
}

/** The outline of the notebook's PDFs; entries whose page was left out at import are dimmed and do nothing. */
@Composable
private fun OutlineList(sections: List<PdfNavigation.OutlineSection>, currentPage: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val c = Bn.colors
    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
        for (section in sections) {
            if (sections.size > 1) {
                item(key = "pdf/${section.firstPage}") {
                    Text(
                        "PDF from page ${section.firstPage + 1}",
                        style = BnType.small,
                        color = c.textMuted,
                        modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
            }
            itemsIndexed(section.rows, key = { index, _ -> "${section.firstPage}/$index" }) { _, row ->
                val target = row.page
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .then(if (target != null) Modifier.clickable { onSelect(target) } else Modifier)
                        .padding(start = 16.dp + 12.dp * row.depth.coerceAtMost(MAX_OUTLINE_INDENT), end = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        row.title.ifEmpty { "Untitled" },
                        style = if (row.depth == 0) BnType.label else BnType.small,
                        color = when (target) {
                            null -> c.textDisabled
                            currentPage -> c.text
                            else -> c.textSoft
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (target != null) Text("${target + 1}", style = BnType.small, color = c.textMuted)
                }
            }
        }
    }
}

private const val MAX_OUTLINE_INDENT = 6

/**
 * A page with its ink, drawn small off the main thread. Shows the plain paper until the picture is ready, and
 * keeps the old picture while the page being edited is redrawn.
 */
@Composable
private fun PageThumbnail(controller: EditorController, page: PageMeta, isCurrent: Boolean, width: Dp, modifier: Modifier) {
    val widthPx = with(LocalDensity.current) { width.roundToPx() }
    val version = if (isCurrent) controller.contentVersion else -1
    var image by remember(page.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(page, widthPx, version, controller.pdfVersion) {
        // While writing, wait for a pause; a new stroke restarts this effect, so only the last one renders.
        if (isCurrent && image != null) delay(LIVE_THUMBNAIL_DELAY_MILLIS)
        image = controller.thumbnail(page, widthPx)
    }
    Box(modifier.width(width).aspectRatio(page.width / page.height)) {
        val shown = image
        if (shown == null) {
            PaperPreview(page, Modifier.fillMaxSize())
        } else {
            Image(shown, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
    }
}

private const val LIVE_THUMBNAIL_DELAY_MILLIS = 300L

/** A page's paper and pattern drawn small: placeholder for thumbnails and the paper picker. */
@Composable
fun PaperPreview(page: PageMeta, modifier: Modifier = Modifier) {
    val paper = Color(page.paperColor)
    val rule = Color(PaperColors.ruleColorFor(page.paperColor))
    // clipToBounds: the grid loop runs to the longer page side, and Canvas does not clip on its own.
    Canvas(modifier.aspectRatio(page.width / page.height).clipToBounds().background(paper)) {
        val s = size.width / page.width
        when (page.template) {
            PaperTemplate.BLANK -> Unit
            PaperTemplate.RULED -> {
                var y = PaperGeometry.TOP_MARGIN
                while (y < page.height) {
                    drawLine(rule, Offset(0f, y * s), Offset(size.width, y * s), strokeWidth = 1f)
                    y += PaperGeometry.LINE_SPACING
                }
            }
            PaperTemplate.GRID -> {
                var v = PaperGeometry.GRID_SPACING
                while (v < maxOf(page.width, page.height)) {
                    drawLine(rule, Offset(0f, v * s), Offset(size.width, v * s), strokeWidth = 1f)
                    drawLine(rule, Offset(v * s, 0f), Offset(v * s, size.height), strokeWidth = 1f)
                    v += PaperGeometry.GRID_SPACING
                }
            }
            PaperTemplate.DOTTED -> {
                var y = PaperGeometry.DOT_SPACING
                while (y < page.height) {
                    var x = PaperGeometry.DOT_SPACING
                    while (x < page.width) {
                        drawCircle(rule, radius = 1f, center = Offset(x * s, y * s))
                        x += PaperGeometry.DOT_SPACING
                    }
                    y += PaperGeometry.DOT_SPACING
                }
            }
        }
    }
}

@Composable
private fun TopEndPopup(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(-16, 190),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) { content() }
}

@Composable
fun MoreMenu(controller: EditorController, onDismiss: () -> Unit, onRename: () -> Unit, onDeletePage: () -> Unit, onSearch: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    TopEndPopup(onDismiss) {
        MenuPanel(width = 250.dp) {
            MenuPanelItem("Rename notebook", { onDismiss(); onRename() }, icon = BnIcons.Text)
            if (isCompact()) {
                MenuPanelItem(stringResource(R.string.notebook_search), { onDismiss(); onSearch() }, icon = BnIcons.Search)
                MenuPanelItem(
                    if (controller.readOnly) "Turn off read-only" else "Read-only lock",
                    { onDismiss(); controller.toggleReadOnly() },
                    icon = if (controller.readOnly) BnIcons.Unlock else BnIcons.Lock,
                )
                if (!controller.readOnly) MenuPanelItem("Insert picture", { onDismiss(); controller.pickImage() }, icon = BnIcons.Image)
                if (!controller.readOnly) MenuPanelItem("Shapes", { onDismiss(); controller.selectTool(Tool.SHAPES) }, icon = BnIcons.Shapes)
            }
            if (controller.canPaste) MenuPanelItem("Paste", { onDismiss(); controller.paste() }, icon = BnIcons.Copy, trailing = "Ctrl+V")
            if (!controller.currentPageIsPdf) {
                MenuPanelDivider()
                PaperTemplate.entries.forEach { template ->
                    MenuPanelItem(
                        "Page: ${templateName(template)}",
                        { onDismiss(); scope.launch { controller.changeTemplate(template) } },
                        icon = BnIcons.Templates,
                    )
                }
            }
            MenuPanelDivider()
            MenuPanelItem("Delete page", { onDismiss(); onDeletePage() }, icon = BnIcons.Trash, danger = true)
        }
    }
}

@Composable
fun AddPageMenu(controller: EditorController, onDismiss: () -> Unit, onInsertPdf: () -> Unit) {
    val scope = rememberCoroutineScope()
    TopEndPopup(onDismiss) {
        MenuPanel(width = 240.dp) {
            MenuPanelItem("Same paper after this page", { onDismiss(); scope.launch { controller.addPageAfterCurrent() } }, icon = BnIcons.AddPage)
            MenuPanelItem("Insert PDF pages", { onDismiss(); onInsertPdf() }, icon = BnIcons.ImportPdf)
            MenuPanelDivider()
            PaperTemplate.entries.forEach { template ->
                MenuPanelItem(
                    "${templateName(template)} page",
                    {
                        onDismiss()
                        scope.launch {
                            controller.addPageAfterCurrent()
                            controller.changeTemplate(template)
                        }
                    },
                    icon = BnIcons.Templates,
                )
            }
        }
    }
}

fun templateName(template: PaperTemplate) = when (template) {
    PaperTemplate.BLANK -> "Blank"
    PaperTemplate.RULED -> "Ruled"
    PaperTemplate.GRID -> "Grid"
    PaperTemplate.DOTTED -> "Dotted"
}
