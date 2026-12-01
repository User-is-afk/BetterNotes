package me.myraclez.betternotes.library

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.storage.NotebookRepository

/**
 * Cover pictures of the library grid (imported PDFs). Decoded off the main thread when a tile first shows and kept
 * in a small memory cache, so scrolling back is instant and 2,000 notebooks never load at once.
 */
class CoverImages(private val repository: NotebookRepository, private val decode: CoroutineDispatcher) {
    private val memory = object : LruCache<String, ImageBitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * BYTES_PER_PIXEL
    }

    /** The decoded cover if it is in memory; for the first frame of a tile. */
    fun cached(notebook: NotebookMeta): ImageBitmap? = notebook.coverImage.takeIf { it.isNotEmpty() }?.let { memory.get(keyOf(notebook)) }

    /** Null when the notebook has no cover picture or it cannot be read; the tile then shows the cover color. */
    suspend fun load(notebook: NotebookMeta): ImageBitmap? {
        if (notebook.coverImage.isEmpty()) return null
        val key = keyOf(notebook)
        memory.get(key)?.let { return it }
        val bytes = repository.readAsset(notebook.notebookId, notebook.coverImage) ?: return null
        val image = withContext(decode) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() } ?: return null
        memory.put(key, image)
        return image
    }

    private fun keyOf(notebook: NotebookMeta) = notebook.id + "/" + notebook.coverImage

    private companion object {
        /** About 40 covers of 320 × 450 px. */
        const val MEMORY_BYTES = 24 * 1024 * 1024
        const val BYTES_PER_PIXEL = 4
    }
}
