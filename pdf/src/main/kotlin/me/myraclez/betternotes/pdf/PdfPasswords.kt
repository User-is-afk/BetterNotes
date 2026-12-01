package me.myraclez.betternotes.pdf

import java.util.concurrent.ConcurrentHashMap

/**
 * Passwords of protected PDFs, kept in memory for this app session only and never written anywhere (decision 0013).
 * Keyed by the PDF's asset name, which is the SHA-256 of its bytes, so a password entered at import also opens the
 * same PDF in every notebook until the app process ends.
 */
class PdfPasswords {
    private val passwords = ConcurrentHashMap<String, String>()

    operator fun get(asset: String): String? = passwords[asset]

    fun remember(asset: String, password: String) {
        passwords[asset] = password
    }
}
