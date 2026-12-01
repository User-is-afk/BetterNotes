package me.myraclez.betternotes.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.storage.SearchSource
import me.myraclez.betternotes.design.Bn

@Composable
internal fun searchHighlightBounds(controller: EditorController, request: NotebookSearchHighlight?): List<Bounds> {
    if (request == null || !controller.pageLoaded || request.pageId != controller.displayedPageId) return emptyList()
    val revision = if (SearchSource.TEXT in request.sources) controller.searchTextVersion else 0
    val answer by produceState<HighlightBounds?>(null, controller, request, revision) {
        value = HighlightBounds(request, revision, controller.searchHighlights(request))
    }
    return answer?.takeIf { it.request == request && it.revision == revision }?.bounds.orEmpty()
}

@Composable
fun SearchHighlightOverlay(rectangles: List<Bounds>, origin: () -> Offset, scale: () -> Float) {
    val color = Bn.colors.searchHighlight
    Canvas(Modifier.fillMaxSize()) {
        val pageOrigin = origin()
        val zoom = scale()
        clipRect {
            for (rect in rectangles) {
                drawRect(color, pageOrigin + Offset(rect.left * zoom, rect.top * zoom), Size(rect.width * zoom, rect.height * zoom))
            }
        }
    }
}

private data class HighlightBounds(val request: NotebookSearchHighlight, val revision: Int, val bounds: List<Bounds>)
