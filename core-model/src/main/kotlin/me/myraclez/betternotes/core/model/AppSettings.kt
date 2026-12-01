package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/** Every user setting, stored as `settings.pb`. Field numbers are part of the file format. */
@Serializable
data class AppSettings(
    @ProtoNumber(1)
    @ProtoType(ProtoIntegerType.FIXED)
    val primaryColor: Int = ThemeColors.DEFAULT_PRIMARY,
    @ProtoNumber(2)
    @ProtoType(ProtoIntegerType.FIXED)
    val accentColor: Int = ThemeColors.DEFAULT_ACCENT,
    /** Open question 2: about 0.8 s, cold starts only. */
    @ProtoNumber(3) val startAnimation: Boolean = true,
    @ProtoNumber(4) val fingerDraws: Boolean = true,
    @ProtoNumber(5) val eraserMode: EraserMode = EraserMode.STROKE,
    @ProtoNumber(6) val eraseHighlighterOnly: Boolean = false,
    @ProtoNumber(7) val defaultTemplate: PaperTemplate = PaperTemplate.RULED,
    @ProtoNumber(8)
    @ProtoType(ProtoIntegerType.FIXED)
    val defaultPaperColor: Int = PaperColors.CREAM,
    @ProtoNumber(9) val defaultPaperSize: String = PaperSize.A4.name,
    @ProtoNumber(10) val pen: SavedPen = SavedPen.from(PenStyle.DEFAULT_PEN),
    @ProtoNumber(11) val highlighter: SavedPen = SavedPen.from(PenStyle.DEFAULT_HIGHLIGHTER),
    @ProtoNumber(12) val librarySort: LibrarySort = LibrarySort.DATE,
    @ProtoNumber(13) val stylusButtonErases: Boolean = true,
) {
    val paperSize: PaperSize get() = PaperSize.entries.firstOrNull { it.name == defaultPaperSize } ?: PaperSize.A4
}

@Serializable
data class SavedPen(
    @ProtoNumber(1) val brush: BrushKind,
    @ProtoNumber(2)
    @ProtoType(ProtoIntegerType.FIXED)
    val color: Int,
    @ProtoNumber(3) val width: StrokeWidth,
) {
    fun toStyle() = PenStyle(brush, color, width)

    companion object {
        fun from(style: PenStyle) = SavedPen(style.brush, style.color, style.width)
    }
}

@Serializable
enum class LibrarySort {
    @ProtoNumber(0)
    DATE,

    @ProtoNumber(1)
    NAME,

    @ProtoNumber(2)
    CREATED,
}

/** Primary and accent choices from docs/design/README.md. */
object ThemeColors {
    const val DEFAULT_PRIMARY: Int = 0xFF2E7D4F.toInt()
    const val DEFAULT_ACCENT: Int = 0xFFD9A93A.toInt()

    val primaryChoices: List<Int> = listOf(
        0xFF2E7D4F, 0xFF3B6E3A, 0xFF1F6E5C, 0xFF5B7A2E, 0xFF2A5D8F, 0xFF4A4FA3, 0xFF7A3E7A, 0xFFA2482E, 0xFF4A4A4A,
    ).map { it.toInt() }

    val accentChoices: List<Int> = listOf(0xFFD9A93A, 0xFFE06C5A, 0xFF7FB3E8, 0xFFA6C94A, 0xFFB9B9B9).map { it.toInt() }
}
