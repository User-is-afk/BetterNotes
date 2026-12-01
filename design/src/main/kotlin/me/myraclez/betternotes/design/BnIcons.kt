package me.myraclez.betternotes.design

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Line icons from the design files: 24 × 24 viewBox, 1.6 stroke, round caps and joins.
 * Paths are copied from docs/design/artboards; circles and rectangles are converted with [circle] and [rect].
 * Icons draw in black; tint them with `Icon(tint = ...)`.
 */
object BnIcons {
    private fun icon(name: String, vararg paths: String, strokeWidth: Float = 1.6f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { data ->
                addPath(
                    pathData = addPathNodes(data),
                    stroke = SolidColor(androidx.compose.ui.graphics.Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float = 0f) = if (r == 0f) {
        "M$x ${y}h${w}v${h}h${-w}z"
    } else {
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}" +
            "a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"
    }

    private fun dot(x: Float, y: Float) = "M$x ${y}h.01"

    val Home by lazy { icon("home", "M3 10l9-7 9 7v10a2 2 0 0 1-2 2h-4v-7H9v7H5a2 2 0 0 1-2-2z") }
    val Close by lazy { icon("close", "M18 6L6 18M6 6l12 12") }
    val Plus by lazy { icon("plus", "M12 5v14M5 12h14") }
    val ChevronDown by lazy { icon("chevron-down", "M6 9l6 6 6-6") }
    val ChevronLeft by lazy { icon("chevron-left", "M15 6l-6 6 6 6") }
    val ChevronRight by lazy { icon("chevron-right", "M9 6l6 6-6 6") }
    val Check by lazy { icon("check", "M5 12.5l4.5 4.5L19 7.5") }

    val Thumbnails by lazy { icon("thumbnails", rect(3f, 4f, 18f, 16f, 2f), "M9 4v16") }
    val Search by lazy { icon("search", circle(11f, 11f, 7f), "M21 21l-4.3-4.3") }
    val Outline by lazy { icon("outline", rect(5f, 3f, 14f, 18f, 2f), "M9 8h6M9 12h6M9 16h3") }
    val Lock by lazy { icon("lock", rect(5f, 11f, 14f, 10f, 2f), "M8 11V7a4 4 0 0 1 8 0v4") }
    val Unlock by lazy { icon("unlock", rect(5f, 11f, 14f, 10f, 2f), "M8 11V7a4 4 0 0 1 7.9-1") }
    val Lasso by lazy {
        icon("lasso", "M7 22a5 5 0 0 1-2-4", "M3.3 14A6.8 6.8 0 0 1 2 10c0-4.4 4.5-8 10-8s10 3.6 10 8-4.5 8-10 8a12 12 0 0 1-5-1", circle(5f, 16f, 2f))
    }
    val Pen by lazy { icon("pen", "M12 20h9", "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z") }
    val Highlighter by lazy { icon("highlighter", "M9 11l-6 6v3h9l3-3", "M22 12l-4.6 4.6a2 2 0 0 1-2.8 0l-5.2-5.2a2 2 0 0 1 0-2.8L14 4") }
    val Eraser by lazy { icon("eraser", "M7 21h10", "M5.5 13.5l8-8a2 2 0 0 1 2.8 0l3.2 3.2a2 2 0 0 1 0 2.8L12 19H8l-2.5-2.5a2 2 0 0 1 0-3z") }
    val Ruler by lazy { icon("ruler", "M3 15L15 3l6 6L9 21z", "M7 11l2 2M10 8l2 2M13 5l2 2") }
    val Text by lazy { icon("text", rect(3f, 4f, 18f, 16f, 3f), "M8 9h8M12 9v7") }
    val Image by lazy { icon("image", rect(3f, 3f, 18f, 18f, 2f), circle(9f, 9f, 2f), "M21 15l-5-5L5 21") }
    val Shapes by lazy { icon("shapes", rect(3f, 13f, 8f, 8f, 1f), circle(17f, 17f, 4f), "M7 3l4 7H3z", "M14 4l3 3 3-3") }
    val Stickers by lazy { icon("stickers", "M21 12a9 9 0 1 1-9-9h4l5 5z", "M8.5 14.5a4 4 0 0 0 7 0", dot(9f, 10f), dot(15f, 10f)) }
    val StickyNote by lazy { icon("sticky", "M15 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10z", "M15 21v-6h6") }
    val Tape by lazy { icon("tape", "M3 8h18l-2 2 2 2-2 2 2 2H3l2-2-2-2 2-2z") }
    val Laser by lazy { icon("laser", "M4 20l8-8", circle(15f, 9f, 3f), "M15 2v2M22 9h-2M20 4l-1.5 1.5") }
    val Mic by lazy { icon("mic", rect(9f, 2f, 6f, 12f, 3f), "M5 10a7 7 0 0 0 14 0M12 17v5") }
    val Globe by lazy { icon("globe", circle(12f, 12f, 9f), "M3 12h18", "M12 3a14 14 0 0 1 0 18a14 14 0 0 1 0-18") }
    val Chat by lazy { icon("chat", "M21 12a8 8 0 0 1-11.6 7.1L4 20l1-4.6A8 8 0 1 1 21 12z", dot(8.5f, 12f), dot(12f, 12f), dot(15.5f, 12f)) }
    val AddPage by lazy { icon("add-page", "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z", "M14 2v6h6", "M12 12v6M9 15h6") }
    val Scan by lazy { icon("scan", "M3 7V5a2 2 0 0 1 2-2h2M17 3h2a2 2 0 0 1 2 2v2M21 17v2a2 2 0 0 1-2 2h-2M7 21H5a2 2 0 0 1-2-2v-2M7 12h10") }
    val Export by lazy { icon("export", "M12 3v12", "M8 7l4-4 4 4", "M20 14v5a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-5") }
    val More by lazy { icon("more", circle(12f, 12f, 9f), dot(8f, 12f), dot(12f, 12f), dot(16f, 12f)) }
    val FountainPen by lazy { icon("fountain-pen", "M12 19l7-7 3 3-7 7z", "M18 13l-1.5-7.5L2 2l3.5 14.5L13 18z", "M2 2l7.6 7.6") }
    val BrushPen by lazy {
        icon("brush-pen", "M9.1 11.9l8-8a2.8 2.8 0 1 1 4 4l-8 8", "M7 15c-1.7 0-3 1.3-3 3 0 1.3-2.5 1.5-2 2 1.1 1.1 2.5 2 4 2 2.2 0 4-1.8 4-4a3 3 0 0 0-3-3z")
    }
    val Undo by lazy { icon("undo", "M9 14L4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 0 11H11") }
    val Redo by lazy { icon("redo", "M15 14l5-5-5-5", "M20 9H9.5a5.5 5.5 0 0 0 0 11H13") }

    val Folder by lazy { icon("folder", "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z") }
    val Star by lazy { icon("star", "M12 2l3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z") }
    val StarFilled by lazy {
        ImageVector.Builder("star-filled", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M12 2l3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z"),
                fill = SolidColor(androidx.compose.ui.graphics.Color.Black),
            )
        }.build()
    }
    val Clock by lazy { icon("clock", circle(12f, 12f, 9f), "M12 7v5l3 2") }
    val Templates by lazy { icon("templates", rect(4f, 3f, 16f, 18f, 2f), "M8 7h8M8 11h8M8 15h5") }
    val Trash by lazy { icon("trash", "M3 6h18", "M8 6V4h8v2", "M19 6l-1 14H6L5 6") }
    val CloudCheck by lazy { icon("cloud-check", "M17.5 19H7a5 5 0 1 1 1-9.9A6 6 0 0 1 19.5 11 4 4 0 0 1 17.5 19z", "M9.5 13.5l2 2 3.5-4") }
    val Settings by lazy {
        icon(
            "settings",
            circle(12f, 12f, 3f),
            "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1" +
                "a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3" +
                "a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9" +
                "a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1" +
                "a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
        )
    }
    val SelectCircle by lazy { icon("select", circle(12f, 12f, 9f), "M8.5 12.5l2.5 2.5 4.5-5") }
    val Notebook by lazy { icon("notebook", "M4 19.5A2.5 2.5 0 0 1 6.5 17H20V3H6.5A2.5 2.5 0 0 0 4 5.5zM4 19.5A2.5 2.5 0 0 0 6.5 22H20v-5") }
    val ImportPdf by lazy { icon("import-pdf", "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M12 12v6M9 15l3 3 3-3") }
    val Palette by lazy {
        icon("palette", "M12 3a9 9 0 0 0 0 18c1.1 0 1.6-.8 1.6-1.6 0-.9-.6-1.3-.6-2.1 0-.9.7-1.6 1.6-1.6H17a4 4 0 0 0 4-4c0-4.7-4-8.7-9-8.7z", dot(7.5f, 11f), dot(10f, 7.5f), dot(14.5f, 7.5f))
    }
    val Cloud by lazy { icon("cloud", "M17.5 19H7a5 5 0 1 1 1-9.9A6 6 0 0 1 19.5 11 4 4 0 0 1 17.5 19z") }
    val Keyboard by lazy { icon("keyboard", rect(2f, 6f, 20f, 12f, 2f), "M6 10h.01M10 10h.01M14 10h.01M18 10h.01M7 14h10") }
    val Info by lazy { icon("info", circle(12f, 12f, 9f), "M12 11v5", dot(12f, 8f)) }
    val Copy by lazy { icon("copy", rect(9f, 9f, 12f, 12f, 2f), "M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1") }
    val Pages by lazy { icon("pages", rect(4f, 3f, 12f, 16f, 2f), "M8 21h10a2 2 0 0 0 2-2V7") }
}
