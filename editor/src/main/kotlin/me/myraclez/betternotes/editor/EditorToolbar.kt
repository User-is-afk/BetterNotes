package me.myraclez.betternotes.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.myraclez.betternotes.core.model.Tool
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnIcons
import me.myraclez.betternotes.design.BnSizes
import me.myraclez.betternotes.design.ToolButton
import me.myraclez.betternotes.design.ToolbarSeparator
import me.myraclez.betternotes.design.isCompact

/**
 * The 46 px toolbar in the order of the Editor design. Buttons for tools of later milestones are shown
 * disabled so the layout matches the design; docs/TASKS.md lists when each one arrives.
 */
@Composable
fun EditorToolbar(
    controller: EditorController,
    pagesOpen: Boolean,
    onTogglePages: () -> Unit,
    onAddPage: () -> Unit,
    onAddPageLong: () -> Unit,
    onMore: () -> Unit,
    searchOpen: Boolean = false,
    onSearch: () -> Unit = {},
) {
    val colors = Bn.colors
    if (isCompact()) {
        CompactToolbar(controller, pagesOpen, onTogglePages, onAddPage, onAddPageLong, onMore)
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(BnSizes.toolbarHeight)
            .background(colors.toolbar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolButton(BnIcons.Thumbnails, "Page thumbnails", onTogglePages, selected = pagesOpen)
        ToolButton(BnIcons.Search, stringResource(R.string.notebook_search), onSearch, selected = searchOpen)
        ToolButton(BnIcons.Outline, "Outline (coming in M2)", {}, enabled = false)
        ToolButton(
            if (controller.readOnly) BnIcons.Lock else BnIcons.Unlock,
            if (controller.readOnly) "Read-only on" else "Read-only lock",
            controller::toggleReadOnly,
            selected = controller.readOnly,
        )
        Spacer(Modifier.weight(1f))
        val enabled = !controller.readOnly
        ToolButton(BnIcons.Lasso, "Lasso", { controller.selectTool(Tool.LASSO) }, selected = controller.tool == Tool.LASSO, enabled = enabled)
        ToolbarSeparator()
        ToolButton(BnIcons.Pen, "Pen", { controller.selectTool(Tool.PEN) }, selected = controller.tool == Tool.PEN, enabled = enabled)
        ToolButton(
            BnIcons.Highlighter,
            "Highlighter",
            { controller.selectTool(Tool.HIGHLIGHTER) },
            selected = controller.tool == Tool.HIGHLIGHTER,
            enabled = enabled,
        )
        ToolButton(BnIcons.Eraser, "Eraser", { controller.selectTool(Tool.ERASER) }, selected = controller.tool == Tool.ERASER, enabled = enabled)
        ToolButton(BnIcons.Ruler, "Ruler (coming in M5)", {}, enabled = false)
        ToolButton(BnIcons.Text, "Text", { controller.selectTool(Tool.TEXT) }, selected = controller.tool == Tool.TEXT, enabled = enabled)
        ToolButton(BnIcons.Image, "Insert picture", controller::pickImage, selected = controller.tool == Tool.IMAGE, enabled = enabled)
        ToolButton(BnIcons.Shapes, "Shapes", { controller.selectTool(Tool.SHAPES) }, selected = controller.tool == Tool.SHAPES, enabled = enabled)
        ToolButton(BnIcons.Stickers, "Stickers (coming in M5)", {}, enabled = false)
        ToolButton(BnIcons.StickyNote, "Sticky note (coming in M5)", {}, enabled = false)
        ToolButton(BnIcons.Tape, "Tape (coming in M5)", {}, enabled = false)
        ToolButton(BnIcons.Laser, "Laser pointer", { controller.selectTool(Tool.LASER) }, selected = controller.tool == Tool.LASER)
        ToolbarSeparator()
        ToolButton(BnIcons.Mic, "Voice recording (coming in M5)", {}, enabled = false)
        Spacer(Modifier.weight(1f))
        ToolButton(BnIcons.Globe, "Browser, Ctrl+B (coming in M4)", {}, enabled = false)
        ToolButton(BnIcons.Chat, "ChatGPT, Ctrl+Alt+Right Shift (coming in M4)", {}, enabled = false)
        ToolButton(BnIcons.AddPage, "Add page. Long-press: choose paper", onAddPage, onLongClick = onAddPageLong, enabled = enabled)
        ToolButton(BnIcons.Scan, "Scan document (coming in M2)", {}, enabled = false)
        ToolButton(BnIcons.Export, "Export as PDF (coming in M2)", {}, enabled = false)
        ToolButton(BnIcons.More, "More", onMore)
        Spacer(Modifier.width(0.dp))
    }
}

/**
 * Phones: only the tools that work today, so the bar fits a 360 dp screen. The read-only lock and "Insert picture"
 * move into More.
 * See docs/decisions/0004.
 */
@Composable
private fun CompactToolbar(
    controller: EditorController,
    pagesOpen: Boolean,
    onTogglePages: () -> Unit,
    onAddPage: () -> Unit,
    onAddPageLong: () -> Unit,
    onMore: () -> Unit,
) {
    val colors = Bn.colors
    val enabled = !controller.readOnly
    Row(
        Modifier
            .fillMaxWidth()
            .height(BnSizes.toolbarHeight)
            .background(colors.toolbar)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolButton(BnIcons.Thumbnails, "Page thumbnails", onTogglePages, selected = pagesOpen)
        Spacer(Modifier.weight(1f))
        ToolButton(BnIcons.Lasso, "Lasso", { controller.selectTool(Tool.LASSO) }, selected = controller.tool == Tool.LASSO, enabled = enabled)
        ToolButton(BnIcons.Pen, "Pen", { controller.selectTool(Tool.PEN) }, selected = controller.tool == Tool.PEN, enabled = enabled)
        ToolButton(
            BnIcons.Highlighter,
            "Highlighter",
            { controller.selectTool(Tool.HIGHLIGHTER) },
            selected = controller.tool == Tool.HIGHLIGHTER,
            enabled = enabled,
        )
        ToolButton(BnIcons.Eraser, "Eraser", { controller.selectTool(Tool.ERASER) }, selected = controller.tool == Tool.ERASER, enabled = enabled)
        ToolButton(BnIcons.Text, "Text", { controller.selectTool(Tool.TEXT) }, selected = controller.tool == Tool.TEXT, enabled = enabled)
        ToolButton(BnIcons.Laser, "Laser pointer", { controller.selectTool(Tool.LASER) }, selected = controller.tool == Tool.LASER)
        Spacer(Modifier.weight(1f))
        ToolButton(BnIcons.AddPage, "Add page. Long-press: choose paper", onAddPage, onLongClick = onAddPageLong, enabled = enabled)
        ToolButton(BnIcons.More, "More", onMore)
    }
}
