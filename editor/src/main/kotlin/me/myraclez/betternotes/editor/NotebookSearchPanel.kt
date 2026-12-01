package me.myraclez.betternotes.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PageId
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.core.storage.SearchHit
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnIcon
import me.myraclez.betternotes.design.BnIcons
import me.myraclez.betternotes.design.BnSizes
import me.myraclez.betternotes.design.BnTextField
import me.myraclez.betternotes.design.BnType
import me.myraclez.betternotes.design.SubButton
import me.myraclez.betternotes.design.isCompact
import me.myraclez.betternotes.design.markedText

@Composable
fun NotebookSearchPanel(
    repository: NotebookRepository,
    notebook: NotebookMeta,
    currentPage: PageId?,
    onOpenPage: (PageId) -> Unit,
    onHighlightsChanged: (NotebookSearchHighlight?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val requested = query.trim()
    val answer by produceState<NotebookSearchAnswer?>(null, repository, notebook.id, requested) {
        if (requested.isEmpty()) {
            value = null
        } else {
            delay(SEARCH_DEBOUNCE_MILLIS)
            repository.observeNotebookSearch(notebook.notebookId, requested).collect {
                value = NotebookSearchAnswer(requested, it)
            }
        }
    }
    val current = answer?.takeIf { it.query == requested }
    val results = remember(notebook.pages, current) { notebookSearchResults(notebook.pages, current?.hits.orEmpty()) }
    val selectedIndex = results.indexOfFirst { it.pageId == currentPage }
    val highlights = remember(results, selectedIndex, requested) {
        results.getOrNull(selectedIndex)?.let { result ->
            NotebookSearchHighlight(result.pageId, requested, result.hits.mapTo(linkedSetOf()) { it.source })
        }
    }
    LaunchedEffect(highlights) { onHighlightsChanged(highlights) }

    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        field.requestFocus()
        keyboard?.show()
    }

    val colors = Bn.colors
    val compact = isCompact()
    val panel = if (compact) Modifier.fillMaxWidth().heightIn(max = BnSizes.notebookSearchPhoneHeight)
        else Modifier.width(BnSizes.notebookSearchWidth).fillMaxHeight()
    Column(
        modifier.then(panel).background(colors.bgSidebar).padding(BnSizes.searchSpacing),
        verticalArrangement = Arrangement.spacedBy(BnSizes.searchSpacing),
    ) {
        val hint = stringResource(R.string.notebook_search)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BnSizes.searchSpacing)) {
            BnTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f).focusRequester(field).semantics { contentDescription = hint },
                placeholder = hint,
                onDone = { keyboard?.hide() },
            )
            SubButton(onClick = {
                keyboard?.hide()
                onClose()
            }, description = stringResource(R.string.notebook_search_close)) {
                BnIcon(BnIcons.Close, colors.textSoft)
            }
        }
        if (current != null && results.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(BnSizes.searchSpacing), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.notebook_search_empty), style = BnType.row, color = colors.textMuted)
            }
        }
        if (results.isNotEmpty()) {
            val openPage: (PageId) -> Unit = { page ->
                keyboard?.hide()
                onOpenPage(page)
            }
            val pageIndex = notebook.pages.indexOfFirst { it.pageId == currentPage }
            val previous = adjacentSearchResult(results, pageIndex, forward = false)
            val next = adjacentSearchResult(results, pageIndex, forward = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val status = if (selectedIndex >= 0) {
                    stringResource(R.string.notebook_search_position, selectedIndex + 1, results.size)
                } else {
                    pluralStringResource(R.plurals.notebook_search_matches, results.size, results.size)
                }
                Text(status, Modifier.weight(1f), style = BnType.label, color = colors.textMuted)
                SubButton(
                    onClick = { previous?.let(openPage) },
                    description = stringResource(R.string.notebook_search_previous),
                    enabled = previous != currentPage,
                ) { BnIcon(BnIcons.ChevronLeft, if (previous == currentPage) colors.textDisabled else colors.textSoft) }
                SubButton(
                    onClick = { next?.let(openPage) },
                    description = stringResource(R.string.notebook_search_next),
                    enabled = next != currentPage,
                ) { BnIcon(BnIcons.ChevronRight, if (next == currentPage) colors.textDisabled else colors.textSoft) }
            }
            val list = rememberLazyListState()
            LaunchedEffect(selectedIndex) {
                if (selectedIndex >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex }) list.scrollToItem(selectedIndex)
            }
            LazyColumn(Modifier.weight(1f, fill = !compact), state = list, verticalArrangement = Arrangement.spacedBy(BnSizes.searchSpacing)) {
                items(results, key = { it.pageId.value }) { result ->
                    NotebookSearchRow(result, result.pageId == currentPage) { openPage(result.pageId) }
                }
            }
        }
    }
}

@Composable
private fun NotebookSearchRow(result: NotebookSearchResult, selectedPage: Boolean, onClick: () -> Unit) {
    val colors = Bn.colors
    val snippet = result.hits.first().snippet
    val marked = remember(snippet, colors.link) { markedText(snippet, SearchHit.HIT_START, SearchHit.HIT_END, colors.link) }
    val shape = RoundedCornerShape(BnSizes.groupRadius)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(colors.bgGroup)
            .then(if (selectedPage) Modifier.border(BnSizes.searchDividerHeight, colors.link, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick).semantics { selected = selectedPage }
            .padding(BnSizes.searchSpacing),
    ) {
        Text(stringResource(R.string.notebook_search_page, result.index + 1), style = BnType.label, color = colors.textMuted)
        Text(marked, style = BnType.body, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private data class NotebookSearchAnswer(val query: String, val hits: List<SearchHit>)

private const val SEARCH_DEBOUNCE_MILLIS = 50L
