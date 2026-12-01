package me.myraclez.betternotes.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.myraclez.betternotes.core.model.AppSettings
import me.myraclez.betternotes.core.model.EraserMode
import me.myraclez.betternotes.core.model.PaperColors
import me.myraclez.betternotes.core.model.PaperSize
import me.myraclez.betternotes.core.model.PaperTemplate
import me.myraclez.betternotes.core.model.ThemeColors
import me.myraclez.betternotes.core.storage.SettingsRepository
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnIcon
import me.myraclez.betternotes.design.BnIcons
import me.myraclez.betternotes.design.BnSizes
import me.myraclez.betternotes.design.BnSwitch
import me.myraclez.betternotes.design.BnType
import me.myraclez.betternotes.design.ColorDot
import me.myraclez.betternotes.design.Segmented
import me.myraclez.betternotes.design.SettingsGroup
import me.myraclez.betternotes.design.SettingsRow
import me.myraclez.betternotes.design.isCompact

enum class SettingsPage(val title: String) {
    APPEARANCE("Appearance"),
    WRITING("Writing & Pages"),
    BACKUP("Backup"),
    INTEGRATIONS("ChatGPT & Browser"),
    SHORTCUTS("Keyboard & Gestures"),
    ABOUT("About"),
}

/** Settings (designs: SettingsAppearance, SettingsWriting, SettingsBackup, SettingsIntegrations, SettingsShortcuts). */
@Composable
fun SettingsScreen(settingsRepository: SettingsRepository, settings: AppSettings, versionName: String, onBack: () -> Unit) {
    val colors = Bn.colors
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(SettingsPage.APPEARANCE) }
    val update: ((AppSettings) -> AppSettings) -> Unit = { change -> scope.launch { settingsRepository.update(change) } }

    if (isCompact()) {
        CompactSettings(settings, versionName, update, onBack)
        return
    }
    Row(Modifier.fillMaxSize().background(colors.bgLibrary)) {
        Column(
            Modifier
                .width(260.dp)
                .fillMaxHeight()
                .background(colors.bgSidebar)
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BackLink("Library", onBack)
            Text("Settings", style = BnType.sidebarTitle, color = colors.text, modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 20.dp))
            SettingsPage.entries.forEach { entry ->
                NavRow(iconFor(entry), entry.title, entry == page) { page = entry }
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 48.dp, vertical = 40.dp),
        ) {
            Column(Modifier.widthIn(max = 720.dp)) {
                Text(page.title, style = BnType.settingsTitle, color = colors.text, modifier = Modifier.padding(bottom = 28.dp))
                PageContent(page, settings, versionName, update)
            }
        }
    }
}

private fun iconFor(page: SettingsPage): ImageVector = when (page) {
    SettingsPage.APPEARANCE -> BnIcons.Palette
    SettingsPage.WRITING -> BnIcons.Pen
    SettingsPage.BACKUP -> BnIcons.Cloud
    SettingsPage.INTEGRATIONS -> BnIcons.Globe
    SettingsPage.SHORTCUTS -> BnIcons.Keyboard
    SettingsPage.ABOUT -> BnIcons.Info
}

@Composable
private fun NavRow(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val colors = Bn.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) colors.navActive else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BnIcon(icon, if (active) Color.White else colors.textSoft)
        Text(label, style = BnType.row, color = if (active) Color.White else colors.textSoft)
    }
}

@Composable
private fun Gap() = Spacer(Modifier.height(28.dp))

@Composable
private fun AppearancePage(settings: AppSettings, update: ((AppSettings) -> AppSettings) -> Unit) {
    SettingsGroup(title = "Colors") {
        SettingsRow("Primary color", subtitle = "Toolbar, tabs, buttons and selection", first = true) {}
        ColorChoices(ThemeColors.primaryChoices, settings.primaryColor) { color -> update { it.copy(primaryColor = color) } }
        SettingsRow("Accent color", subtitle = "Used rarely: notes that are not backed up yet") {}
        ColorChoices(ThemeColors.accentChoices, settings.accentColor) { color -> update { it.copy(accentColor = color) } }
    }
    Gap()
    SettingsGroup(title = "Start") {
        SettingsRow("Start animation", subtitle = "Plays for about 0.8 s on a cold start only", first = true) {
            BnSwitch(settings.startAnimation, { on -> update { it.copy(startAnimation = on) } }, "Start animation")
        }
    }
}

@Composable
private fun ColumnScope.ColorChoices(choices: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        choices.forEach { argb ->
            ColorDot(Color(argb), argb == selected, "Color", { onSelect(argb) }, size = 26.dp)
        }
    }
}

@Composable
private fun WritingPage(settings: AppSettings, update: ((AppSettings) -> AppSettings) -> Unit) {
    SettingsGroup(title = "Stylus and touch") {
        SettingsRow("Draw with finger", subtitle = "Turned off automatically once a stylus is used, so your palm cannot draw", first = true) {
            BnSwitch(settings.fingerDraws, { on -> update { it.copy(fingerDraws = on) } }, "Draw with finger")
        }
        SettingsRow("Stylus button erases", subtitle = "Hold the side button to erase") {
            BnSwitch(settings.stylusButtonErases, { on -> update { it.copy(stylusButtonErases = on) } }, "Stylus button erases")
        }
    }
    Gap()
    SettingsGroup(title = "Eraser") {
        SettingsRow("Eraser", first = true, wide = true) {
            Segmented(EraserMode.entries, settings.eraserMode, label = { if (it == EraserMode.STROKE) "Whole stroke" else "Precise" }, onSelect = { mode ->
                update { it.copy(eraserMode = mode) }
            })
        }
        SettingsRow("Erase highlighter only") {
            BnSwitch(settings.eraseHighlighterOnly, { on -> update { it.copy(eraseHighlighterOnly = on) } }, "Erase highlighter only")
        }
    }
    Gap()
    SettingsGroup(title = "New notebooks") {
        SettingsRow("Paper", first = true, wide = true) {
            Segmented(PaperTemplate.entries, settings.defaultTemplate, label = { it.name.lowercase().replaceFirstChar(Char::uppercase) }, onSelect = { t ->
                update { it.copy(defaultTemplate = t) }
            })
        }
        SettingsRow("Paper color", wide = true) {
            Segmented(PaperColors.all, settings.defaultPaperColor, label = {
                when (it) {
                    PaperColors.CREAM -> "Cream"
                    PaperColors.WHITE -> "White"
                    else -> "Dark"
                }
            }, onSelect = { c -> update { it.copy(defaultPaperColor = c) } })
        }
        SettingsRow("Size", wide = true) {
            Segmented(PaperSize.entries, settings.paperSize, label = { it.label }, onSelect = { s -> update { it.copy(defaultPaperSize = s.name) } })
        }
    }
}

@Composable
private fun BackupPage() {
    SettingsGroup(title = "Status") {
        SettingsRow(
            "Everything is saved on this tablet",
            subtitle = "Each stroke is written to storage within a second. No account and no server.",
            first = true,
        ) {}
    }
    Gap()
    SettingsGroup(title = "Cloud and SD card backups") {
        SettingsRow(
            "Coming in milestone M3",
            subtitle = "Encrypted snapshots to Google Drive or a folder you pick. Backups never sync back on their own.",
            first = true,
        ) {}
    }
}

@Composable
private fun IntegrationsPage() {
    SettingsGroup(title = "ChatGPT panel") {
        SettingsRow(
            "Coming in milestone M4",
            subtitle = "Opens with Ctrl+Alt+Right Shift and uses your own OpenAI account. Nothing is sent until you press Send.",
            first = true,
        ) {}
    }
    Gap()
    SettingsGroup(title = "Browser") {
        SettingsRow("Coming in milestone M4", subtitle = "Opens next to your notes with Ctrl+B.", first = true) {}
    }
}

@Composable
private fun ShortcutsPage() {
    val shortcuts = listOf(
        "Undo" to "Ctrl+Z",
        "Redo" to "Ctrl+Shift+Z or Ctrl+Y",
        "Copy selection" to "Ctrl+C",
        "Cut selection" to "Ctrl+X",
        "Paste" to "Ctrl+V",
        "Duplicate selection" to "Ctrl+D",
        "Delete selection" to "Delete",
        "Zoom and scroll" to "Two fingers",
        "Next or previous page" to "Two-finger swipe left or right",
        "Erase with the stylus" to "Hold the side button",
    )
    SettingsGroup(title = "Shortcuts and gestures") {
        shortcuts.forEachIndexed { index, (action, keys) ->
            SettingsRow(action, first = index == 0) { Text(keys, style = BnType.label, color = Bn.colors.textMuted) }
        }
    }
}

@Composable
private fun AboutPage(versionName: String) {
    SettingsGroup {
        SettingsRow("BetterNotes", subtitle = "Version $versionName", first = true) {}
        SettingsRow("Privacy", subtitle = "Local-first. No account, no analytics, no telemetry. Your notes never leave this tablet unless you export or back them up.") {}
    }
    Spacer(Modifier.height(BnSizes.settingsRowHeight))
    Box(Modifier.fillMaxWidth())
}

@Composable
private fun PageContent(page: SettingsPage, settings: AppSettings, versionName: String, update: ((AppSettings) -> AppSettings) -> Unit) {
    when (page) {
        SettingsPage.APPEARANCE -> AppearancePage(settings, update)
        SettingsPage.WRITING -> WritingPage(settings, update)
        SettingsPage.BACKUP -> BackupPage()
        SettingsPage.INTEGRATIONS -> IntegrationsPage()
        SettingsPage.SHORTCUTS -> ShortcutsPage()
        SettingsPage.ABOUT -> AboutPage(versionName)
    }
}

@Composable
private fun BackLink(label: String, onClick: () -> Unit) {
    val colors = Bn.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BnIcon(BnIcons.ChevronLeft, colors.link, size = 16.dp)
        Text(label, style = BnType.row, color = colors.link)
    }
}

/** Phones: the section list first, then one page with a back link (docs/decisions/0004). */
@Composable
private fun CompactSettings(settings: AppSettings, versionName: String, update: ((AppSettings) -> AppSettings) -> Unit, onBack: () -> Unit) {
    val colors = Bn.colors
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = null }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.bgLibrary)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        val current = page
        if (current == null) {
            BackLink("Library", onBack)
            Text("Settings", style = BnType.settingsTitle, color = colors.text, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 20.dp))
            SettingsPage.entries.forEach { entry -> NavRow(iconFor(entry), entry.title, active = false) { page = entry } }
        } else {
            BackLink("Settings") { page = null }
            Text(current.title, style = BnType.settingsTitle, color = colors.text, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 20.dp))
            PageContent(current, settings, versionName, update)
        }
    }
}
