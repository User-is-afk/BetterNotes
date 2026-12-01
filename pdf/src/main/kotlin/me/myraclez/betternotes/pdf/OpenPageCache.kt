package me.myraclez.betternotes.pdf

/**
 * Keeps the most recently used open pages of one document, closing the oldest beyond `capacity`.
 * A failed open (handle 0) is not kept, so the next call tries again. Not thread-safe: PDF thread only.
 */
internal class OpenPageCache(
    private val capacity: Int,
    private val open: (Int) -> Long,
    private val close: (Long) -> Unit,
) {
    // Access order: the first entry is the least recently used.
    private val pages = LinkedHashMap<Int, Long>(capacity + 1, 1f, true)

    fun get(index: Int): Long {
        pages[index]?.let { return it }
        val handle = open(index)
        if (handle == 0L) return 0L
        pages[index] = handle
        if (pages.size > capacity) {
            val oldest = pages.entries.first()
            pages.remove(oldest.key)
            close(oldest.value)
        }
        return handle
    }

    fun clear() {
        pages.values.forEach(close)
        pages.clear()
    }
}
