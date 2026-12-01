package me.myraclez.betternotes.design

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun BnIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = BnSizes.iconSize, description: String? = null) {
    Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = modifier.size(size))
}

/** 38 × 34 toolbar button. Selected tools get the light primary background from the design. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ToolButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
) {
    val c = Bn.colors
    val shape = RoundedCornerShape(BnSizes.toolButtonRadius)
    Box(
        modifier = modifier
            .size(BnSizes.toolButtonWidth, BnSizes.toolButtonHeight)
            .clip(shape)
            .background(if (selected) c.toolSelected else Color.Transparent)
            .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick, role = Role.Button)
            .semantics {
                contentDescription = description
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        val tint = when {
            !enabled -> c.textDisabled
            selected -> c.toolSelectedFg
            else -> c.text
        }
        BnIcon(icon, tint)
    }
}

/** Smaller button used in floating option rows (pen options, undo box). */
@Composable
fun SubButton(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    width: Dp = BnSizes.subButtonWidth,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = Bn.colors
    Box(
        modifier = modifier
            .size(width, BnSizes.subButtonHeight)
            .clip(RoundedCornerShape(BnSizes.subButtonRadius))
            .background(if (selected) c.subSelected else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun ToolbarSeparator(color: Color = Color.White.copy(alpha = 0.18f)) {
    Box(Modifier.padding(horizontal = 6.dp).size(1.dp, 22.dp).background(color))
}

/** Rounded pill button. `filled` uses the primary color (the design's "+ New" and dialog CTAs). */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    leading: ImageVector? = null,
    trailing: ImageVector? = null,
    height: Dp = 34.dp,
) {
    val c = Bn.colors
    val background = when {
        !enabled -> c.controlOff
        filled -> c.primary
        else -> c.bgPill
    }
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(background)
            .then(if (filled) Modifier else Modifier.border(1.dp, c.divider, RoundedCornerShape(height / 2)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = if (leading != null) 10.dp else 14.dp, end = if (trailing != null) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val fg = if (filled) Color.White else c.textSoft
        if (leading != null) BnIcon(leading, fg, size = 18.dp)
        Text(text, style = BnType.button.copy(fontWeight = if (filled) FontWeight.SemiBold else FontWeight.Normal), color = if (enabled) fg else c.textMuted)
        if (trailing != null) BnIcon(trailing, fg, size = 14.dp)
    }
}

/** 40 × 24 switch with a white 20 px knob. */
@Composable
fun BnSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, description: String, modifier: Modifier = Modifier) {
    val c = Bn.colors
    Box(
        modifier = modifier
            .size(40.dp, 24.dp)
            .clip(CircleShape)
            .background(if (checked) c.primary else c.controlOff)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .semantics {
                contentDescription = description
                stateDescription = if (checked) "On" else "Off"
            },
    ) {
        Box(
            Modifier
                .offset(x = if (checked) 18.dp else 2.dp, y = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/** Segmented control: 28 high, radius 6 inside 8. With `fill` the options share the full width equally. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    val c = Bn.colors
    Row(
        modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.bgCanvas)
            .padding(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                Modifier
                    .then(if (fill) Modifier.weight(1f) else Modifier)
                    .height(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) c.controlOff else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(option) }
                    .semantics { this.selected = isSelected }
                    .padding(horizontal = if (fill) 4.dp else 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), style = BnType.label, color = if (isSelected) c.text else c.textMuted, maxLines = 1)
            }
        }
    }
}

/** A rounded group of settings rows (#232323, radius 12). */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Bn.colors
    Column(modifier) {
        if (title != null) {
            Text(title, style = BnType.groupTitle, color = c.text, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(BnSizes.groupRadius))
                .background(c.bgGroup),
            content = content,
        )
    }
}

/** One settings row, at least 46 high, with a divider above every row but the first. */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    first: Boolean = false,
    onClick: (() -> Unit)? = null,
    // Wide controls (segmented choices) go under the title on phones instead of squeezing it.
    wide: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = Bn.colors
    Column(modifier.fillMaxWidth()) {
        if (!first) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(c.divider))
        if (wide && isCompact()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(title, style = BnType.row, color = c.text)
                if (subtitle != null) Text(subtitle, style = BnType.label, color = c.textMuted)
                Row(Modifier.padding(top = 8.dp), content = trailing)
            }
            return
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = BnSizes.settingsRowHeight)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = BnType.row, color = c.text)
                if (subtitle != null) Text(subtitle, style = BnType.label, color = c.textMuted)
            }
            trailing()
        }
    }
}

/** One item of a context menu pill. `danger` items are drawn in the danger color. */
data class MenuItem(val label: String, val danger: Boolean = false, val enabled: Boolean = true, val onClick: () -> Unit)

/** Context menu: one dark pill (#2A2A2A, height 36, radius 10), words not icons, at most six items plus More. */
@Composable
fun ContextMenuPill(items: List<MenuItem>, modifier: Modifier = Modifier) {
    val c = Bn.colors
    Row(
        modifier
            .shadow(12.dp, RoundedCornerShape(BnSizes.menuRadius))
            .height(BnSizes.menuHeight)
            .clip(RoundedCornerShape(BnSizes.menuRadius))
            .background(c.bgMenu)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) Box(Modifier.size(1.dp, 18.dp).background(c.menuDivider))
            Box(
                Modifier
                    .height(BnSizes.menuItemHeight)
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val color = when {
                    !item.enabled -> c.textDisabled
                    item.danger -> c.danger
                    else -> c.text
                }
                Text(item.label, style = BnType.label, color = color, maxLines = 1)
            }
        }
    }
}

/** A vertical menu panel (the "+ New" dropdown and More lists). */
@Composable
fun MenuPanel(modifier: Modifier = Modifier, width: Dp = 230.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = Bn.colors
    Column(
        modifier
            .width(width)
            .shadow(16.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(c.bgMenu)
            .padding(6.dp),
        content = content,
    )
}

@Composable
fun MenuPanelItem(label: String, onClick: () -> Unit, icon: ImageVector? = null, trailing: String? = null, danger: Boolean = false) {
    val c = Bn.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) BnIcon(icon, if (danger) c.danger else Color(0xFFB5B5B5), size = 18.dp)
        Text(label, style = BnType.body, color = if (danger) c.danger else c.text, modifier = Modifier.weight(1f), maxLines = 1)
        if (trailing != null) Text(trailing, style = BnType.small, color = c.textMuted)
    }
}

@Composable
fun MenuPanelDivider() {
    Box(Modifier.padding(horizontal = 6.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Bn.colors.menuDivider))
}

/** Dialog with the design's 14 px radius over a dark scrim. */
@Composable
fun BnDialog(onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier
                .shadow(30.dp, RoundedCornerShape(BnSizes.dialogRadius))
                .clip(RoundedCornerShape(BnSizes.dialogRadius))
                .background(Bn.colors.bgDialogMain),
            content = content,
        )
    }
}

/** Single-line text field: #2A2A2A, radius 10, 40 high. */
@Composable
fun BnTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    onDone: (() -> Unit)? = null,
    textStyle: TextStyle = BnType.row,
    /** Hides the text and asks the keyboard not to learn or suggest it. */
    password: Boolean = false,
) {
    val c = Bn.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle.copy(color = c.text),
        cursorBrush = SolidColor(c.link),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, keyboardType = if (password) KeyboardType.Password else KeyboardType.Unspecified),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.bgInput)
            .border(1.dp, Color(0xFF353535), RoundedCornerShape(10.dp)),
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, style = textStyle, color = c.textQuiet, maxLines = 1)
                inner()
            }
        },
    )
}

/** A notebook cover as in the library: spine shade, light band, edge highlight and an optional label. With
 * an `image` (the first page of an imported PDF) the picture fills the cover instead of the color, label and band. */
@Composable
fun NotebookCover(
    color: Color,
    modifier: Modifier = Modifier,
    width: Dp = BnSizes.coverWidth,
    height: Dp = BnSizes.coverHeight,
    label: String? = null,
    favorite: Boolean = false,
    showStar: Boolean = true,
    image: ImageBitmap? = null,
) {
    val scale = width / BnSizes.coverWidth
    val shape = RoundedCornerShape(topStart = 3.dp * scale, bottomStart = 3.dp * scale, topEnd = 9.dp * scale, bottomEnd = 9.dp * scale)
    val light = image != null || BnColors.isLight(color)
    Box(
        modifier
            .size(width, height)
            .shadow(8.dp * scale, shape)
            .clip(shape)
            .background(if (image != null) Color.White else color),
    ) {
        if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.width(7.dp * scale).fillMaxHeight().background(Color.Black.copy(alpha = 0.2f)))
        if (image == null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp * scale)
                    .width(5.dp * scale)
                    .fillMaxHeight()
                    .background(BnColors.coverBand(color)),
            )
        }
        Box(Modifier.align(Alignment.TopEnd).width(3.dp * scale).fillMaxHeight().background(Color.White.copy(alpha = 0.35f)))
        if (image == null && !label.isNullOrBlank()) {
            Text(
                label,
                style = BnType.caption.copy(fontSize = BnType.caption.fontSize * scale.coerceAtLeast(0.8f)),
                color = if (light) Color(0xFF3A3A3A) else Color(0xFFE6E6E6),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = 18.dp * scale, end = 24.dp * scale, top = 40.dp * scale),
            )
        }
        if (showStar) {
            val starColor = if (light) Color(0xFF6B6B6B) else Color(0xFFF2F2F2)
            val tint = if (favorite) starColor else starColor.copy(alpha = if (light) 0.35f else 0.75f)
            Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp * scale, end = 22.dp * scale)) {
                if (favorite) {
                    Icon(BnIcons.StarFilled, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp * scale))
                } else {
                    BnIcon(BnIcons.Star, tint, size = 15.dp * scale)
                }
            }
        }
    }
}


/** Small square chip used to pick colors. */
@Composable
fun ColorDot(color: Color, selected: Boolean, description: String, onClick: () -> Unit, size: Dp = 22.dp) {
    val c = Bn.colors
    Box(
        Modifier
            .size(size + 8.dp)
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size + 6.dp)
                .then(if (selected) Modifier.border(2.dp, c.text, CircleShape) else Modifier),
        )
        Box(Modifier.size(size).clip(CircleShape).background(color))
    }
}

/** Remembers an interaction source; small helper so screens do not repeat the boilerplate. */
@Composable
fun rememberInteraction() = remember { MutableInteractionSource() }

/** Default content padding of library and settings pages. */
val PagePadding = PaddingValues(horizontal = 36.dp)
