package me.myraclez.betternotes.pdf

import java.io.ByteArrayOutputStream
import java.security.MessageDigest

/**
 * Small PDFs written at test time, so no binary fixtures live in the repository.
 *
 * Page 1: A4 (595 × 842) with a red square from (100, 100) to (200, 200) in PDF coordinates (origin bottom left),
 * which is x 100–200, y 642–742 as shown (origin top left).
 * Page 2: 300 × 400 with `/Rotate 90`, so it is shown as 400 × 300.
 */
object FixturePdfs {
    const val RED_LEFT = 100f
    const val RED_TOP = 642f
    const val RED_SIZE = 100f

    fun twoPages(): ByteArray = build(encryption = null)

    /** The same document, protected with the standard security handler (RC4, 40 bit, revision 2). */
    fun protected(userPassword: String): ByteArray = build(Encryption(userPassword, ownerPassword = "owner"))

    fun withText(): ByteArray {
        val content = "BT /F1 12 Tf 20 200 Td (\\334bung auf der Stra\\337e) Tj ET\n".toByteArray()
        return write(
            listOf(
                "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(),
                "<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>".toByteArray(),
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 400] >>".toByteArray(),
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 400] /Rotate 90 /Contents 5 0 R /Resources << /Font << /F1 6 0 R >> >> >>".toByteArray(),
                stream(content, encryption = null, objectNumber = 5),
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>".toByteArray(),
            ),
            trailerExtra = "",
        )
    }

    /**
     * The two pages again, with links and an outline (M2-T8). Page 1 has a link to page 2 at x 100–300, y 92–142
     * as shown, and a web link to https://example.com/ at x 100–300, y 192–242. Outline: "Start" (page 1) with the
     * child "Child" (page 2, through a GoTo action), then "Turned page" (page 2).
     */
    fun withLinksAndOutline(): ByteArray {
        val content = "1 0 0 rg 100 100 100 100 re f\n".toByteArray()
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R /Outlines 6 0 R >>",
            "<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Annots [7 0 R 8 0 R] >>",
            null,
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 400] /Rotate 90 >>",
            "<< /Type /Outlines /First 9 0 R /Last 10 0 R /Count 2 >>",
            "<< /Type /Annot /Subtype /Link /Rect [100 700 300 750] /Border [0 0 0] /Dest [5 0 R /Fit] >>",
            "<< /Type /Annot /Subtype /Link /Rect [100 600 300 650] /Border [0 0 0] /A << /S /URI /URI (https://example.com/) >> >>",
            "<< /Title (Start) /Parent 6 0 R /Next 10 0 R /Dest [3 0 R /Fit] /First 11 0 R /Last 11 0 R /Count 1 >>",
            "<< /Title (Turned page) /Parent 6 0 R /Prev 9 0 R /Dest [5 0 R /Fit] >>",
            "<< /Title (Child) /Parent 9 0 R /A << /S /GoTo /D [5 0 R /Fit] >> >>",
        ).mapIndexed { index, body -> body?.toByteArray() ?: stream(content, encryption = null, objectNumber = index + 1) }
        return write(objects, trailerExtra = "")
    }

    fun damaged(): ByteArray = "%PDF-1.7\nthis is not a PDF body\n%%EOF\n".toByteArray()

    private fun build(encryption: Encryption?): ByteArray {
        val content = "1 0 0 rg 100 100 100 100 re f\n".toByteArray()
        val objects = mutableListOf(
            "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(),
            "<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>".toByteArray(),
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >>".toByteArray(),
            stream(content, encryption, objectNumber = 4),
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 400] /Rotate 90 >>".toByteArray(),
        )
        var trailerExtra = ""
        if (encryption != null) {
            objects += encryption.dictionary().toByteArray()
            trailerExtra = " /Encrypt ${objects.size} 0 R /ID [<${hex(Encryption.FILE_ID)}> <${hex(Encryption.FILE_ID)}>]"
        }
        return write(objects, trailerExtra)
    }

    private fun stream(data: ByteArray, encryption: Encryption?, objectNumber: Int): ByteArray {
        val body = encryption?.encrypt(data, objectNumber) ?: data
        val out = ByteArrayOutputStream()
        out.write("<< /Length ${body.size} >>\nstream\n".toByteArray())
        out.write(body)
        out.write("\nendstream".toByteArray())
        return out.toByteArray()
    }

    private fun write(objects: List<ByteArray>, trailerExtra: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("%PDF-1.4\n".toByteArray())
        val offsets = objects.mapIndexed { index, body ->
            val offset = out.size()
            out.write("${index + 1} 0 obj\n".toByteArray())
            out.write(body)
            out.write("\nendobj\n".toByteArray())
            offset
        }
        val xref = out.size()
        val table = StringBuilder("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { table.append("%010d 00000 n \n".format(it)) }
        table.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R$trailerExtra >>\nstartxref\n$xref\n%%EOF\n")
        out.write(table.toString().toByteArray())
        return out.toByteArray()
    }

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    /** PDF 1.4 standard security handler, revision 2 (algorithms 3.1–3.4 of the PDF reference). */
    private class Encryption(userPassword: String, ownerPassword: String) {
        private val owner: ByteArray
        private val user: ByteArray
        private val key: ByteArray

        init {
            val ownerKey = md5(pad(ownerPassword)).copyOf(KEY_LENGTH)
            owner = rc4(ownerKey, pad(userPassword))
            key = md5(pad(userPassword) + owner + PERMISSIONS.littleEndian() + FILE_ID).copyOf(KEY_LENGTH)
            user = rc4(key, PADDING)
        }

        fun dictionary() = "<< /Filter /Standard /V 1 /R 2 /Length 40 /P $PERMISSIONS /O <${hex(owner)}> /U <${hex(user)}> >>"

        fun encrypt(data: ByteArray, objectNumber: Int): ByteArray {
            val salt = byteArrayOf(objectNumber.toByte(), (objectNumber shr 8).toByte(), (objectNumber shr 16).toByte(), 0, 0)
            return rc4(md5(key + salt).copyOf(KEY_LENGTH + 5), data)
        }

        companion object {
            const val KEY_LENGTH = 5
            const val PERMISSIONS = -4
            val FILE_ID = ByteArray(16) { it.toByte() }
            val PADDING = intArrayOf(
                0x28, 0xBF, 0x4E, 0x5E, 0x4E, 0x75, 0x8A, 0x41, 0x64, 0x00, 0x4E, 0x56, 0xFF, 0xFA, 0x01, 0x08,
                0x2E, 0x2E, 0x00, 0xB6, 0xD0, 0x68, 0x3E, 0x80, 0x2F, 0x0C, 0xA9, 0xFE, 0x64, 0x53, 0x69, 0x7A,
            ).map { it.toByte() }.toByteArray()

            fun pad(password: String): ByteArray = (password.toByteArray(Charsets.ISO_8859_1).take(32) + PADDING.toList()).take(32).toByteArray()

            fun md5(data: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(data)

            fun Int.littleEndian() = byteArrayOf(toByte(), (this shr 8).toByte(), (this shr 16).toByte(), (this shr 24).toByte())

            fun rc4(key: ByteArray, data: ByteArray): ByteArray {
                val s = IntArray(256) { it }
                var j = 0
                for (i in 0 until 256) {
                    j = (j + s[i] + (key[i % key.size].toInt() and 0xFF)) and 0xFF
                    s[i] = s[j].also { s[j] = s[i] }
                }
                var i = 0
                j = 0
                return ByteArray(data.size) { n ->
                    i = (i + 1) and 0xFF
                    j = (j + s[i]) and 0xFF
                    s[i] = s[j].also { s[j] = s[i] }
                    (data[n].toInt() xor s[(s[i] + s[j]) and 0xFF]).toByte()
                }
            }

            private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
