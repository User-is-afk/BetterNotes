package me.myraclez.betternotes.core.model

import java.util.UUID

/** Identifies a notebook package. Also the package's folder name, so it must stay file-name safe. */
@JvmInline
value class NotebookId(val value: String) {
    companion object {
        fun random(): NotebookId = NotebookId(UUID.randomUUID().toString())
    }
}

/** Identifies a page inside a notebook. Also the page log's file name. */
@JvmInline
value class PageId(val value: String) {
    companion object {
        fun random(): PageId = PageId(UUID.randomUUID().toString())
    }
}
