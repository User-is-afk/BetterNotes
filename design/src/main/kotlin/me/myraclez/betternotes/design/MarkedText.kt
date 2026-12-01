package me.myraclez.betternotes.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

fun markedText(text: String, startMarker: Char, endMarker: Char, highlight: Color) = buildAnnotatedString {
    var start = -1
    for (character in text) {
        when (character) {
            startMarker -> start = length
            endMarker -> if (start >= 0) {
                addStyle(SpanStyle(color = highlight, fontWeight = BnType.button.fontWeight), start, length)
                start = -1
            }
            else -> append(character)
        }
    }
}
