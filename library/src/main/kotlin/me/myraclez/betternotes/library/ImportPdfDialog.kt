package me.myraclez.betternotes.library

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.graphics.createBitmap
import me.myraclez.betternotes.core.model.CoverColors
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnDialog
import me.myraclez.betternotes.design.BnIcon
import me.myraclez.betternotes.design.BnIcons
import me.myraclez.betternotes.design.BnSwitch
import me.myraclez.betternotes.design.BnTextField
import me.myraclez.betternotes.design.BnType
import me.myraclez.betternotes.design.ColorDot
import me.myraclez.betternotes.design.MenuPanel
import me.myraclez.betternotes.design.MenuPanelItem
import me.myraclez.betternotes.design.NotebookCover
import me.myraclez.betternotes.design.PillButton
import me.myraclez.betternotes.design.Segmented
import me.myraclez.betternotes.design.isCompact
import me.myraclez.betternotes.pdf.PdfDocument
import me.myraclez.betternotes.pdf.PdfException
import kotlin.math.roundToInt

/** Import dialog (design: ImportPDF): options on the left, the PDF's pages on the right; one column on phones. */
@Composable
fun ImportPdfDialog(
    fileName: String,
    fileSize: Long,
    document: PdfDocument,
    choices: ImportChoices,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val c = Bn.colors
    val thumbnails = remember(document) { PdfPageThumbnails(document) }
    val compact = isCompact()
    val size = if (compact) {
        Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.94f)
    } else {
        Modifier.widthIn(max = 860.dp).fillMaxWidth(0.94f).heightIn(max = 712.dp).fillMaxHeight(0.92f)
    }
    BnDialog(onDismiss = onCancel, modifier = size) {
        Column(Modifier.fillMaxSize()) {
            if (compact) {
                Column(Modifier.weight(1f).background(c.bgDialogMain)) {
                    Column(Modifier.background(c.bgDialogSide).padding(16.dp)) {
                        Options(fileName, fileSize, choices, thumbnails, compact = true)
                    }
                    Pages(choices, thumbnails, compact = true)
                }
            } else {
                Row(Modifier.weight(1f)) {
                    Column(
                        Modifier
                            .width(290.dp)
                            .fillMaxHeight()
                            .background(c.bgDialogSide)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 24.dp),
                    ) {
                        Options(fileName, fileSize, choices, thumbnails, compact = false)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().background(c.bgDialogMain)) {
                        Pages(choices, thumbnails, compact = false)
                    }
                }
            }
            Footer(choices, compact, onConfirm, onCancel)
        }
    }
}

@Composable
private fun ColumnScope.Options(fileName: String, fileSize: Long, choices: ImportChoices, thumbnails: PdfPageThumbnails, compact: Boolean) {
    FileCard(fileName, fileSize, choices.pageCount)
    Label("Import as", top = if (compact) 14.dp else 22.dp)
    Segmented(
        options = ImportChoices.Mode.entries,
        selected = choices.mode,
        label = { if (it == ImportChoices.Mode.NEW) "New notebook" else "Add to notebook" },
        onSelect = { choices.mode = it },
        modifier = Modifier.fillMaxWidth(),
        fill = true,
    )
    if (choices.mode == ImportChoices.Mode.NEW) {
        Label("Title", top = if (compact) 12.dp else 20.dp)
        BnTextField(value = choices.title, onValueChange = { choices.title = it }, modifier = Modifier.fillMaxWidth(), placeholder = "Untitled")
        if (!compact) {
            Label("Cover", top = 20.dp)
            CoverChoice(choices, thumbnails)
        }
    } else {
        Label("Notebook", top = if (compact) 12.dp else 20.dp)
        NotebookPicker(choices)
        Label("Insert", top = if (compact) 12.dp else 20.dp)
        Segmented(
            options = choices.positions,
            selected = choices.position,
            label = choices::positionLabel,
            onSelect = { choices.position = it },
            modifier = Modifier.fillMaxWidth(),
            fill = true,
        )
    }
    Box(Modifier.padding(top = if (compact) 14.dp else 22.dp).fillMaxWidth().height(1.dp).background(Bn.colors.divider))
    SwitchRow("Keep links and outline", choices.keepLinks, top = 8.dp) { choices.keepLinks = it }
}

@Composable
private fun SwitchRow(text: String, checked: Boolean, top: Dp, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.padding(top = top).fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text, style = BnType.body, color = Bn.colors.textDim, modifier = Modifier.weight(1f))
        BnSwitch(checked, onChange, text)
    }
}

@Composable
private fun FileCard(title: String, fileSize: Long, pageCount: Int) {
    val c = Bn.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.bgDialogMain)
            .border(1.dp, c.divider, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(38.dp, 46.dp).clip(RoundedCornerShape(4.dp)).background(c.controlOff).padding(bottom = 6.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Text("PDF", style = BnType.caption.copy(fontWeight = FontWeight.Bold), color = c.textSoft)
        }
        Column(Modifier.weight(1f)) {
            Text(title.ifEmpty { "PDF" }, style = BnType.body.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (pageCount == 1) "1 page" else "$pageCount pages") + " · " + FileSizes.format(fileSize),
                style = BnType.small,
                color = c.textMuted,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
private fun CoverChoice(choices: ImportChoices, thumbnails: PdfPageThumbnails) {
    val c = Bn.colors
    var open by remember { mutableStateOf(false) }
    val cover = choices.cover
    val firstPage = choices.selected.minOrNull() ?: 0
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val color = (cover as? PdfImporter.Cover.Color)?.color ?: PdfImporter.DEFAULT_COVER_COLOR
        val image = if (cover == PdfImporter.Cover.FirstPage) thumbnail(thumbnails, firstPage, 46.dp) else null
        NotebookCover(Color(color), width = 46.dp, height = 62.dp, showStar = false, image = image)
        Text(
            if (cover == PdfImporter.Cover.FirstPage) "First page of the PDF" else "Cover color",
            style = BnType.label,
            color = c.textDim,
            modifier = Modifier.weight(1f),
        )
        PillButton("Change", { open = !open }, height = 30.dp)
    }
    if (open) {
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PillButton("First page", { choices.cover = PdfImporter.Cover.FirstPage; open = false }, height = 28.dp)
            CoverColors.all.chunked(COLORS_PER_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { color ->
                        ColorDot(
                            Color(color),
                            selected = cover == PdfImporter.Cover.Color(color),
                            description = "Cover color",
                            onClick = { choices.cover = PdfImporter.Cover.Color(color); open = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotebookPicker(choices: ImportChoices) {
    val c = Bn.colors
    var open by remember { mutableStateOf(false) }
    val current = choices.notebooks.firstOrNull { it.notebookId == choices.notebookId }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.bgPill)
                .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { open = true }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (current != null) NotebookCover(Color(current.coverColor), width = 18.dp, height = 24.dp, showStar = false)
            Text(
                current?.title ?: "No notebook yet",
                style = BnType.body,
                color = if (current != null) c.textSoft else c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            BnIcon(BnIcons.ChevronDown, c.textSoft, size = 14.dp)
        }
        if (open && choices.notebooks.isNotEmpty()) {
            Popup(offset = IntOffset(0, 0), onDismissRequest = { open = false }, properties = PopupProperties(focusable = true)) {
                MenuPanel(width = 246.dp) {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(choices.notebooks, key = { it.id }) { notebook ->
                            MenuPanelItem(notebook.title, { choices.chooseNotebook(notebook.notebookId); open = false })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Pages(choices: ImportChoices, thumbnails: PdfPageThumbnails, compact: Boolean) {
    val c = Bn.colors
    val side = if (compact) 16.dp else 24.dp
    val heading: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text("Pages", style = BnType.row.copy(fontWeight = FontWeight.SemiBold, fontSize = BnType.groupTitle.fontSize * 0.94f), color = c.text)
            Text(
                if (choices.rangeInvalid) "Type pages like 1–3, 7" else "${choices.selected.size} of ${choices.pageCount} selected · tap a page to leave it out",
                style = BnType.small,
                color = if (choices.rangeInvalid) c.danger else c.textMuted,
                maxLines = 2,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
    val rangeControls: @Composable (Modifier) -> Unit = { fieldModifier ->
        BnTextField(
            value = choices.rangeText,
            onValueChange = choices::editRange,
            modifier = fieldModifier,
            placeholder = "1–${choices.pageCount}",
            textStyle = BnType.label,
        )
        PillButton("Select all", choices::selectAll, height = 30.dp)
    }
    if (compact) {
        // Phones: the range gets its own row, wide enough to read.
        Column(Modifier.fillMaxWidth().padding(horizontal = side, vertical = 12.dp)) {
            heading(Modifier.fillMaxWidth())
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rangeControls(Modifier.weight(1f))
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = side, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            heading(Modifier.weight(1f))
            rangeControls(Modifier.width(128.dp))
        }
    }
    LazyVerticalGrid(
        columns = if (compact) GridCells.Adaptive(CELL_WIDTH) else GridCells.Fixed(TABLET_COLUMNS),
        contentPadding = PaddingValues(start = side, end = side, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f).fillMaxWidth(),
    ) {
        items(choices.pageCount) { index ->
            PageCell(index, index in choices.selected, thumbnails, onToggle = { choices.toggle(index) })
        }
    }
}

@Composable
private fun PageCell(index: Int, on: Boolean, thumbnails: PdfPageThumbnails, onToggle: () -> Unit) {
    val c = Bn.colors
    val ratio = thumbnails.aspectRatio(index)
    Column(
        Modifier
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics {
                contentDescription = "Page ${index + 1}"
                selected = on
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .border(if (on) 2.dp else 1.dp, if (on) c.primary else c.controlOff)
                .padding(if (on) 2.dp else 3.dp),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(ratio).alpha(if (on) 1f else OFF_ALPHA).background(Color.White)) {
                thumbnail(thumbnails, index, THUMB_WIDTH)?.let {
                    Image(it, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (on) c.primary else Color.Black.copy(alpha = 0.35f))
                    .then(if (on) Modifier else Modifier.border(1.5.dp, Color.White, CircleShape)),
                contentAlignment = Alignment.Center,
            ) {
                if (on) BnIcon(BnIcons.Check, Color.White, size = 11.dp)
            }
        }
        Text("${index + 1}", style = BnType.caption, color = if (on) c.textDim else c.textDisabled)
    }
}

@Composable
private fun Footer(choices: ImportChoices, compact: Boolean, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val c = Bn.colors
    Column(Modifier.fillMaxWidth().background(c.bgDialogMain)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.dividerSoft))
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = if (compact) 16.dp else 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (compact) {
                Spacer(Modifier.weight(1f))
            } else {
                Text(
                    "Opens at once. The PDF itself is never changed.",
                    style = BnType.small,
                    color = c.textQuiet,
                    modifier = Modifier.weight(1f),
                )
            }
            PillButton("Cancel", onCancel)
            PillButton(choices.confirmLabel, onConfirm, filled = true, enabled = choices.canConfirm)
        }
    }
}

@Composable
private fun Label(text: String, top: Dp) {
    Text(text, style = BnType.label, color = Bn.colors.textDim, modifier = Modifier.padding(top = top, bottom = 8.dp))
}

/** A page picture, drawn on the PDF thread the first time the cell shows. */
@Composable
private fun thumbnail(thumbnails: PdfPageThumbnails, index: Int, width: Dp): ImageBitmap? {
    val widthPx = with(LocalDensity.current) { width.roundToPx() }
    val image by produceState(thumbnails.cached(index, widthPx), index, widthPx) {
        if (value == null) value = thumbnails.load(index, widthPx)
    }
    return image
}

/** Small pictures of a PDF's pages for the dialog, kept in a memory cache while it is open. */
internal class PdfPageThumbnails(private val document: PdfDocument) {
    private val memory = object : LruCache<String, ImageBitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * BYTES_PER_PIXEL
    }

    /** Width over height, kept between tall and wide limits so odd pages do not break the grid. */
    fun aspectRatio(index: Int): Float {
        val size = document.pageSize(index)
        if (size.width <= 0f || size.height <= 0f) return A4_RATIO
        return (size.width / size.height).coerceIn(MIN_RATIO, MAX_RATIO)
    }

    fun cached(index: Int, widthPx: Int): ImageBitmap? = memory.get(key(index, widthPx))

    suspend fun load(index: Int, widthPx: Int): ImageBitmap? {
        cached(index, widthPx)?.let { return it }
        val size = document.pageSize(index)
        if (size.width <= 0f || widthPx <= 0) return null
        val scale = widthPx / size.width
        val heightPx = (widthPx / aspectRatio(index)).roundToInt().coerceAtLeast(1)
        val bitmap = createBitmap(widthPx, heightPx)
        return try {
            document.render(index, bitmap, left = 0f, top = 0f, scale = scale)
            bitmap.asImageBitmap().also { memory.put(key(index, widthPx), it) }
        } catch (_: PdfException) {
            null
        } catch (_: IllegalStateException) {
            null // The dialog closed and the PDF with it.
        }
    }

    private fun key(index: Int, widthPx: Int) = "$index/$widthPx"

    private companion object {
        const val MEMORY_BYTES = 16 * 1024 * 1024
        const val BYTES_PER_PIXEL = 4
        const val A4_RATIO = 595f / 842f
        const val MIN_RATIO = 0.4f
        const val MAX_RATIO = 2.5f
    }
}

/** "3.1 MB" for a file size in bytes. */
object FileSizes {
    private const val KB = 1024.0
    private const val MB = KB * 1024

    fun format(bytes: Long): String = when {
        bytes >= MB -> "%.1f MB".format(java.util.Locale.ROOT, bytes / MB)
        bytes >= KB -> "${(bytes / KB).roundToInt()} KB"
        else -> "$bytes B"
    }
}

private val THUMB_WIDTH = 74.dp

/** Phones: a thumbnail of about 74 dp with its ring and gap. Tablets show six across, as in the design. */
private val CELL_WIDTH = 80.dp
private const val TABLET_COLUMNS = 6
private const val OFF_ALPHA = 0.35f
private const val COLORS_PER_ROW = 6
