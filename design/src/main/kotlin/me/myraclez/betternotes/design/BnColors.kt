package me.myraclez.betternotes.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Every color in the app. Fixed tokens come from docs/design/README.md; the others are derived from the
 * user's primary color with the same formulas as the design files, so a new primary recolors everything.
 */
@Immutable
data class BnColors(
    val primary: Color,
    val accent: Color,
) {
    val bgLibrary = Color(0xFF141414)
    val bgSidebar = Color(0xFF1B1B1B)
    val bgCanvas = Color(0xFF1E1E1E)
    val bgGroup = Color(0xFF232323)
    val bgMenu = Color(0xFF2A2A2A)
    val bgDialogSide = Color(0xFF1E1E1E)
    val bgDialogMain = Color(0xFF262626)
    val bgInput = Color(0xFF2A2A2A)
    val bgTabStrip = Color(0xFF050505)
    val bgPill = Color(0xFF1F1F1F)
    val divider = Color(0xFF2E2E2E)
    val dividerSoft = Color(0xFF262626)
    val menuDivider = Color(0xFF3A3A3A)
    val border = Color(0xFF333333)
    val controlOff = Color(0xFF3A3A3A)
    val text = Color(0xFFF2F2F2)
    val textSoft = Color(0xFFE6E6E6)
    val textDim = Color(0xFFD0D0D0)
    val textMuted = Color(0xFF9A9A9A)
    val textQuiet = Color(0xFF8A8A8A)
    val textDisabled = Color(0xFF6A6A6A)
    val danger = Color(0xFFE5574F)
    val scrim = Color(0x8C000000)
    val paper = Color(0xFFF8F7EE)
    val paperRule = Color(0xFFDEDCCD)
    val white = Color.White

    val tabBar: Color = mix(primary, Color.Black, 0.5f)
    val toolbar: Color = mix(primary, Color.Black, 0.3f)
    val navActive: Color = mix(primary, Color(0xFF1B1B1B), 0.3f)
    val toolSelected: Color = mix(primary, Color.White, 0.78f)
    val toolSelectedFg: Color = mix(primary, Color.Black, 0.6f)
    val subSelected: Color = mix(primary, Color(0xFF2A2A2A), 0.35f)
    val link: Color = mix(primary, Color.White, 0.4f)
    val searchHighlight: Color = link.copy(alpha = 0.34f)

    companion object {
        val Default = BnColors(primary = Color(0xFF2E7D4F), accent = Color(0xFFD9A93A))

        /** Linear blend from a to b by t, like the design files' mix(). */
        fun mix(a: Color, b: Color, t: Float): Color = lerp(a, b, t)

        /** The lighter band on a notebook cover. */
        fun coverBand(cover: Color): Color = mix(cover, Color.White, 0.35f)

        fun isLight(color: Color): Boolean = (color.red * 0.299f + color.green * 0.587f + color.blue * 0.114f) > 0.6f
    }
}
