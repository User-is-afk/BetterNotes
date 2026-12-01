package me.myraclez.betternotes.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PdfPasswordsTest {
    @Test
    fun remembersPasswordsPerPdf() {
        val passwords = PdfPasswords()
        assertNull(passwords["a.pdf"])

        passwords.remember("a.pdf", "one")
        passwords.remember("a.pdf", "two")

        assertEquals("two", passwords["a.pdf"])
        assertNull(passwords["b.pdf"])
    }
}
