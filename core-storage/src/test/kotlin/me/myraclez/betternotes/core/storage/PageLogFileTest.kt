package me.myraclez.betternotes.core.storage

import me.myraclez.betternotes.core.model.BrushKind
import me.myraclez.betternotes.core.model.PageLogEntry
import me.myraclez.betternotes.core.model.StrokeRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class PageLogFileTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun stroke(id: Long) = StrokeRecord(
        id = id,
        brush = BrushKind.FOUNTAIN_PEN,
        color = 0xFF111111.toInt(),
        size = 2f,
        xs = floatArrayOf(1f, 2f, 3f),
        ys = floatArrayOf(4f, 5f, 6f),
        times = intArrayOf(0, 8, 16),
    )

    private fun log() = PageLogFile(File(temp.root, "pages/p.log"))

    @Test
    fun missingFileReadsAsEmptyPage() {
        assertEquals(0, log().readAll().size)
    }

    @Test
    fun appendedRecordsReadBackInOrder() {
        val log = log()
        log.append(PageLogEntry(added = listOf(stroke(1))))
        log.append(PageLogEntry(added = listOf(stroke(2))))
        log.append(PageLogEntry(removedIds = longArrayOf(1)))

        val entries = log.readAll()

        assertEquals(3, entries.size)
        assertEquals(2L, entries[1].added.single().id)
        assertEquals(1L, entries[2].removedIds.single())
    }

    @Test
    fun cutOffTailIsDroppedAndFileTruncated() {
        val log = log()
        log.append(PageLogEntry(added = listOf(stroke(1))))
        val goodLength = log.file.length()
        log.append(PageLogEntry(added = listOf(stroke(2))))
        // Simulate a crash in the middle of the second write.
        RandomAccessFile(log.file, "rw").use { it.setLength(log.file.length() - 5) }

        val entries = log.readAll()

        assertEquals(1, entries.size)
        assertEquals(goodLength, log.file.length())
        // The next append continues cleanly after the last good record.
        log.append(PageLogEntry(added = listOf(stroke(3))))
        assertEquals(listOf(1L, 3L), log.readAll().map { it.added.single().id })
    }

    @Test
    fun recordWithBadChecksumEndsTheLog() {
        val log = log()
        log.append(PageLogEntry(added = listOf(stroke(1))))
        val secondStart = log.file.length()
        log.append(PageLogEntry(added = listOf(stroke(2))))
        log.append(PageLogEntry(added = listOf(stroke(3))))
        // Flip one payload byte of the second record.
        RandomAccessFile(log.file, "rw").use { raf ->
            val at = secondStart + PageLogFile.RECORD_HEADER_SIZE + 2
            raf.seek(at)
            val b = raf.read()
            raf.seek(at)
            raf.write(b xor 0xFF)
        }

        assertEquals(listOf(1L), log.readAll().map { it.added.single().id })
    }

    @Test
    fun garbageLengthEndsTheLog() {
        val log = log()
        log.append(PageLogEntry(added = listOf(stroke(1))))
        log.file.appendBytes(byteArrayOf(-1, -1, -1, 127, 0, 0, 0, 0))

        assertEquals(1, log.readAll().size)
    }

    @Test(expected = IOException::class)
    fun foreignFileIsRejected() {
        val log = log()
        log.file.parentFile?.mkdirs()
        log.file.writeText("hello world, not a log")

        log.readAll()
    }

    @Test
    fun compactReplacesLogWithSnapshot() {
        val log = log()
        repeat(10) { log.append(PageLogEntry(added = listOf(stroke(it.toLong())))) }

        log.compact(PageLogEntry(added = listOf(stroke(42))))

        val entries = log.readAll()
        assertEquals(1, entries.size)
        assertEquals(42L, entries.single().added.single().id)
        assertTrue(File(log.file.parentFile, "p.log.tmp").exists().not())
    }
}
