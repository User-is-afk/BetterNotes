package me.myraclez.betternotes.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import me.myraclez.betternotes.core.model.NotebookId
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
import me.myraclez.betternotes.design.markedText

@Composable
internal fun LibrarySearch(
    repository: NotebookRepository,
    notebooks: List<NotebookMeta>,
    onClose: () -> Unit,
    onOpenNotebook: (NotebookId) -> Unit,
    onOpenPage: (NotebookId, PageId) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val requested = query.trim()
    val answer by produceState<SearchAnswer?>(null, repository, requested) {
        if (requested.isEmpty()) {
            value = null
        } else {
            // Coalesce fast keystrokes and let the repository run the query off the UI thread.
            delay(SEARCH_DEBOUNCE_MILLIS)
            value = SearchAnswer(requested, repository.search(requested))
        }
    }
    val current = answer?.takeIf { it.query == requested }
    val groups = remember(notebooks, current) { groupSearchHits(notebooks, current?.hits.orEmpty()) }
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val hint = stringResource(R.string.library_search_hint)

    LaunchedEffect(Unit) {
        field.requestFocus()
        keyboard?.show()
    }

    Row(
        Modifier.fillMaxWidth().height(BnSizes.libraryHeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BnSizes.searchSpacing),
    ) {
        IconAction(BnIcons.ChevronLeft, stringResource(R.string.library_search_close)) {
            keyboard?.hide()
            onClose()
        }
        BnTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.weight(1f).focusRequester(field).semantics { contentDescription = hint },
            placeholder = hint,
            onDone = { keyboard?.hide() },
        )
        if (query.isNotEmpty()) {
            IconAction(BnIcons.Close, stringResource(R.string.library_search_clear)) {
                query = ""
                field.requestFocus()
                keyboard?.show()
            }
        }
    }

    if (current != null && groups.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(BnSizes.searchGroupSpacing), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.library_search_empty), style = BnType.row, color = Bn.colors.textMuted)
        }
    } else if (groups.isNotEmpty()) {
        SearchResults(
            groups = groups,
            onOpenNotebook = { id ->
                keyboard?.hide()
                onOpenNotebook(id)
            },
            onOpenPage = { id, page ->
                keyboard?.hide()
                onOpenPage(id, page)
            },
        )
    }
}

@Composable
private fun SearchResults(
    groups: List<LibrarySearchGroup>,
    onOpenNotebook: (NotebookId) -> Unit,
    onOpenPage: (NotebookId, PageId) -> Unit,
) {
    val colors = Bn.colors
    val radius = BnSizes.groupRadius
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = BnSizes.searchGroupSpacing),
    ) {
        groups.forEachIndexed { index, group ->
            item(key = "notebook:${group.id.value}") {
                Row(
                    Modifier.fillMaxWidth()
                        .then(if (index == 0) Modifier else Modifier.padding(top = BnSizes.searchGroupSpacing))
                        .clip(if (group.pages.isEmpty()) RoundedCornerShape(radius) else RoundedCornerShape(topStart = radius, topEnd = radius))
                        .background(colors.bgGroup)
                        .clickable(role = Role.Button) { onOpenNotebook(group.id) }
                        .heightIn(min = BnSizes.searchRowHeight)
                        .padding(horizontal = BnSizes.searchPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BnSizes.searchSpacing),
                ) {
                    BnIcon(BnIcons.Notebook, colors.textMuted)
                    Text(group.title, Modifier.weight(1f), style = BnType.groupTitle, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BnIcon(BnIcons.ChevronRight, colors.textMuted)
                }
            }
            // Keep individual hits lazy so one large notebook cannot compose the entire list at once.
            itemsIndexed(group.pages, key = { _, page -> "page:${group.id.value}:${page.id.value}" }) { pageIndex, page ->
                SearchPageRow(page, last = pageIndex == group.pages.lastIndex) { onOpenPage(group.id, page.id) }
            }
        }
    }
}

@Composable
private fun SearchPageRow(page: LibrarySearchPage, last: Boolean, onOpen: () -> Unit) {
    val colors = Bn.colors
    val radius = BnSizes.groupRadius
    val snippet = remember(page.snippet, colors.link) {
        markedText(page.snippet, SearchHit.HIT_START, SearchHit.HIT_END, colors.link)
    }
    Column(
        Modifier.fillMaxWidth()
            .then(if (last) Modifier.clip(RoundedCornerShape(bottomStart = radius, bottomEnd = radius)) else Modifier)
            .background(colors.bgGroup),
    ) {
        Box(Modifier.fillMaxWidth().height(BnSizes.searchDividerHeight).background(colors.divider))
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = BnSizes.searchRowHeight).padding(horizontal = BnSizes.searchPadding, vertical = BnSizes.searchSpacing),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BnSizes.searchPadding),
        ) {
            Text(
                stringResource(R.string.library_search_page, page.number),
                style = BnType.label,
                color = colors.textMuted,
            )
            Text(snippet, Modifier.weight(1f), style = BnType.body, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            BnIcon(BnIcons.ChevronRight, colors.textMuted)
        }
    }
}

private data class SearchAnswer(val query: String, val hits: List<SearchHit>)

private const val SEARCH_DEBOUNCE_MILLIS = 50L
