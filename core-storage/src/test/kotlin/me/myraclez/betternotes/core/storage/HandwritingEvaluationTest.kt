package me.myraclez.betternotes.core.storage

import me.myraclez.betternotes.core.model.Bounds
import me.myraclez.betternotes.core.model.BrushKind
import me.myraclez.betternotes.core.model.PageContent
import me.myraclez.betternotes.core.model.PageLogEntry
import me.myraclez.betternotes.core.model.StrokeRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.ceil

/** Local evaluation renderer. It uses saved page logs without touching the Android ink renderer. */
class HandwritingEvaluationTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun rendersOnlyTheStrokesThatSurviveLogReplay() {
        val log = PageLogFile(temp.newFile())
        log.append(PageLogEntry(added = listOf(stroke(1, "10,20 20,20"), stroke(2, "200,200 300,200"))))
        log.append(PageLogEntry(removedIds = longArrayOf(2)))
        val image = render(log)

        assertEquals(98, image.width)
        assertEquals(58, image.height)
        assertEquals(Color.WHITE.rgb, image.getRGB(0, 0))
        assertEquals(Color.BLACK.rgb, image.getRGB(image.width / 2, image.height / 2))
    }

    @Test
    fun rendersEvaluationSamplesWhenRequested() {
        val path = System.getenv("BETTERNOTES_HANDWRITING_TRAJECTORIES")
        assumeNotNull(path)
        val directory = File(requireNotNull(path))
        val output = File(directory, "rendered").apply { mkdirs() }
        val lines = File(directory, "lines.tsv").readLines().drop(1)
        assertTrue("No trajectory samples in $directory", lines.isNotEmpty())
        File(directory, "rendered.tsv").bufferedWriter().use { manifest ->
            manifest.appendLine("id\tcorpus\timage\ttext")
            for (line in lines) {
                val (id, corpus, text) = line.split('\t', limit = 3)
                require(id.matches(Regex("[a-zA-Z0-9-]+"))) { "Invalid sample id" }
                val strokes = File(directory, "$id.strokes").readLines().filter(String::isNotBlank)
                    .mapIndexed { index, coordinates -> stroke(index + 1L, coordinates) }
                val log = PageLogFile(temp.newFile("$id.log"))
                log.append(PageLogEntry(added = strokes))
                assertTrue(ImageIO.write(render(log), "png", File(output, "$id.png")))
                manifest.appendLine("$id\t$corpus\trendered/$id.png\t$text")
            }
        }
    }

    private fun stroke(id: Long, coordinates: String): StrokeRecord {
        val points = coordinates.split(' ').map { point ->
            val (x, y) = point.split(',')
            x.toFloat() to y.toFloat()
        }
        return StrokeRecord(
            id, BrushKind.BALLPOINT_PEN, Color.BLACK.rgb, 2.5f,
            FloatArray(points.size) { points[it].first }, FloatArray(points.size) { points[it].second },
            IntArray(points.size) { it * 33 },
        )
    }

    private fun render(log: PageLogFile): BufferedImage {
        val strokes = PageContent.replay(log.readAll()).strokes
        val bounds = Bounds.ofAll(strokes)
        require(!bounds.isEmpty)
        val padding = 6
        val scale = 4
        val image = BufferedImage(
            ceil((bounds.width + 2 * padding) * scale).toInt(),
            ceil((bounds.height + 2 * padding) * scale).toInt(),
            BufferedImage.TYPE_INT_RGB,
        )
        val graphics = image.createGraphics()
        try {
            graphics.color = Color.WHITE
            graphics.fillRect(0, 0, image.width, image.height)
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.scale(scale.toDouble(), scale.toDouble())
            graphics.translate((padding - bounds.left).toDouble(), (padding - bounds.top).toDouble())
            for (stroke in strokes) {
                graphics.color = Color(stroke.color)
                graphics.stroke = BasicStroke(stroke.size, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                if (stroke.pointCount == 1) {
                    val radius = stroke.size / 2
                    graphics.fill(Ellipse2D.Float(stroke.xs[0] - radius, stroke.ys[0] - radius, stroke.size, stroke.size))
                } else {
                    val path = Path2D.Float()
                    path.moveTo(stroke.xs[0], stroke.ys[0])
                    for (index in 1 until stroke.pointCount) path.lineTo(stroke.xs[index], stroke.ys[index])
                    graphics.draw(path)
                }
            }
        } finally {
            graphics.dispose()
        }
        return image
    }
}
