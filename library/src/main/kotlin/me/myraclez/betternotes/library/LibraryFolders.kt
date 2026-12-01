package me.myraclez.betternotes.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import me.myraclez.betternotes.core.model.Folder
import me.myraclez.betternotes.core.model.FolderTree
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnIcon
import me.myraclez.betternotes.design.BnIcons
import me.myraclez.betternotes.design.BnSizes
import me.myraclez.betternotes.design.BnType
import me.myraclez.betternotes.design.MenuPanel
import me.myraclez.betternotes.design.MenuPanelDivider
import me.myraclez.betternotes.design.MenuPanelItem

/** A folder in the library grid: same footprint as a notebook cover, so the grid stays even (decision 0010). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FolderTile(folder: Folder, itemCount: Int, coverScale: Float, onOpen: () -> Unit, onMenu: () -> Unit) {
    val colors = Bn.colors
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onMenu, role = Role.Button)
            .semantics { contentDescription = folder.name },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(BnSizes.coverWidth * coverScale, BnSizes.coverHeight * coverScale)
                .clip(RoundedCornerShape(BnSizes.groupRadius))
                .background(colors.bgGroup),
            contentAlignment = Alignment.Center,
        ) {
            BnIcon(BnIcons.Folder, colors.textSoft, size = 44.dp * coverScale)
        }
        Row(
            Modifier
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClick = onMenu)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(folder.name, style = BnType.row, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            BnIcon(BnIcons.ChevronDown, Color(0xFFA8A8A8), size = 14.dp)
        }
        Text(
            if (itemCount == 1) "1 item" else "$itemCount items",
            style = BnType.caption,
            color = colors.textMuted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
internal fun FolderMenu(folder: Folder, onDismiss: () -> Unit, onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    Popup(alignment = Alignment.Center, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        MenuPanel(width = 240.dp) {
            MenuTitle(folder.name)
            MenuPanelItem("Open", onOpen, icon = BnIcons.Folder)
            MenuPanelItem("Rename", onRename, icon = BnIcons.Text)
            MenuPanelDivider()
            MenuPanelItem("Delete folder", onDelete, icon = BnIcons.Trash, danger = true)
        }
    }
}

/** "Move to folder": the top level and every folder as an indented list; the current place has a check mark. */
@Composable
internal fun MoveToFolderMenu(title: String, current: String, tree: FolderTree, onDismiss: () -> Unit, onMove: (String) -> Unit) {
    Popup(alignment = Alignment.Center, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        MenuPanel(width = 260.dp) {
            MenuTitle("Move “$title” to")
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                FolderChoice("Documents", depth = 0, selected = current == Folder.TOP_LEVEL) { onMove(Folder.TOP_LEVEL) }
                tree.flattened().forEach { (folder, depth) ->
                    FolderChoice(folder.name, depth = depth + 1, selected = folder.id == current) { onMove(folder.id) }
                }
            }
        }
    }
}

@Composable
private fun FolderChoice(label: String, depth: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = Bn.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 10.dp + 16.dp * depth.coerceAtMost(MAX_INDENT), end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BnIcon(BnIcons.Folder, colors.textSoft, size = 18.dp)
        Text(label, style = BnType.body, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (selected) BnIcon(BnIcons.Check, colors.textSoft, size = 16.dp) else Spacer(Modifier.width(16.dp))
    }
}

@Composable
private fun MenuTitle(text: String) {
    Text(
        text,
        style = BnType.label,
        color = Bn.colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

/** Deep trees stop indenting so names stay readable in the narrow menu. */
private const val MAX_INDENT = 5
