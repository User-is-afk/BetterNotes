package me.myraclez.betternotes.editor

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.Log
import android.util.LruCache
import android.util.Size
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.ink.ImageSource
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Decodes the pictures of one notebook for tiles, thumbnails and the canvas (decision 0008).
 *
 * `ImageDecoder` applies EXIF rotation and decodes straight to the needed size. Widths are rounded up to a power
 * of two, so zooming reuses decoded bitmaps instead of decoding again for every small change.
 */
internal class NotebookImages(
    private val notebookId: NotebookId,
    private val repository: NotebookRepository,
) : ImageSource {
    private val decoded = object : LruCache<String, Bitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val sizes = ConcurrentHashMap<String, Size>()

    override fun bitmap(asset: String, widthPx: Int): Bitmap? {
        val native = pixelSize(asset) ?: return null
        val bucket = bucketFor(widthPx, native.width)
        decoded.get(key(asset, bucket))?.let { return it }
        val bitmap = decode(asset, bucket, native) ?: return null
        decoded.put(key(asset, bucket), bitmap)
        return bitmap
    }

    override fun cached(asset: String, widthPx: Int): Bitmap? {
        val native = sizes[asset] ?: return null
        val bucket = bucketFor(widthPx, native.width)
        decoded.get(key(asset, bucket))?.let { return it }
        // Any other decoded size is better than a placeholder while the right one is decoded.
        var smaller = bucket / 2
        var larger = bucket * 2
        repeat(NEIGHBOUR_STEPS) {
            decoded.get(key(asset, larger))?.let { return it }
            if (smaller >= MIN_BUCKET) decoded.get(key(asset, smaller))?.let { return it }
            smaller /= 2
            larger *= 2
        }
        return decoded.get(key(asset, native.width))
    }

    /** Width × height in pixels as shown (after EXIF rotation). Reads only the header. Background threads only. */
    fun pixelSize(asset: String): Size? {
        sizes[asset]?.let { return it }
        return try {
            var size: Size? = null
            val source = ImageDecoder.createSource(repository.assetFile(notebookId, asset))
            ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                size = info.size
                // Only the header is needed: ask for one pixel so the decode that follows costs nothing.
                decoder.setTargetSize(1, 1)
            }
            size?.also { sizes[asset] = it }
        } catch (e: IOException) {
            Log.w(TAG, "Cannot read picture $asset", e)
            null
        }
    }

    private fun decode(asset: String, width: Int, native: Size): Bitmap? = try {
        val source = ImageDecoder.createSource(repository.assetFile(notebookId, asset))
        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            // Tiles draw on a software canvas, which cannot draw hardware bitmaps.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            if (width < native.width) {
                val height = (native.height.toLong() * width / native.width).toInt().coerceAtLeast(1)
                decoder.setTargetSize(width, height)
            }
        }
    } catch (e: IOException) {
        Log.w(TAG, "Cannot decode picture $asset", e)
        null
    }

    private fun key(asset: String, width: Int) = "$asset@$width"

    private fun bucketFor(widthPx: Int, nativeWidth: Int): Int {
        var bucket = MIN_BUCKET
        while (bucket < widthPx && bucket < MAX_BUCKET) bucket *= 2
        return minOf(bucket, nativeWidth)
    }

    private companion object {
        const val TAG = "NotebookImages"
        const val MEMORY_BYTES = 32 * 1024 * 1024
        const val MIN_BUCKET = 64
        const val MAX_BUCKET = 4096
        const val NEIGHBOUR_STEPS = 3
    }
}
