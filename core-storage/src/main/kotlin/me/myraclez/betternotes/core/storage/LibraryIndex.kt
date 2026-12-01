package me.myraclez.betternotes.core.storage

import me.myraclez.betternotes.core.model.NotebookMeta

/**
 * A cache of every `notebook.pb`, so the library opens without reading thousands of files (decision 0011).
 * The files stay the truth: a stamp (see [NotebookStore.metaStamp]) tells whether a row is still current.
 * Blocking calls, used only by [NotebookRepository] on its IO dispatcher. Implementations never throw:
 * a failed write is repaired on the next start, a failed read means "read the files".
 */
interface LibraryIndex {
    /** Every indexed notebook, or null if the index cannot be read. Rows that do not decode are left out. */
    fun readAll(): List<NotebookMeta>?

    /** Notebook id to the stamp of the file the row was made from. */
    fun stamps(): Map<String, String>

    fun put(meta: NotebookMeta, stamp: String)

    fun remove(id: String)

    /** Replaces the whole index in one transaction. */
    fun replaceAll(entries: List<Pair<NotebookMeta, String>>)

    /** No index: the library is always read from the files. */
    object None : LibraryIndex {
        override fun readAll(): List<NotebookMeta>? = null
        override fun stamps(): Map<String, String> = emptyMap()
        override fun put(meta: NotebookMeta, stamp: String) = Unit
        override fun remove(id: String) = Unit
        override fun replaceAll(entries: List<Pair<NotebookMeta, String>>) = Unit
    }
}
