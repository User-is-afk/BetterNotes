package me.myraclez.betternotes.core.model

/**
 * One undoable edit: strokes, text boxes and images added and removed. A moved or changed item is "removed old,
 * added new" with the same id. Undo appends the inverse change to the log, so undo survives a crash like any
 * other edit.
 */
class PageChange(
    val added: List<StrokeRecord>,
    val removed: List<StrokeRecord>,
    val addedTexts: List<TextBox> = emptyList(),
    val removedTexts: List<TextBox> = emptyList(),
    val addedImages: List<ImageBox> = emptyList(),
    val removedImages: List<ImageBox> = emptyList(),
) {
    val isEmpty: Boolean
        get() = added.isEmpty() && removed.isEmpty() && addedTexts.isEmpty() && removedTexts.isEmpty() &&
            addedImages.isEmpty() && removedImages.isEmpty()

    fun inverse() = PageChange(
        added = removed,
        removed = added,
        addedTexts = removedTexts,
        removedTexts = addedTexts,
        addedImages = removedImages,
        removedImages = addedImages,
    )

    fun toLogEntry(atMillis: Long) = PageLogEntry(
        added = added,
        removedIds = LongArray(removed.size) { removed[it].id },
        atMillis = atMillis,
        addedTexts = addedTexts,
        removedTextIds = LongArray(removedTexts.size) { removedTexts[it].id },
        addedImages = addedImages,
        removedImageIds = LongArray(removedImages.size) { removedImages[it].id },
    )

    /** Page area this change touches, for redrawing. */
    fun bounds(): Bounds {
        var area = Bounds.ofAll(added).union(Bounds.ofAll(removed))
        for (text in addedTexts) area = area.union(text.bounds)
        for (text in removedTexts) area = area.union(text.bounds)
        for (image in addedImages) area = area.union(image.bounds)
        for (image in removedImages) area = area.union(image.bounds)
        return area
    }

    /** This change followed by `next`, as one undo step (used to merge one eraser drag into one step). */
    fun then(next: PageChange): PageChange {
        val strokes = merge(added, removed, next.added, next.removed) { it.id }
        val texts = merge(addedTexts, removedTexts, next.addedTexts, next.removedTexts) { it.id }
        val images = merge(addedImages, removedImages, next.addedImages, next.removedImages) { it.id }
        return PageChange(strokes.first, strokes.second, texts.first, texts.second, images.first, images.second)
    }

    private companion object {
        /** Items added here and removed next cancel out; the rest of both changes is kept. */
        fun <T> merge(added: List<T>, removed: List<T>, nextAdded: List<T>, nextRemoved: List<T>, id: (T) -> Long): Pair<List<T>, List<T>> {
            val nextRemovedIds = nextRemoved.mapTo(HashSet(), id)
            val addedIds = added.mapTo(HashSet(), id)
            val addedHere = added.filterNot { id(it) in nextRemovedIds }
            val removedBefore = nextRemoved.filterNot { id(it) in addedIds }
            return (addedHere + nextAdded) to (removed + removedBefore)
        }
    }
}

/** Undo and redo stacks for one page. Bounded so a long session does not grow memory without limit. */
class UndoHistory(private val limit: Int = 200) {
    private val undoStack = ArrayDeque<PageChange>()
    private val redoStack = ArrayDeque<PageChange>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun record(change: PageChange) {
        if (change.isEmpty) return
        undoStack.addLast(change)
        if (undoStack.size > limit) undoStack.removeFirst()
        redoStack.clear()
    }

    /** Returns the change to apply to undo the last edit, or null. */
    fun undo(): PageChange? = undoStack.removeLastOrNull()?.also { redoStack.addLast(it) }?.inverse()

    /** Returns the change to apply to redo the last undone edit, or null. */
    fun redo(): PageChange? = redoStack.removeLastOrNull()?.also { undoStack.addLast(it) }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
