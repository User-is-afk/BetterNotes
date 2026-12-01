package me.myraclez.betternotes.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import androidx.core.graphics.createBitmap
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.model.ImageBox
import me.myraclez.betternotes.core.model.PageMeta
import me.myraclez.betternotes.core.model.StrokeRecord
import me.myraclez.betternotes.core.model.TextBox
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** One tile of one zoom level. Fields other than [cancelled] are touched only on the main thread. */
internal class Tile(val col: Int, val row: Int) {
    var bitmap: Bitmap? = null
    var renderedVersion = -1L
    var requestedVersion = -1L

    /** Set when the tile leaves the cache, so queued work for it is skipped. */
    @Volatile
    var cancelled = false
}

/** Everything a worker needs to render one tile. Strokes and texts are immutable snapshots from the main thread. */
internal class TileJob(
    val tile: Tile,
    val grid: TileGrid,
    val page: PageMeta,
    val strokes: List<StrokeRecord>,
    val texts: List<TextBox>,
    val images: List<ImageBox>,
    val imageSource: ImageSource?,
    val pdfSource: PdfSource?,
    val version: Long,
)

/** Draws one tile: the PDF page or the paper and pattern inside the page, then every picture, stroke and text box touching the tile. */
internal class TileRenderer {
    private val renderer = CanvasStrokeRenderer.create()
    private val paper = PaperPainter()
    private val text = TextPainter()
    private val image = ImagePainter()
    private val pdf = PdfPainter()
    private val levelToTile = Matrix()

    fun render(job: TileJob, ink: (StrokeRecord) -> Stroke): Bitmap {
        val grid = job.grid
        val bitmap = createBitmap(TileGrid.SIZE, TileGrid.SIZE)
        val canvas = Canvas(bitmap)
        val left = grid.pageEdge(job.tile.col)
        val top = grid.pageEdge(job.tile.row)
        val pdfDrawn = pdf.draw(canvas, job.page, job.pdfSource, TileGrid.SIZE, TileGrid.SIZE, left, top, grid.levelScale)
        levelToTile.setScale(grid.levelScale, grid.levelScale)
        levelToTile.postTranslate(-(job.tile.col * TileGrid.SIZE).toFloat(), -(job.tile.row * TileGrid.SIZE).toFloat())
        canvas.concat(levelToTile)
        val right = grid.pageEdge(job.tile.col + 1)
        val bottom = grid.pageEdge(job.tile.row + 1)
        if (!pdfDrawn) {
            paper.draw(canvas, job.page, left, top, right, bottom)
            pdf.drawMissingNote(canvas, job.page)
        }
        canvas.clipRect(maxOf(0f, left), maxOf(0f, top), minOf(job.page.width, right), minOf(job.page.height, bottom))
        val area = Bounds(left, top, right, bottom)
        // Pictures lie under the ink and text written on them.
        for (box in job.images) {
            if (box.bounds.intersects(area)) image.draw(canvas, box, job.imageSource, grid.levelScale, blocking = true)
        }
        for (stroke in job.strokes) {
            if (stroke.bounds.intersects(area)) renderer.draw(canvas, ink(stroke), levelToTile)
        }
        for (box in job.texts) {
            if (box.bounds.intersects(area)) text.draw(canvas, box)
        }
        return bitmap
    }
}

/**
 * Two background threads shared by every open canvas. Two, so a page flip fills its tiles about twice as fast,
 * while leaving cores for the UI and the GL thread of the live stroke.
 */
internal object TileWorkers {
    val executor: ExecutorService = Executors.newFixedThreadPool(2) { runnable ->
        Thread(runnable, "bn-tiles").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }

    /** Each worker keeps its own renderer: [TileRenderer] is not thread-safe. */
    val renderer: ThreadLocal<TileRenderer> = ThreadLocal.withInitial { TileRenderer() }
}
