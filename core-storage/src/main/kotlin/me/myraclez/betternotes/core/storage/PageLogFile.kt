package me.myraclez.betternotes.core.storage

import me.myraclez.betternotes.core.model.PageLogEntry
import me.myraclez.betternotes.core.model.ProtoCodec
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/**
 * An append-only page log on disk.
 *
 * Layout: an 8-byte magic header, then records of `[u32 length][u32 crc32 of payload][payload]`, little-endian.
 * A record whose length or checksum is wrong ends the log: it is the tail of a write that was cut off
 * (crash or power loss), so it and everything after it are dropped and the file is truncated there.
 *
 * Not thread-safe. Call it from one IO coroutine per page.
 */
class PageLogFile(val file: File) {

    /** Reads every complete record. Truncates a damaged tail so the next append starts on a clean boundary. */
    fun readAll(): List<PageLogEntry> {
        if (!file.exists() || file.length() == 0L) return emptyList()
        val entries = ArrayList<PageLogEntry>()
        var goodEnd = 0L
        DataInputStream(file.inputStream().buffered()).use { input ->
            val magic = ByteArray(MAGIC.size)
            if (!readFully(input, magic) || !magic.contentEquals(MAGIC)) {
                throw IOException("Not a BetterNotes page log: ${file.name}")
            }
            goodEnd = MAGIC.size.toLong()
            val header = ByteArray(RECORD_HEADER_SIZE)
            while (true) {
                if (!readFully(input, header)) break
                val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val length = buffer.int
                val checksum = buffer.int
                if (length < 0 || length > MAX_RECORD_SIZE) break
                val payload = ByteArray(length)
                if (!readFully(input, payload)) break
                if (crc(payload) != checksum) break
                val entry = try {
                    ProtoCodec.decodePageLogEntry(payload)
                } catch (_: IllegalArgumentException) {
                    break
                }
                entries += entry
                goodEnd += RECORD_HEADER_SIZE + length
            }
        }
        if (goodEnd < file.length()) truncate(goodEnd)
        return entries
    }

    /** Appends one record and forces it to disk, so a finished stroke survives a crash right after. */
    fun append(entry: PageLogEntry) {
        val payload = ProtoCodec.encode(entry)
        require(payload.size <= MAX_RECORD_SIZE) { "Page log record too large: ${payload.size} bytes" }
        file.parentFile?.mkdirs()
        val isNew = !file.exists() || file.length() == 0L
        FileOutputStream(file, true).use { out ->
            if (isNew) out.write(MAGIC)
            out.write(frame(payload))
            out.fd.sync()
        }
    }

    /** Replaces the whole log with one snapshot record. Written to a temporary file first, then renamed. */
    fun compact(snapshot: PageLogEntry) {
        AtomicFile(file).write { out ->
            out.write(MAGIC)
            out.write(frame(ProtoCodec.encode(snapshot)))
        }
    }

    private fun frame(payload: ByteArray): ByteArray =
        ByteBuffer.allocate(RECORD_HEADER_SIZE + payload.size).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(payload.size)
            .putInt(crc(payload))
            .put(payload)
            .array()

    private fun truncate(length: Long) {
        RandomAccessFile(file, "rw").use { raf ->
            raf.setLength(length)
            raf.fd.sync()
        }
    }

    private fun readFully(input: DataInputStream, into: ByteArray): Boolean = try {
        input.readFully(into)
        true
    } catch (_: EOFException) {
        false
    }

    private fun crc(bytes: ByteArray): Int = CRC32().apply { update(bytes) }.value.toInt()

    companion object {
        val MAGIC: ByteArray = "BNPLOG01".toByteArray(Charsets.US_ASCII)
        const val RECORD_HEADER_SIZE = 8

        /** Upper bound that rejects garbage lengths; a page snapshot with thousands of strokes fits easily. */
        const val MAX_RECORD_SIZE = 64 * 1024 * 1024
    }
}
