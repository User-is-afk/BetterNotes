package me.myraclez.betternotes.core.model

import org.junit.Assert.assertThrows
import org.junit.Test

class ProtoCodecDamageTest {
    private val damaged = listOf(
        byteArrayOf(0x0a, 0x7f), // a string field whose length runs past the end
        byteArrayOf(0x0a),
        byteArrayOf(-1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 0x01),
    )

    @Test
    fun damagedBytesFailOnlyWithIllegalArgument() {
        for (bytes in damaged) {
            assertThrows(IllegalArgumentException::class.java) { ProtoCodec.decodeNotebookMeta(bytes) }
            assertThrows(IllegalArgumentException::class.java) { ProtoCodec.decodePageLogEntry(bytes) }
        }
    }
}
