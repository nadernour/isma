package app.isma.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

class ChosenVersesTest {
    /** From 1 for the same brightness to 21 for black and white. */
    private fun contrast(one: Color, other: Color): Float {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun versesBetweenTheFirstAndTheLastAreEasyToSee() {
        for (colors in listOf(lightColors, darkColors, blackColors)) {
            val between = colors.betweenChosen
            assertTrue(between.blue > between.red, "It isn't blue")
            assertTrue(contrast(between, colors.surfaceBright) > 1.5f, "It looks like a verse that isn't chosen")
            assertTrue(contrast(between, colors.primary) > 3f, "It looks like the first and the last verse")
            assertTrue(contrast(between, colors.onPrimaryContainer) > 4.5f, "The number is hard to read")
        }
    }
}
