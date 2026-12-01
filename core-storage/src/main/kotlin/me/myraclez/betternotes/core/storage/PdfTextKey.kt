package me.myraclez.betternotes.core.storage

import me.myraclez.betternotes.core.model.PdfBackground

/** Identity of the embedded text of an immutable PDF asset's source page. */
data class PdfTextKey(val asset: String, val pageIndex: Int) {
    init {
        require(valid(asset, pageIndex)) { "Invalid PDF text cache key" }
    }

    internal val stamp: String get() = "$CACHE_VERSION:$asset:$pageIndex"

    companion object {
        internal const val CACHE_VERSION = 1
        private val assetName = Regex("[a-f0-9]{64}\\.pdf")

        private fun valid(asset: String, pageIndex: Int) = pageIndex >= 0 && assetName.matches(asset)

        internal fun of(pdf: PdfBackground?): PdfTextKey? =
            if (pdf != null && valid(pdf.asset, pdf.pageIndex)) PdfTextKey(pdf.asset, pdf.pageIndex) else null
    }
}
