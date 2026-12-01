package me.myraclez.betternotes.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** An open notebook tab. */
data class TabInfo(val id: String, val title: String)

/**
 * The 40 px strip of open notebooks. In the library it is near-black with the home button lit (design: Main);
 * in the editor it takes the dark primary and the active tab joins the toolbar (design: Editor).
 */
@Composable
fun TabStrip(
    tabs: List<TabInfo>,
    activeId: String?,
    onHome: () -> Unit,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Bn.colors
    val inLibrary = activeId == null
    val compact = isCompact()
    Row(
        modifier
            .fillMaxWidth()
            .height(BnSizes.tabBarHeight)
            .background(if (inLibrary) c.bgTabStrip else c.tabBar)
            .padding(horizontal = if (inLibrary) 0.dp else 6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            Modifier
                .width(56.dp)
                .fillMaxHeight()
                .background(if (inLibrary) c.bgSidebar else Color.Transparent)
                .clickable(role = Role.Button, onClick = onHome)
                .semantics { contentDescription = "Library" },
            contentAlignment = Alignment.Center,
        ) {
            BnIcon(BnIcons.Home, if (inLibrary) c.text else c.textSoft, size = 18.dp)
        }
        Row(Modifier.weight(1f).fillMaxHeight().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Bottom) {
            tabs.forEach { tab ->
                val active = tab.id == activeId
                val shape = RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp)
                Row(
                    Modifier
                        .width(if (compact) 150.dp else if (inLibrary) 260.dp else 220.dp)
                        .height(if (inLibrary) BnSizes.tabBarHeight else 36.dp)
                        .then(if (inLibrary) Modifier else Modifier.clip(shape))
                        .background(if (active) c.toolbar else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelect(tab.id) }
                        .semantics { selected = active }
                        .padding(start = if (inLibrary && !compact) 28.dp else 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        tab.title,
                        style = BnType.body,
                        color = when {
                            active -> Color.White
                            inLibrary -> c.textDim
                            else -> Color.White.copy(alpha = 0.75f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button) { onClose(tab.id) }
                            .semantics { contentDescription = "Close ${tab.title}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        BnIcon(BnIcons.Close, if (inLibrary) c.textQuiet else Color.White.copy(alpha = 0.6f), size = 13.dp)
                    }
                }
                if (inLibrary) Spacer(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF1C1C1C)))
            }
        }
    }
}
