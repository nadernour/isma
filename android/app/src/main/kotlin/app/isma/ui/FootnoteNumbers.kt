package app.isma.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import app.isma.data.Translation

/** Invisible, and keeps a number on the line of the word before it. */
private const val WORD_JOINER = '\u2060'

/** Compared with the letters of the translation. */
private val NumberSize = 0.6.em
private const val NUMBER_SHIFT = 0.38f
private const val NUMBER_MIDDLE = 0.57f

/**
 * The text with the numbers of its footnotes. They are small and high, and never start a line.
 *
 * @param onClick gets the index of a footnote. A screen reader can open it too, because its number is a link.
 * Without it, the numbers are only labels.
 */
fun withFootnoteNumbers(
    translation: Translation,
    color: Color,
    onClick: ((index: Int) -> Unit)? = null,
): AnnotatedString = buildAnnotatedString {
    val style = SpanStyle(
        color = color,
        fontSize = NumberSize,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.em, // One digit is narrower than its round background
        baselineShift = BaselineShift(NUMBER_SHIFT),
    )
    var end = 0
    translation.footnotes.forEachIndexed { index, footnote ->
        append(translation.text, end, footnote.place)
        if (onClick == null) {
            withStyle(style) { append("$WORD_JOINER${footnote.number}") }
        } else {
            withLink(LinkAnnotation.Clickable("footnote", TextLinkStyles(style)) { onClick(index) }) {
                append("\u00A0${footnote.number}\u00A0") // Room for its round background
            }
        }
        end = footnote.place
    }
    append(translation.text, end, translation.text.length)
}

fun DrawScope.drawFootnoteBackgrounds(layout: TextLayoutResult, color: Color) {
    for (number in footnoteBackgrounds(layout)) {
        drawRoundRect(color, number.topLeft, number.size, CornerRadius(number.height / 2))
    }
}

/** A finger can't hit the small number exactly. Returns the index of the nearest one, if it is near enough. */
fun footnoteNear(tap: Offset, layout: TextLayoutResult, reach: Float): Int? =
    footnoteBackgrounds(layout)
        .map { (tap - Offset(tap.x.coerceIn(it.left, it.right), tap.y.coerceIn(it.top, it.bottom))).getDistance() }
        .withIndex()
        .minByOrNull { it.value }
        ?.takeIf { it.value <= reach }
        ?.index

/** The round backgrounds of the numbers that can be pressed. */
private fun footnoteBackgrounds(layout: TextLayoutResult): List<Rect> {
    val text = layout.layoutInput.text
    val letters = with(layout.layoutInput.density) { layout.layoutInput.style.fontSize.toPx() }
    val height = letters * NumberSize.value * 1.35f
    return text.getLinkAnnotations(0, text.length).map { number ->
        val left = layout.getBoundingBox(number.start).left
        val right = layout.getBoundingBox(number.end - 1).right
        val middle = layout.getLineBaseline(layout.getLineForOffset(number.start)) - letters * NUMBER_MIDDLE
        val width = maxOf(right - left, height) // One digit has a circle
        Rect(Offset((left + right - width) / 2, middle - height / 2), Size(width, height))
    }
}
