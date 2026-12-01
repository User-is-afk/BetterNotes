package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoPacked
import java.util.TreeMap

/**
 * One record in a page log (`pages/<id>.log`). A page is the result of replaying its records in order.
 * Undo and redo also append records, so the log never needs rewriting except when it is compacted.
 * Fields 4 and 5 (text boxes, decision 0007) and 6 and 7 (images, decision 0008) were added later; older logs
 * simply do not have them.
 */
@Serializable
class PageLogEntry(
    @ProtoNumber(1) val added: List<StrokeRecord> = emptyList(),
    @ProtoNumber(2)
    @ProtoPacked
    val removedIds: LongArray = LongArray(0),
    @ProtoNumber(3) val atMillis: Long = 0,
    @ProtoNumber(4) val addedTexts: List<TextBox> = emptyList(),
    @ProtoNumber(5)
    @ProtoPacked
    val removedTextIds: LongArray = LongArray(0),
    @ProtoNumber(6) val addedImages: List<ImageBox> = emptyList(),
    @ProtoNumber(7)
    @ProtoPacked
    val removedImageIds: LongArray = LongArray(0),
)

/** The strokes, text boxes and images on one page, kept in id order. Not thread-safe: owned by one editor coroutine. */
class PageContent {
    private val strokesById = TreeMap<Long, StrokeRecord>()
    private val textsById = TreeMap<Long, TextBox>()
    private val imagesById = TreeMap<Long, ImageBox>()
    private var highestId = 0L

    /** Number of records applied since load; used to decide when to compact the log. */
    var appliedEntries: Int = 0
        private set

    val strokes: Collection<StrokeRecord> get() = strokesById.values
    val texts: Collection<TextBox> get() = textsById.values
    val images: Collection<ImageBox> get() = imagesById.values
    val size: Int get() = strokesById.size

    operator fun get(id: Long): StrokeRecord? = strokesById[id]

    fun text(id: Long): TextBox? = textsById[id]

    fun image(id: Long): ImageBox? = imagesById[id]

    fun apply(entry: PageLogEntry) {
        for (id in entry.removedIds) strokesById.remove(id)
        for (id in entry.removedTextIds) textsById.remove(id)
        for (id in entry.removedImageIds) imagesById.remove(id)
        for (stroke in entry.added) {
            strokesById[stroke.id] = stroke
            if (stroke.id > highestId) highestId = stroke.id
        }
        for (text in entry.addedTexts) {
            textsById[text.id] = text
            if (text.id > highestId) highestId = text.id
        }
        for (image in entry.addedImages) {
            imagesById[image.id] = image
            if (image.id > highestId) highestId = image.id
        }
        appliedEntries++
    }

    fun apply(change: PageChange, atMillis: Long): PageLogEntry = change.toLogEntry(atMillis).also(::apply)

    /** A new id (for a stroke or a text box) above every id ever seen on this page. */
    fun nextStrokeId(): Long = ++highestId

    /** The log entry that recreates this page from nothing, used when compacting. */
    fun snapshot(atMillis: Long): PageLogEntry =
        PageLogEntry(
            added = strokesById.values.toList(),
            atMillis = atMillis,
            addedTexts = textsById.values.toList(),
            addedImages = imagesById.values.toList(),
        )

    fun strokesIn(area: Bounds): List<StrokeRecord> = strokesById.values.filter { it.bounds.intersects(area) }

    /** The top-most text box under a page point, or null. */
    fun textAt(x: Float, y: Float): TextBox? = textsById.descendingMap().values.firstOrNull { it.contains(x, y) }

    /** The top-most image under a page point, or null. */
    fun imageAt(x: Float, y: Float): ImageBox? = imagesById.descendingMap().values.firstOrNull { it.contains(x, y) }

    companion object {
        fun replay(entries: Iterable<PageLogEntry>): PageContent = PageContent().also { page ->
            entries.forEach(page::apply)
        }
    }
}
