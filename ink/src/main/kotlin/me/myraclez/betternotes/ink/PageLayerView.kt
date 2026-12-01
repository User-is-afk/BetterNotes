package me.myraclez.betternotes.ink

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.model.ImageBox
import me.myraclez.betternotes.core.model.PageChange
import me.myraclez.betternotes.core.model.PageContent
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.StrokeRecord
import me.myraclez.betternotes.core.model.TextBox
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Draws the committed page from 256 px tiles rendered on background threads (see `ink/AGENTS.md`).
 *
 * - Frames only composite ready tiles over a plain sheet of paper, so a frame never waits for rendering.
 * - A zoom level is the scale the view settled at. While a pinch runs, the current level is drawn stretched;
 *   when it ends, a new level is started and the old one stays underneath until the new tiles cover the screen.
 * - A change re-renders only the tiles it touches. Until those arrive, new strokes are drawn directly on top
 *   (the overlay), so a finished stroke never disappears for a frame.
 * - The live stroke is never drawn here: it lives on the front buffer of
 *   [androidx.ink.authoring.InProgressStrokesView].
 */
@SuppressLint("ViewConstructor")
internal class PageLayerView(context: Context) : View(context) {
    var page: PageMeta? = null
    var content: PageContent? = null
    var canvasColor: Int = Color.rgb(0x1E, 0x1E, 0x1E)

    /** Current page-to-view transform, owned by [InkCanvasView]. */
    val pageToView = Matrix()

    /** Main thread only: overlay and selection. Workers have their own renderers. */
    private val renderer = CanvasStrokeRenderer.create()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Built meshes, shared with the workers. Keyed by id, checked by identity (moved strokes keep their id). */
    private val inkCache = ConcurrentHashMap<Long, InkEntry>()

    private class InkEntry(val record: StrokeRecord, val stroke: Stroke)

    private class TileLevel(val grid: TileGrid) {
        val tiles = arrayOfNulls<Tile>(grid.count)
        var size = 0

        fun cancelAll() {
            for (tile in tiles) tile?.cancelled = true
        }
    }

    private class OverlayStroke(val record: StrokeRecord, val version: Long)

    private class OverlayText(val box: TextBox, val version: Long)

    private class OverlayImage(val box: ImageBox, val version: Long)

    /** Bumped on every change of what tiles show. Each tile remembers the version it was rendered from. */
    private var version = 0L
    private var current: TileLevel? = null
    private var fallback: TileLevel? = null
    private val overlay = ArrayList<OverlayStroke>()
    private val overlayTexts = ArrayList<OverlayText>()
    private val textPainter = TextPainter()

    /** The text box open in the editor: left out of tiles and overlay, the editor draws it as a text field. */
    private var editingTextId = NO_TEXT
    private var editingTextBounds = Bounds.EMPTY

    /** Decoded pictures; set by the editor. */
    var imageSource: ImageSource? = null

    /** PDF pages under the content (decision 0013); set by the editor. */
    var pdfSource: PdfSource? = null
    private val overlayImages = ArrayList<OverlayImage>()
    private val imagePainter = ImagePainter()

    /** The picture open in the editor, drawn at its draft place on top of the tiles, which leave it out. */
    private var editingImage: ImageBox? = null
    private var editingImageId = NO_TEXT
    private var editingImageBounds = Bounds.EMPTY
    private val pendingDecodes = HashSet<String>()

    // Reused on every frame: nothing below allocates while drawing.
    private val matrixValues = FloatArray(9)
    private var firstCol = 0
    private var lastCol = -1
    private var firstRow = 0
    private var lastRow = -1
    private val tileRect = RectF()
    private val scaledTilePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val paperPaint = Paint().apply { style = Paint.Style.FILL }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
    private val pageRect = RectF()
    private val scratchRect = RectF()
    private val selectionMatrix = Matrix()

    // Selection and overlays.
    var hiddenIds: Set<Long> = emptySet()
        private set
    private var selectedStrokes: List<StrokeRecord> = emptyList()
    private var selectionDx = 0f
    private var selectionDy = 0f
    val lassoPath = Path()
    var lassoVisible = false
    private val selectionBoundsPage = RectF()
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * resources.displayMetrics.density
        pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    }
    var overlayColor: Int
        get() = overlayPaint.color
        set(value) {
            overlayPaint.color = value
        }
    val laser = LaserTrail(resources.displayMetrics.density)

    // --- Ink meshes ------------------------------------------------------------------------------------

    /** Safe from any thread. */
    fun inkStroke(record: StrokeRecord): Stroke {
        val cached = inkCache[record.id]
        if (cached != null && cached.record === record) return cached.stroke
        val stroke = StrokeConversion.toInk(record)
        inkCache[record.id] = InkEntry(record, stroke)
        return stroke
    }

    /** Lets a finished live stroke be reused instead of building its mesh again. */
    fun putInkStroke(record: StrokeRecord, stroke: Stroke) {
        inkCache[record.id] = InkEntry(record, stroke)
    }

    fun clearInkCache() = inkCache.clear()

    // --- Content changes -------------------------------------------------------------------------------

    /**
     * Throws all tiles away (new page, new paper). With `keepPicture` the old tiles stay visible until new
     * ones arrive; only use it when the page is the same one.
     */
    fun invalidateAll(keepPicture: Boolean = false) {
        version++
        overlay.clear()
        overlayTexts.clear()
        overlayImages.clear()
        fallback?.cancelAll()
        fallback = null
        val old = current
        if (keepPicture && old != null) fallback = old else old?.cancelAll()
        current = null
        invalidate()
    }

    /** Called after the editor applied `change` to [content]. */
    fun applyChange(change: PageChange) {
        version++
        if (change.removed.isNotEmpty()) {
            for (stroke in change.removed) inkCache.remove(stroke.id)
            overlay.removeAll { entry -> change.removed.any { it.id == entry.record.id } }
        }
        for (stroke in change.added) overlay.add(OverlayStroke(stroke, version))
        if (change.removedTexts.isNotEmpty()) {
            overlayTexts.removeAll { entry -> change.removedTexts.any { it.id == entry.box.id } }
        }
        for (box in change.addedTexts) overlayTexts.add(OverlayText(box, version))
        if (change.removedImages.isNotEmpty()) {
            overlayImages.removeAll { entry -> change.removedImages.any { it.id == entry.box.id } }
        }
        for (box in change.addedImages) overlayImages.add(OverlayImage(box, version))
        refreshArea(change.bounds())
    }

    /** The view settled at a new scroll or zoom (not during a pinch). */
    fun viewportSettled() {
        val shown = page ?: return
        val scale = viewScale()
        val level = current
        if (level != null && level.grid.levelScale == scale) {
            invalidate()
            return
        }
        if (level != null) {
            // Keep whichever old picture covers more of the new view, so a quick second pinch shows no holes.
            val old = fallback
            if (old == null || visibleReady(level)) {
                old?.cancelAll()
                fallback = level
            } else {
                level.cancelAll()
            }
        }
        current = if (scale > 0f) TileLevel(TileGrid(scale, shown.width, shown.height)) else null
        invalidate()
    }

    /** Re-renders the visible tiles touching `area` (page units) and drops the hidden ones. */
    private fun refreshArea(area: Bounds) {
        fallback?.cancelAll()
        fallback = null
        val level = current
        val shown = page
        if (level == null || shown == null || area.isEmpty) {
            invalidate()
            return
        }
        val grid = level.grid
        val s = grid.levelScale
        val c0 = grid.firstCol(area.left * s - EDGE_PX)
        val c1 = grid.lastCol(area.right * s + EDGE_PX)
        val r0 = grid.firstRow(area.top * s - EDGE_PX)
        val r1 = grid.lastRow(area.bottom * s + EDGE_PX)
        refreshMatrixValues()
        computeRange(grid, margin = 1)
        var batch: ArrayList<Tile>? = null
        for (row in r0..r1) {
            for (col in c0..c1) {
                val index = grid.index(col, row)
                val tile = level.tiles[index] ?: continue
                if (col in firstCol..lastCol && row in firstRow..lastRow) {
                    (batch ?: ArrayList<Tile>().also { batch = it }).add(tile)
                } else {
                    tile.cancelled = true
                    level.tiles[index] = null
                    level.size--
                }
            }
        }
        batch?.let { submit(level, shown, it) }
        invalidate()
    }

    /** Hides `box` from the tiles while the editor shows it as a text field; null shows it again. */
    fun setEditingText(box: TextBox?) {
        val id = box?.id ?: NO_TEXT
        if (id == editingTextId) return
        val area = editingTextBounds.union(box?.bounds ?: Bounds.EMPTY)
        val previous = editingTextId
        editingTextId = id
        editingTextBounds = box?.bounds ?: Bounds.EMPTY
        version++
        // A box just saved was left out of tiles so far; keep its overlay until tiles of this version show it.
        for (i in overlayTexts.indices) {
            val entry = overlayTexts[i]
            if (entry.box.id == previous) overlayTexts[i] = OverlayText(entry.box, version)
        }
        refreshArea(area)
    }

    /**
     * Shows `box` (the draft of the picture being moved or resized) above the tiles, which leave the saved
     * picture with that id out. Null ends editing.
     */
    fun setEditingImage(box: ImageBox?) {
        val id = box?.id ?: NO_TEXT
        editingImage = box
        if (id != editingImageId) {
            val area = editingImageBounds.union(box?.bounds ?: Bounds.EMPTY)
            val previous = editingImageId
            editingImageId = id
            editingImageBounds = box?.bounds ?: Bounds.EMPTY
            version++
            for (i in overlayImages.indices) {
                val entry = overlayImages[i]
                if (entry.box.id == previous) overlayImages[i] = OverlayImage(entry.box, version)
            }
            refreshArea(area)
        } else {
            invalidate()
        }
    }

    // --- Selection -------------------------------------------------------------------------------------

    fun setSelection(strokes: List<StrokeRecord>) {
        val before = if (selectionBoundsPage.isEmpty) {
            Bounds.EMPTY
        } else {
            Bounds(selectionBoundsPage.left, selectionBoundsPage.top, selectionBoundsPage.right, selectionBoundsPage.bottom)
        }
        val previous = hiddenIds
        selectedStrokes = strokes
        hiddenIds = strokes.mapTo(HashSet()) { it.id }
        selectionDx = 0f
        selectionDy = 0f
        val after = Bounds.ofAll(strokes)
        if (after.isEmpty) selectionBoundsPage.setEmpty() else selectionBoundsPage.set(after.left, after.top, after.right, after.bottom)
        if (previous != hiddenIds) {
            version++
            refreshArea(before.union(after))
        } else {
            invalidate()
        }
    }

    fun setSelectionOffset(dx: Float, dy: Float) {
        selectionDx = dx
        selectionDy = dy
        invalidate()
    }

    /** Selection bounds in view coordinates, including the current drag offset; empty without a selection. */
    fun selectionBoundsInView(out: RectF): RectF {
        if (selectionBoundsPage.isEmpty) {
            out.setEmpty()
            return out
        }
        out.set(selectionBoundsPage)
        out.offset(selectionDx, selectionDy)
        pageToView.mapRect(out)
        return out
    }

    fun pageBoundsInView(out: RectF): RectF {
        val p = page ?: return out.apply { setEmpty() }
        out.set(0f, 0f, p.width, p.height)
        pageToView.mapRect(out)
        return out
    }

    // --- Drawing ---------------------------------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(canvasColor)
        val shown = page ?: return
        val scale = viewScale()
        if (scale <= 0f) return
        pageRect.set(0f, 0f, shown.width, shown.height)
        pageToView.mapRect(pageRect)
        drawPageShadow(canvas)
        paperPaint.color = shown.paperColor
        canvas.drawRect(pageRect, paperPaint)

        val level = current ?: TileLevel(TileGrid(scale, shown.width, shown.height)).also { current = it }
        if (level.grid.levelScale == scale) requestVisible(level, shown)
        canvas.save()
        canvas.clipRect(pageRect)
        fallback?.let { drawLevel(canvas, it, scale) }
        drawLevel(canvas, level, scale)
        canvas.restore()

        drawOverlay(canvas)
        drawSelection(canvas)
        if (lassoVisible) canvas.drawPath(lassoPath, overlayPaint)
        laser.draw(canvas)
        if (laser.isActive) postInvalidateOnAnimation()
    }

    private fun drawLevel(canvas: Canvas, level: TileLevel, scale: Float) {
        val grid = level.grid
        computeRange(grid, margin = 0)
        val k = scale / grid.levelScale
        val ox = matrixValues[Matrix.MTRANS_X]
        val oy = matrixValues[Matrix.MTRANS_Y]
        val size = TileGrid.SIZE
        if (k == 1f) {
            // Whole pixels: tiles are blitted 1:1 without filtering, so ink stays sharp.
            val bx = ox.roundToInt()
            val by = oy.roundToInt()
            for (row in firstRow..lastRow) {
                for (col in firstCol..lastCol) {
                    val bitmap = level.tiles[grid.index(col, row)]?.bitmap ?: continue
                    canvas.drawBitmap(bitmap, (col * size + bx).toFloat(), (row * size + by).toFloat(), null)
                }
            }
        } else {
            val step = size * k
            for (row in firstRow..lastRow) {
                for (col in firstCol..lastCol) {
                    val bitmap = level.tiles[grid.index(col, row)]?.bitmap ?: continue
                    tileRect.set(col * step + ox, row * step + oy, (col + 1) * step + ox, (row + 1) * step + oy)
                    canvas.drawBitmap(bitmap, null, tileRect, scaledTilePaint)
                }
            }
        }
    }

    private fun drawOverlay(canvas: Canvas) {
        val draft = editingImage
        if (overlay.isEmpty() && overlayTexts.isEmpty() && overlayImages.isEmpty() && draft == null) return
        val checkHidden = hiddenIds.isNotEmpty()
        val scale = matrixValues[Matrix.MSCALE_X]
        canvas.save()
        canvas.clipRect(pageRect)
        canvas.concat(pageToView)
        for (i in overlayImages.indices) {
            val box = overlayImages[i].box
            if (box.id != editingImageId) drawImageNow(canvas, box, scale)
        }
        if (draft != null) drawImageNow(canvas, draft, scale)
        for (i in overlay.indices) {
            val record = overlay[i].record
            if (checkHidden && record.id in hiddenIds) continue
            renderer.draw(canvas, inkStroke(record), pageToView)
        }
        for (i in overlayTexts.indices) {
            val box = overlayTexts[i].box
            if (box.id != editingTextId) textPainter.draw(canvas, box)
        }
        canvas.restore()
    }

    /** Main thread: draws a decoded size if one is cached, otherwise a placeholder and decodes in the background. */
    private fun drawImageNow(canvas: Canvas, box: ImageBox, scale: Float) {
        val source = imageSource
        imagePainter.draw(canvas, box, source, scale, blocking = false)
        if (source == null) return
        val widthPx = (box.width * scale).toInt().coerceAtLeast(1)
        if (source.cached(box.asset, widthPx) != null || !pendingDecodes.add(box.asset)) return
        TileWorkers.executor.execute {
            try {
                source.bitmap(box.asset, widthPx)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Picture ${box.asset} failed to decode", e)
            }
            mainHandler.post {
                pendingDecodes.remove(box.asset)
                invalidate()
            }
        }
    }

    private fun drawSelection(canvas: Canvas) {
        if (selectedStrokes.isEmpty()) return
        canvas.save()
        canvas.concat(pageToView)
        canvas.translate(selectionDx, selectionDy)
        selectionMatrix.set(pageToView)
        selectionMatrix.preTranslate(selectionDx, selectionDy)
        for (stroke in selectedStrokes) renderer.draw(canvas, inkStroke(stroke), selectionMatrix)
        canvas.restore()
        selectionBoundsInView(scratchRect)
        scratchRect.inset(-6f, -6f)
        canvas.drawRect(scratchRect, overlayPaint)
    }

    private fun drawPageShadow(canvas: Canvas) {
        val d = resources.displayMetrics.density
        canvas.drawRect(pageRect.left + 1 * d, pageRect.top + 2 * d, pageRect.right + 1 * d, pageRect.bottom + 3 * d, shadowPaint)
    }

    // --- Tiles -----------------------------------------------------------------------------------------

    private fun viewScale(): Float {
        refreshMatrixValues()
        return matrixValues[Matrix.MSCALE_X]
    }

    private fun refreshMatrixValues() = pageToView.getValues(matrixValues)

    /** Sets [firstCol]..[lastCol] × [firstRow]..[lastRow] to the tiles of `grid` on screen, plus `margin`. */
    private fun computeRange(grid: TileGrid, margin: Int) {
        val k = grid.levelScale / matrixValues[Matrix.MSCALE_X]
        val ox = matrixValues[Matrix.MTRANS_X]
        val oy = matrixValues[Matrix.MTRANS_Y]
        firstCol = (grid.firstCol(-ox * k) - margin).coerceAtLeast(0)
        lastCol = (grid.lastCol((width - ox) * k) + margin).coerceAtMost(grid.cols - 1)
        firstRow = (grid.firstRow(-oy * k) - margin).coerceAtLeast(0)
        lastRow = (grid.lastRow((height - oy) * k) + margin).coerceAtMost(grid.rows - 1)
    }

    private fun visibleReady(level: TileLevel): Boolean {
        refreshMatrixValues()
        computeRange(level.grid, margin = 0)
        for (row in firstRow..lastRow) {
            for (col in firstCol..lastCol) {
                if (level.tiles[level.grid.index(col, row)]?.bitmap == null) return false
            }
        }
        return true
    }

    /** Asks for every visible tile not asked for yet. Runs each frame but only allocates for new tiles. */
    private fun requestVisible(level: TileLevel, shown: PageMeta) {
        val grid = level.grid
        computeRange(grid, margin = 0)
        var batch: ArrayList<Tile>? = null
        for (row in firstRow..lastRow) {
            for (col in firstCol..lastCol) {
                val index = grid.index(col, row)
                val tile = level.tiles[index] ?: Tile(col, row).also {
                    level.tiles[index] = it
                    level.size++
                }
                if (tile.requestedVersion < 0) (batch ?: ArrayList<Tile>().also { batch = it }).add(tile)
            }
        }
        val newTiles = batch ?: return
        evictIfNeeded(level)
        submit(level, shown, newTiles)
    }

    /** Drops tiles far from the screen once the level holds more than about two screens of them. */
    private fun evictIfNeeded(level: TileLevel) {
        val perScreen = (ceil(width / TileGrid.SIZE.toFloat()).toInt() + 2) * (ceil(height / TileGrid.SIZE.toFloat()).toInt() + 2)
        if (level.size <= perScreen * 2) return
        val grid = level.grid
        computeRange(grid, margin = 1)
        for (row in 0 until grid.rows) {
            for (col in 0 until grid.cols) {
                if (col in firstCol..lastCol && row in firstRow..lastRow) continue
                val index = grid.index(col, row)
                val tile = level.tiles[index] ?: continue
                tile.cancelled = true
                level.tiles[index] = null
                level.size--
            }
        }
    }

    private fun submit(level: TileLevel, shown: PageMeta, tiles: List<Tile>) {
        val hidden = hiddenIds
        val all = content?.strokes ?: emptyList()
        val snapshot = if (hidden.isEmpty()) ArrayList(all) else all.filterNot { it.id in hidden }
        val editing = editingTextId
        val texts = content?.texts?.filter { it.id != editing } ?: emptyList()
        val editingPicture = editingImageId
        val images = content?.images?.filter { it.id != editingPicture } ?: emptyList()
        val jobVersion = version
        for (tile in tiles) {
            tile.requestedVersion = jobVersion
            val job = TileJob(tile, level.grid, shown, snapshot, texts, images, imageSource, pdfSource, jobVersion)
            TileWorkers.executor.execute { render(level, job) }
        }
    }

    /** Worker thread. */
    private fun render(level: TileLevel, job: TileJob) {
        if (job.tile.cancelled) return
        val bitmap = try {
            TileWorkers.renderer.get().render(job, ::inkStroke)
        } catch (e: RuntimeException) {
            // A stroke the renderer rejects must not take the app down; the tile shows plain paper instead.
            Log.w(TAG, "Tile ${job.tile.col},${job.tile.row} failed to render", e)
            return
        }
        mainHandler.post { install(level, job, bitmap) }
    }

    private fun install(level: TileLevel, job: TileJob, bitmap: Bitmap) {
        val tile = job.tile
        if (tile.cancelled || (level !== current && level !== fallback) || job.version < tile.renderedVersion) return
        tile.bitmap = bitmap
        tile.renderedVersion = job.version
        if (level === current) {
            pruneOverlay(level)
            if (fallback != null && visibleReady(level)) {
                fallback?.cancelAll()
                fallback = null
            }
        }
        invalidate()
    }

    /** Overlay items leave once every tile under them shows their version. */
    private fun pruneOverlay(level: TileLevel) {
        if (overlay.isNotEmpty()) overlay.removeAll { covered(level, it.record.bounds, it.version) }
        if (overlayTexts.isNotEmpty()) overlayTexts.removeAll { covered(level, it.box.bounds, it.version) }
        if (overlayImages.isNotEmpty()) overlayImages.removeAll { covered(level, it.box.bounds, it.version) }
    }

    private fun covered(level: TileLevel, b: Bounds, itemVersion: Long): Boolean {
        val grid = level.grid
        val s = grid.levelScale
        val c1 = grid.lastCol(b.right * s + EDGE_PX)
        val r1 = grid.lastRow(b.bottom * s + EDGE_PX)
        for (row in grid.firstRow(b.top * s - EDGE_PX)..r1) {
            for (col in grid.firstCol(b.left * s - EDGE_PX)..c1) {
                val tile = level.tiles[grid.index(col, row)] ?: continue
                if (tile.renderedVersion < itemVersion) return false
            }
        }
        return true
    }

    private companion object {
        const val TAG = "PageLayerView"
        const val NO_TEXT = -1L

        /** Antialiasing reaches a pixel past a stroke's bounds. */
        const val EDGE_PX = 2f
    }
}
