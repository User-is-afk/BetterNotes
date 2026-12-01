package me.myraclez.betternotes.ink

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.ink.authoring.InProgressStrokeId
import androidx.ink.authoring.InProgressStrokesFinishedListener
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.strokes.Stroke
import androidx.input.motionprediction.MotionEventPredictor
import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.model.ImageBox
import me.myraclez.betternotes.core.model.EraserMode
import me.myraclez.betternotes.core.model.Eraser
import me.myraclez.betternotes.core.model.InputTool
import me.myraclez.betternotes.core.model.PageChange
import me.myraclez.betternotes.core.model.PageContent
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.PenStyle
import me.myraclez.betternotes.core.model.Shape
import me.myraclez.betternotes.core.model.ShapeRecognizer
import me.myraclez.betternotes.core.model.ShapeStrokes
import me.myraclez.betternotes.core.model.StrokeHitTest
import me.myraclez.betternotes.core.model.StrokeRecord
import me.myraclez.betternotes.core.model.TextBox
import me.myraclez.betternotes.core.model.Tool
import kotlin.math.hypot

/**
 * The page canvas. A [PageLayerView] draws the committed page; an [InProgressStrokesView] on top draws the live
 * stroke on a front-buffered GL surface, which is what keeps pen-to-ink latency low.
 *
 * The canvas never changes page content itself. It reports what the user did to [listener]; the editor applies
 * the change to the [PageContent], saves it and calls [applyChange] so the canvas redraws the touched area.
 * Everything here runs on the main thread.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class InkCanvasView(context: Context) : FrameLayout(context) {

    interface Listener {
        /** A pen or highlighter stroke finished. Its id is already reserved on the page. */
        fun onStrokeFinished(stroke: StrokeRecord)

        /** One eraser movement removed or split strokes. Called many times per eraser drag. */
        fun onErase(change: PageChange)

        /** The eraser was lifted; the editor merges the drag into one undo step. */
        fun onEraseEnd()

        /** The lasso closed around these strokes (may be empty). */
        fun onLassoSelected(strokes: List<StrokeRecord>)

        /** The selection was dragged by (dx, dy) page units and dropped. */
        fun onSelectionMoved(dx: Float, dy: Float)

        /** The user tapped outside the selection. */
        fun onSelectionDismissed()

        /** Zoom or scroll changed, or the selection moved; overlays positioned on the page must follow. */
        fun onViewportChanged()

        /** A two-finger horizontal swipe at fit zoom: +1 next page, -1 previous page. */
        fun onPageSwipe(direction: Int)

        /** The tool in use is not drawn by the canvas (text, image, shapes...): a tap at page coordinates. */
        fun onToolTap(tool: Tool, pageX: Float, pageY: Float)

        /**
         * A tap that neither drew nor moved the page: a finger while the pen draws, or any tap in read-only mode. Used
         * for PDF links (M2-T8).
         */
        fun onPageTap(pageX: Float, pageY: Float) = Unit
    }

    var listener: Listener? = null

    var tool: Tool = Tool.PEN
        set(value) {
            if (field == value) return
            field = value
            if (value != Tool.LASSO) clearSelection()
        }
    var pen: PenStyle = PenStyle.DEFAULT_PEN
    var highlighter: PenStyle = PenStyle.DEFAULT_HIGHLIGHTER
    var eraserMode: EraserMode = EraserMode.STROKE
    var eraseHighlighterOnly: Boolean = false
    var fingerDraws: Boolean = true
    var stylusButtonErases: Boolean = true
    var readOnly: Boolean = false

    var canvasColor: Int
        get() = layer.canvasColor
        set(value) {
            layer.canvasColor = value
            setBackgroundColor(value)
            layer.invalidate()
        }

    var selectionColor: Int
        get() = layer.overlayColor
        set(value) {
            layer.overlayColor = value
        }

    private val layer = PageLayerView(context)
    private val inProgress = InProgressStrokesView(context)
    private val predictor = MotionEventPredictor.newInstance(inProgress)

    private var page: PageMeta? = null
    private var content: PageContent? = null

    // Transform state: view = page * scale + offset.
    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f
    private var fitScale = 1f
    private val viewToPage = Matrix()
    private val pagePoint = FloatArray(2)

    private enum class Mode { NONE, INK, ERASE, LASSO, MOVE_SELECTION, LASER, PAN, ZOOM, TAP, SNAPPED }

    private var mode = Mode.NONE
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var strokeId: InProgressStrokeId? = null
    private var strokeStyle: PenStyle = pen
    private var stylusSeen = false
    private var lastPageX = 0f
    private var lastPageY = 0f
    private var downX = 0f
    private var downY = 0f
    // Where the gesture started; panning moves downX/downY along, so a tap is checked against these.
    private var startX = 0f
    private var startY = 0f
    private val lassoXs = FloatList()
    private val lassoYs = FloatList()
    private var selection: List<StrokeRecord> = emptyList()
    private var selectionDx = 0f
    private var selectionDy = 0f
    private var selectionBounds = Bounds.EMPTY

    // The live stroke's points in page units, kept for shape recognition (decision 0009).
    private val inkXs = FloatList()
    private val inkYs = FloatList()
    private var inkPressureSum = 0f
    private var inkStylus = false
    private var holdAnchorX = 0f
    private var holdAnchorY = 0f
    private val holdCheck = Runnable { if (mode == Mode.INK && strokeId != null) snapToShape() }

    // Two-finger gesture.
    private var gestureStartSpan = 1f
    private var gestureStartScale = 1f
    private var gestureFocusPageX = 0f
    private var gestureFocusPageY = 0f
    private var gestureStartFocusX = 0f
    private var gestureStartFocusY = 0f
    private var gestureMaxPointers = 0

    private val finishedListener = object : InProgressStrokesFinishedListener {
        override fun onStrokesFinished(strokes: Map<InProgressStrokeId, Stroke>) {
            val page = content
            for ((_, stroke) in strokes) {
                if (page == null || stroke.inputs.size == 0) continue
                val record = StrokeConversion.toRecord(page.nextStrokeId(), strokeStyle.brush, strokeStyle.color, stroke)
                layer.putInkStroke(record, stroke)
                listener?.onStrokeFinished(record)
            }
            // Removing after the layer has drawn the strokes avoids a frame without them.
            inProgress.removeFinishedStrokes(strokes.keys)
        }
    }

    init {
        setBackgroundColor(layer.canvasColor)
        addView(layer, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        addView(inProgress, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        inProgress.addFinishedStrokesListener(finishedListener)
        // Build the GL pipeline now rather than on the first pen touch.
        inProgress.eagerInit()
        isFocusable = true
    }

    /** Shows a page. Resets zoom to fit unless `keepZoom` and the page has the same size. */
    fun show(page: PageMeta, content: PageContent, keepZoom: Boolean = false) {
        val sameSize = this.page?.let { it.width == page.width && it.height == page.height } == true
        val samePage = this.page?.id == page.id
        cancelGesture()
        clearSelection()
        this.page = page
        this.content = content
        layer.page = page
        layer.content = content
        layer.clearInkCache()
        // The same page with new paper keeps its old picture until the new tiles are ready.
        layer.invalidateAll(keepPicture = samePage)
        if (!(keepZoom && sameSize)) fitToView() else layer.viewportSettled()
        listener?.onViewportChanged()
    }

    /** Redraws after the editor applied `change` to the page content. */
    fun applyChange(change: PageChange) {
        layer.applyChange(change)
    }

    fun redrawAll() {
        layer.clearInkCache()
        layer.invalidateAll(keepPicture = true)
    }

    fun select(strokes: List<StrokeRecord>) {
        selection = strokes
        selectionBounds = Bounds.ofAll(strokes)
        selectionDx = 0f
        selectionDy = 0f
        layer.setSelection(strokes)
        listener?.onViewportChanged()
    }

    fun clearSelection() {
        if (selection.isEmpty()) return
        selection = emptyList()
        layer.setSelection(emptyList())
        listener?.onViewportChanged()
    }

    val hasSelection: Boolean get() = selection.isNotEmpty()

    fun selectionBoundsInView(out: RectF = RectF()): RectF = layer.selectionBoundsInView(out)

    fun pageBoundsInView(out: RectF = RectF()): RectF = layer.pageBoundsInView(out)

    /** Where decoded pictures come from (decision 0008). */
    var imageSource: ImageSource?
        get() = layer.imageSource
        set(value) {
            layer.imageSource = value
            layer.invalidateAll(keepPicture = true)
        }

    /** Where PDF pages are drawn from (decision 0013). */
    var pdfSource: PdfSource?
        get() = layer.pdfSource
        set(value) {
            layer.pdfSource = value
            layer.invalidateAll(keepPicture = true)
        }

    /** Draws the picture being moved or resized at its draft place; null ends editing. */
    fun setEditingImage(box: ImageBox?) = layer.setEditingImage(box)

    /** Hides a text box from the page while the editor shows it as a text field; null shows it again. */
    fun setEditingText(box: TextBox?) = layer.setEditingText(box)

    private val textMeasure = TextPainter()

    /** Height in page units the page will draw `text` with; the editor saves it with the text box. */
    fun measureTextHeight(text: String, width: Float, fontSize: Float): Float = textMeasure.measureHeight(text, width, fontSize)

    /** Current zoom: view pixels per page unit. */
    val viewScale: Float get() = scale

    /** View position of a page point, for placing Compose overlays. */
    fun pageToView(x: Float, y: Float): Pair<Float, Float> = Pair(x * scale + offsetX, y * scale + offsetY)

    fun fitToView() {
        val p = page ?: return
        if (width == 0 || height == 0) return
        val margin = MARGIN_DP * resources.displayMetrics.density
        fitScale = minOf((width - 4 * margin) / p.width, (height - 2 * margin) / p.height).coerceAtLeast(0.05f)
        scale = fitScale
        offsetX = (width - p.width * scale) / 2f
        offsetY = margin
        updateTransform()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Showing the whole page: keep showing it. Zoomed in (for example when the keyboard opens while typing):
        // keep the zoom and only keep the page on screen.
        val wasFit = oldw == 0 || scale <= fitScale * 1.05f
        if (wasFit) {
            fitToView()
            listener?.onViewportChanged()
        } else {
            val p = page ?: return
            val margin = MARGIN_DP * resources.displayMetrics.density
            fitScale = minOf((w - 4 * margin) / p.width, (h - 2 * margin) / p.height).coerceAtLeast(0.05f)
            clampOffsets()
            updateTransform()
            listener?.onViewportChanged()
        }
    }

    private fun updateTransform() {
        layer.pageToView.setScale(scale, scale)
        layer.pageToView.postTranslate(offsetX, offsetY)
        layer.pageToView.invert(viewToPage)
        // During a pinch the current tiles are only stretched; new ones are rendered once it ends.
        if (mode == Mode.ZOOM) layer.invalidate() else layer.viewportSettled()
    }

    private fun toPage(x: Float, y: Float) {
        pagePoint[0] = x
        pagePoint[1] = y
        viewToPage.mapPoints(pagePoint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> onDown(event)
            MotionEvent.ACTION_POINTER_DOWN -> onSecondPointer(event)
            MotionEvent.ACTION_MOVE -> onMove(event)
            MotionEvent.ACTION_POINTER_UP -> onPointerUp(event)
            MotionEvent.ACTION_UP -> onUp(event)
            MotionEvent.ACTION_CANCEL -> cancelGesture()
        }
        return true
    }

    private fun onDown(event: MotionEvent) {
        // Deliver every input sample as it arrives instead of once per frame.
        requestUnbufferedDispatch(event)
        val toolType = event.getToolType(0)
        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER
        if (isStylus) stylusSeen = true
        activePointerId = event.getPointerId(0)
        downX = event.x
        downY = event.y
        gestureMaxPointers = 1
        startX = event.x
        startY = event.y
        toPage(event.x, event.y)
        lastPageX = pagePoint[0]
        lastPageY = pagePoint[1]
        val stylusErase = toolType == MotionEvent.TOOL_TYPE_ERASER ||
            (isStylus && stylusButtonErases && (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0)
        val fingerOnly = toolType == MotionEvent.TOOL_TYPE_FINGER
        mode = when {
            readOnly -> Mode.PAN
            stylusErase -> Mode.ERASE
            fingerOnly && (!fingerDraws || stylusSeen) -> Mode.PAN
            hasSelection && selectionContainsView(event.x, event.y) -> Mode.MOVE_SELECTION
            else -> modeForTool()
        }
        if (hasSelection && mode != Mode.MOVE_SELECTION && mode != Mode.PAN) {
            clearSelection()
            listener?.onSelectionDismissed()
        }
        when (mode) {
            Mode.INK -> startInk(event)
            Mode.LASSO -> startLasso(event)
            Mode.LASER -> layer.laser.add(event.x, event.y).also { layer.invalidate() }
            else -> Unit
        }
    }

    private fun modeForTool(): Mode = when (tool) {
        Tool.PEN, Tool.HIGHLIGHTER, Tool.SHAPES -> Mode.INK
        Tool.ERASER -> Mode.ERASE
        Tool.LASSO -> Mode.LASSO
        Tool.LASER -> Mode.LASER
        else -> Mode.TAP
    }

    private fun startInk(event: MotionEvent) {
        strokeStyle = if (tool == Tool.HIGHLIGHTER) highlighter else pen
        val brush = StrokeConversion.brush(strokeStyle.brush, strokeStyle.color, strokeStyle.size)
        predictor.record(event)
        strokeId = inProgress.startStroke(event, activePointerId, brush, viewToPage)
        inkXs.clear()
        inkYs.clear()
        inkPressureSum = 0f
        inkStylus = event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS
        recordInk(event)
        holdAnchorX = event.x
        holdAnchorY = event.y
        removeCallbacks(holdCheck)
        postDelayed(holdCheck, HOLD_MS)
    }

    /** Keeps the samples of `event` for recognition and restarts the hold timer once the pen really moved. */
    private fun recordInk(event: MotionEvent) {
        val index = event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: return
        for (h in 0..event.historySize) {
            val historical = h < event.historySize
            val x = if (historical) event.getHistoricalX(index, h) else event.getX(index)
            val y = if (historical) event.getHistoricalY(index, h) else event.getY(index)
            toPage(x, y)
            inkXs.add(pagePoint[0])
            inkYs.add(pagePoint[1])
            inkPressureSum += if (historical) event.getHistoricalPressure(index, h) else event.getPressure(index)
            if (hypot(x - holdAnchorX, y - holdAnchorY) > HOLD_SLOP_DP * resources.displayMetrics.density) {
                holdAnchorX = x
                holdAnchorY = y
                removeCallbacks(holdCheck)
                postDelayed(holdCheck, HOLD_MS)
            }
        }
    }

    /**
     * Replaces the live stroke with the shape it looks like, if any. Called when the pen holds still and, with the
     * Shapes tool, when it lifts. Returns false when the stroke is no shape; it then stays as drawn.
     */
    private fun snapToShape(event: MotionEvent? = null): Boolean {
        val id = strokeId ?: return false
        val page = content ?: return false
        val shape: Shape = ShapeRecognizer.recognize(inkXs.toArray(), inkYs.toArray()) ?: return false
        removeCallbacks(holdCheck)
        inProgress.cancelStroke(id, event)
        val record = ShapeStrokes.build(
            id = page.nextStrokeId(),
            shape = shape,
            brush = strokeStyle.brush,
            color = strokeStyle.color,
            size = strokeStyle.size,
            pressure = if (inkStylus && inkXs.size > 0) inkPressureSum / inkXs.size else null,
            inputTool = if (inkStylus) InputTool.STYLUS else InputTool.TOUCH,
        )
        layer.putInkStroke(record, StrokeConversion.toInk(record))
        listener?.onStrokeFinished(record)
        strokeId = null
        mode = Mode.SNAPPED
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        return true
    }

    private fun startLasso(event: MotionEvent) {
        lassoXs.clear()
        lassoYs.clear()
        lassoXs.add(pagePoint[0])
        lassoYs.add(pagePoint[1])
        layer.lassoPath.reset()
        layer.lassoPath.moveTo(event.x, event.y)
        layer.lassoVisible = true
        layer.invalidate()
    }

    private fun onSecondPointer(event: MotionEvent) {
        gestureMaxPointers = maxOf(gestureMaxPointers, event.pointerCount)
        if (event.pointerCount != 2) return
        // A second finger turns any single-pointer action into zoom and scroll.
        removeCallbacks(holdCheck)
        when (mode) {
            Mode.INK -> strokeId?.let { inProgress.cancelStroke(it, event) }
            Mode.ERASE -> listener?.onEraseEnd()
            Mode.LASSO -> layer.lassoVisible = false
            Mode.MOVE_SELECTION -> layer.setSelectionOffset(0f, 0f)
            else -> Unit
        }
        strokeId = null
        mode = Mode.ZOOM
        gestureStartSpan = span(event).coerceAtLeast(1f)
        gestureStartScale = scale
        gestureStartFocusX = focusX(event)
        gestureStartFocusY = focusY(event)
        toPage(gestureStartFocusX, gestureStartFocusY)
        gestureFocusPageX = pagePoint[0]
        gestureFocusPageY = pagePoint[1]
    }

    private fun onMove(event: MotionEvent) {
        when (mode) {
            Mode.INK -> {
                val id = strokeId ?: return
                predictor.record(event)
                val predicted = predictor.predict()
                try {
                    inProgress.addToStroke(event, activePointerId, id, predicted)
                } finally {
                    predicted?.recycle()
                }
                recordInk(event)
            }
            Mode.ERASE -> forEachSample(event) { x, y -> erase(x, y) }
            Mode.LASSO -> forEachSample(event) { x, y ->
                toPage(x, y)
                lassoXs.add(pagePoint[0])
                lassoYs.add(pagePoint[1])
                layer.lassoPath.lineTo(x, y)
            }.also { layer.invalidate() }
            Mode.LASER -> forEachSample(event) { x, y -> layer.laser.add(x, y) }.also { layer.invalidate() }
            Mode.MOVE_SELECTION -> {
                val index = event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: return
                toPage(event.getX(index), event.getY(index))
                val shown = page ?: return
                selectionDx = selectionBounds.clampShiftX(pagePoint[0] - lastPageX, shown.width)
                selectionDy = selectionBounds.clampShiftY(pagePoint[1] - lastPageY, shown.height)
                layer.setSelectionOffset(selectionDx, selectionDy)
                listener?.onViewportChanged()
            }
            Mode.PAN -> {
                val index = event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: return
                val historySize = event.historySize
                val prevX = if (historySize > 0) event.getHistoricalX(index, 0) else downX
                val prevY = if (historySize > 0) event.getHistoricalY(index, 0) else downY
                panBy(event.getX(index) - prevX, event.getY(index) - prevY)
                downX = event.getX(index)
                downY = event.getY(index)
            }
            Mode.ZOOM -> if (event.pointerCount >= 2) zoomTo(event)
            Mode.TAP, Mode.NONE, Mode.SNAPPED -> Unit
        }
    }

    private fun onPointerUp(event: MotionEvent) {
        if (mode == Mode.ZOOM && event.pointerCount == 2) {
            // One finger left: finish the gesture; the remaining finger does nothing until lifted.
            maybePageSwipe(event)
            mode = Mode.NONE
            layer.viewportSettled()
        }
    }

    private fun onUp(event: MotionEvent) {
        val canceled = (event.flags and MotionEvent.FLAG_CANCELED) != 0
        removeCallbacks(holdCheck)
        when (mode) {
            Mode.INK -> strokeId?.let { id ->
                when {
                    canceled -> inProgress.cancelStroke(id, event)
                    tool == Tool.SHAPES && snapToShape(event) -> Unit
                    else -> inProgress.finishStroke(event, activePointerId, id)
                }
            }
            Mode.ERASE -> listener?.onEraseEnd()
            Mode.LASSO -> finishLasso()
            Mode.LASER -> layer.laser.lift()
            Mode.MOVE_SELECTION -> finishMove()
            Mode.TAP -> if (isTap(event)) {
                toPage(event.x, event.y)
                listener?.onToolTap(tool, pagePoint[0], pagePoint[1])
            }
            Mode.PAN -> {
                layer.viewportSettled()
                if (gestureMaxPointers == 1 && isTap(event)) {
                    toPage(event.x, event.y)
                    listener?.onPageTap(pagePoint[0], pagePoint[1])
                }
            }
            Mode.ZOOM -> layer.viewportSettled()
            Mode.NONE, Mode.SNAPPED -> Unit
        }
        strokeId = null
        mode = Mode.NONE
        activePointerId = MotionEvent.INVALID_POINTER_ID
    }

    private fun isTap(event: MotionEvent) = hypot(event.x - startX, event.y - startY) < TAP_SLOP_DP * resources.displayMetrics.density

    private fun cancelGesture() {
        removeCallbacks(holdCheck)
        if (mode == Mode.INK) inProgress.cancelUnfinishedStrokes()
        if (mode == Mode.ERASE) listener?.onEraseEnd()
        layer.lassoVisible = false
        strokeId = null
        mode = Mode.NONE
    }

    private fun erase(viewX: Float, viewY: Float) {
        val page = content ?: return
        toPage(viewX, viewY)
        val x = pagePoint[0]
        val y = pagePoint[1]
        val radius = ERASER_RADIUS_DP * resources.displayMetrics.density / scale
        val change = if (eraserMode == EraserMode.PRECISE) {
            Eraser.erasePrecise(page, lastPageX, lastPageY, x, y, radius)
        } else {
            Eraser.eraseStrokes(page, lastPageX, lastPageY, x, y, radius)
        }
        lastPageX = x
        lastPageY = y
        val filtered = if (eraseHighlighterOnly) {
            PageChange(change.added, change.removed.filter { it.brush == me.myraclez.betternotes.core.model.BrushKind.HIGHLIGHTER })
        } else {
            change
        }
        if (filtered.removed.isNotEmpty()) listener?.onErase(filtered)
    }

    private fun finishLasso() {
        layer.lassoVisible = false
        layer.invalidate()
        val page = content ?: return
        if (lassoXs.size < 3) {
            listener?.onLassoSelected(emptyList())
            return
        }
        val xs = lassoXs.toArray()
        val ys = lassoYs.toArray()
        val area = Bounds.of(xs, ys)
        val picked = page.strokesIn(area).filter { StrokeHitTest.insidePolygon(it, xs, ys) }
        listener?.onLassoSelected(picked)
    }

    private fun finishMove() {
        val dx = selectionDx
        val dy = selectionDy
        selectionDx = 0f
        selectionDy = 0f
        if (dx != 0f || dy != 0f) listener?.onSelectionMoved(dx, dy) else layer.setSelectionOffset(0f, 0f)
    }

    private fun selectionContainsView(x: Float, y: Float): Boolean {
        val r = layer.selectionBoundsInView(RectF())
        val slop = SELECTION_SLOP_DP * resources.displayMetrics.density
        r.inset(-slop, -slop)
        return r.contains(x, y)
    }

    private fun panBy(dx: Float, dy: Float) {
        offsetX += dx
        offsetY += dy
        clampOffsets()
        updateTransform()
        listener?.onViewportChanged()
    }

    private fun zoomTo(event: MotionEvent) {
        val newScale = (gestureStartScale * span(event) / gestureStartSpan).coerceIn(fitScale * MIN_ZOOM, fitScale * MAX_ZOOM)
        scale = newScale
        offsetX = focusX(event) - gestureFocusPageX * scale
        offsetY = focusY(event) - gestureFocusPageY * scale
        clampOffsets()
        updateTransform()
        listener?.onViewportChanged()
    }

    private fun maybePageSwipe(event: MotionEvent) {
        val dx = focusX(event) - gestureStartFocusX
        val dy = focusY(event) - gestureStartFocusY
        val atFit = scale <= fitScale * 1.05f
        if (atFit && gestureMaxPointers == 2 && kotlin.math.abs(dx) > width * 0.18f && kotlin.math.abs(dx) > 2 * kotlin.math.abs(dy)) {
            fitToView()
            listener?.onPageSwipe(if (dx < 0) 1 else -1)
        }
    }

    /** Keeps at least a quarter of the page on screen; centres it horizontally when it is narrower than the view. */
    private fun clampOffsets() {
        val p = page ?: return
        val pageW = p.width * scale
        val pageH = p.height * scale
        offsetX = if (pageW <= width) {
            if (scale <= fitScale * 1.05f) (width - pageW) / 2f else offsetX.coerceIn(-pageW * 0.75f, width - pageW * 0.25f)
        } else {
            offsetX.coerceIn(width - pageW - width * 0.25f, width * 0.25f)
        }
        offsetY = offsetY.coerceIn(minOf(0f, height - pageH) - height * 0.25f, height * 0.25f)
    }

    private inline fun forEachSample(event: MotionEvent, block: (Float, Float) -> Unit) {
        val index = event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: return
        for (h in 0 until event.historySize) block(event.getHistoricalX(index, h), event.getHistoricalY(index, h))
        block(event.getX(index), event.getY(index))
    }

    private fun span(event: MotionEvent) = hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1))

    private fun focusX(event: MotionEvent) = (event.getX(0) + event.getX(1)) / 2f

    private fun focusY(event: MotionEvent) = (event.getY(0) + event.getY(1)) / 2f

    private companion object {
        const val MARGIN_DP = 6f
        const val ERASER_RADIUS_DP = 10f
        const val TAP_SLOP_DP = 10f
        const val SELECTION_SLOP_DP = 12f
        const val MIN_ZOOM = 0.5f
        const val MAX_ZOOM = 6f

        /** Holding the pen this still for this long at the end of a stroke straightens it (decision 0009). */
        const val HOLD_MS = 500L
        const val HOLD_SLOP_DP = 6f
    }
}

/** A growable float array that does not box, for lasso points. */
internal class FloatList {
    private var data = FloatArray(256)
    var size = 0
        private set

    fun add(value: Float) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = value
    }

    fun clear() {
        size = 0
    }

    fun toArray(): FloatArray = data.copyOf(size)
}
