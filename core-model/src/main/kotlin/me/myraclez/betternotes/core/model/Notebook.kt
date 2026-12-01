package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/**
 * The `notebook.pb` file of a notebook package. Field numbers are part of the file format:
 * never reuse or renumber them (see docs/decisions/0002).
 */
@Serializable
data class NotebookMeta(
    @ProtoNumber(1) val id: String,
    @ProtoNumber(2) val title: String,
    @ProtoNumber(3) val createdAtMillis: Long,
    @ProtoNumber(4) val modifiedAtMillis: Long,
    @ProtoNumber(5)
    @ProtoType(ProtoIntegerType.FIXED)
    val coverColor: Int,
    @ProtoNumber(6) val favorite: Boolean = false,
    @ProtoNumber(7) val pages: List<PageMeta> = emptyList(),
    /** 0 while the notebook is not in the trash. */
    @ProtoNumber(8) val trashedAtMillis: Long = 0,
    @ProtoNumber(9) val formatVersion: Int = FORMAT_VERSION,
    @ProtoNumber(10) val lastOpenedPageIndex: Int = 0,
    @ProtoNumber(11) val lastOpenedAtMillis: Long = 0,
    /** The folder it is filed in; "" for the top level (decision 0010). */
    @ProtoNumber(12) val folderId: String = Folder.TOP_LEVEL,
    /** Asset name of a picture shown as the cover instead of the color, "" for none (decision 0013, addendum M2-T5). */
    @ProtoNumber(13) val coverImage: String = "",
) {
    val notebookId: NotebookId get() = NotebookId(id)
    val isTrashed: Boolean get() = trashedAtMillis != 0L

    companion object {
        const val FORMAT_VERSION = 1
    }
}

@Serializable
data class PageMeta(
    @ProtoNumber(1) val id: String,
    @ProtoNumber(2) val template: PaperTemplate = PaperTemplate.RULED,
    @ProtoNumber(3) val width: Float = PaperSize.A4.width,
    @ProtoNumber(4) val height: Float = PaperSize.A4.height,
    @ProtoNumber(5)
    @ProtoType(ProtoIntegerType.FIXED)
    val paperColor: Int = PaperColors.CREAM,
    /** Set for pages imported from a PDF (decision 0013); null for paper pages. */
    @ProtoNumber(6) val pdf: PdfBackground? = null,
) {
    val pageId: PageId get() = PageId(id)

    /** Imported from a PDF: the paper template cannot be changed (decision 0013). */
    val isPdfPage: Boolean get() = pdf != null

    /** A new empty page that continues this one: same paper and size, never the PDF background. */
    fun nextPaperPage(): PageMeta = copy(id = PageId.random().value, pdf = null)

    companion object {
        fun new(template: PaperTemplate, size: PaperSize, paperColor: Int) = PageMeta(
            id = PageId.random().value,
            template = template,
            width = size.width,
            height = size.height,
            paperColor = paperColor,
        )

        /** A page showing page `pageIndex` of the PDF `asset`, in the size of that PDF page (decision 0013). */
        fun fromPdf(asset: String, pageIndex: Int, width: Float, height: Float, keepLinks: Boolean = true) = PageMeta(
            id = PageId.random().value,
            template = PaperTemplate.BLANK,
            width = width,
            height = height,
            paperColor = PaperColors.WHITE,
            pdf = PdfBackground(asset, pageIndex, linksOff = !keepLinks),
        )
    }
}

/**
 * The PDF page drawn under a page's content (decision 0013). The PDF itself is the unchanged file `asset` in the
 * package's `assets/` folder.
 */
@Serializable
data class PdfBackground(
    /** `<sha-256>.pdf`. */
    @ProtoNumber(1) val asset: String,
    /** Page in the PDF, counted from 0. */
    @ProtoNumber(2) val pageIndex: Int = 0,
    /**
     * The user turned off "Keep links and outline" at import (M2-T8): taps on this page's PDF links do nothing and
     * the PDF's outline is not shown. Written only when true, so pages from before M2-T8 keep their links.
     */
    @ProtoNumber(3) val linksOff: Boolean = false,
)

/** Cover colors offered in the New notebook dialog (from the design), as ARGB. */
object CoverColors {
    val all: List<Int> = listOf(
        0xFF2E7D4F, 0xFF1F3A2C, 0xFF2C2E30, 0xFF1C4E93, 0xFF162348, 0xFF8FC3B3,
        0xFFE2C44A, 0xFFC96A62, 0xFFD88C5A, 0xFF7EA36F, 0xFFB9A27A, 0xFFECECEA,
    ).map { it.toInt() }
}
