package me.myraclez.betternotes.core.storage

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * Writes a file so that readers see either the old or the new content, never a half-written file:
 * write to `<name>.tmp`, flush to disk, then rename over the original.
 */
class AtomicFile(private val file: File) {
    private val temp = File(file.parentFile, file.name + ".tmp")

    fun write(block: (OutputStream) -> Unit) {
        file.parentFile?.mkdirs()
        try {
            FileOutputStream(temp).use { out ->
                val buffered = out.buffered()
                block(buffered)
                buffered.flush()
                out.fd.sync()
            }
            if (!temp.renameTo(file)) {
                // renameTo can fail on some file systems when the target exists; replace it explicitly.
                if (!file.delete() || !temp.renameTo(file)) throw IOException("Could not replace ${file.path}")
            }
        } catch (e: IOException) {
            temp.delete()
            throw e
        }
    }

    fun writeBytes(bytes: ByteArray) = write { it.write(bytes) }

    /** Reads the file. If only a temp file exists (crash between delete and rename), it is used instead. */
    fun readBytes(): ByteArray? = when {
        file.exists() -> file.readBytes()
        temp.exists() -> temp.readBytes()
        else -> null
    }
}
