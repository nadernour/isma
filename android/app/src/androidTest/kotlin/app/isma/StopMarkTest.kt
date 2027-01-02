package app.isma

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextPainter
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import app.isma.data.reciters
import app.isma.ui.ArabicStyle
import app.isma.ui.arabicAsDrawn
import app.isma.ui.withStopMarksBesideTheirWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Rule

private val WordWithMark = Regex("""\S+\u00A0([\u06D6-\u06DC])""")

/** Checks that a sign for stopping is seen beside its own word, and not in the line above. */
class StopMarkTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var measurer: TextMeasurer
    private lateinit var density: Density

    @Test
    fun everyMarkIsBesideItsOwnWord() {
        compose.setContent {
            measurer = rememberTextMeasurer(cacheSize = 0)
            density = LocalDensity.current
        }
        compose.waitForIdle()
        val words = wordsWithMarks()
        // Only the space changes, and never a letter or a sign
        assertEquals(words, words.map { withStopMarksBesideTheirWords(it).text.replace("\u00A0\u00A0", "\u00A0") })
        assertEquals(7, words.map { it.last() }.toSet().size)

        val wrong = words.mapNotNull { word -> problem(word)?.let { "$word: $it" } }

        assertTrue(wrong.isEmpty(), "${wrong.size} of ${words.size}: ${wrong.take(20)}")
    }

    /** The signs of the madd above Alif Lam Mim need room, and no other word of the Quran changes. */
    @Test
    fun onlyAlifLamMimGetsALineBetweenItsLetters() {
        val changed = runBlocking {
            (1..114).filter { surah ->
                testApp.container.quranText.surah(reciters.first().id, surah).verses.any { verse ->
                    val text = verse.joinToString(" ")
                    arabicAsDrawn(text).text != withStopMarksBesideTheirWords(text).text
                }
            }
        }
        assertEquals(listOf(2, 3, 29, 30, 31, 32), changed)
        assertEquals("\u0627\u0644\u0653\u0640\u0645\u0653 \u06DD\u0661", arabicAsDrawn("\u0627\u0644\u0653\u0645\u0653 \u06DD\u0661").text)
    }

    /** One word for each end of a word and each mark, because only the end is near the mark. */
    private fun wordsWithMarks(): List<String> = runBlocking {
        (1..114).flatMap { testApp.container.quranText.surah(reciters.first().id, it).verses.flatten() }
            .filter { WordWithMark.matches(it) }
            .distinctBy { it.takeLast(5) }
    }

    /** Draws the word below another line, once without its mark and once only the mark. */
    private fun problem(word: String): String? {
        val text = "\u0628\n$word"
        val shown = withStopMarksBesideTheirWords(text)
        val markAt = shown.text.lastIndex
        val visible = SpanStyle(color = Color.Black)
        val hidden = SpanStyle(color = Color.Transparent)
        fun layout(wordStyle: SpanStyle, markStyle: SpanStyle): TextLayoutResult {
            val colored = AnnotatedString.Builder(shown).apply {
                addStyle(wordStyle, 0, markAt - 1)
                addStyle(markStyle, markAt - 1, markAt + 1)
            }.toAnnotatedString()
            val style = ArabicStyle.copy(fontSize = 30.sp)
            return measurer.measure(colored, style, constraints = Constraints.fixedWidth(900), density = density)
        }
        val layout = layout(hidden, visible)
        val mark = ink(layout)
        val letters = ink(layout(visible, hidden))
        if (mark.isEmpty()) return "the mark is missing"
        val width = layout.size.width
        val em = with(density) { 30.sp.toPx() }
        val highest = mark.min() / width
        val lowest = mark.max() / width
        val baseline = layout.getLineBaseline(1)
        return when {
            mark.any(letters::contains) -> "the mark touches the letters"
            highest < layout.getLineTop(1) -> "the mark is in the line above"
            baseline - highest > MOST_ABOVE * em -> "the mark is ${(baseline - highest) / em} em high"
            lowest > baseline + em / 4 -> "the mark is too low"
            else -> null
        }
    }

    /** The places of all pixels that are drawn. */
    private fun ink(layout: TextLayoutResult): Set<Int> {
        val (width, height) = layout.size
        val image = ImageBitmap(width, height)
        TextPainter.paint(Canvas(image), layout)
        val pixels = IntArray(width * height)
        image.asAndroidBitmap().getPixels(pixels, 0, width, 0, 0, width, height)
        return pixels.indices.filterTo(HashSet()) { pixels[it] ushr 24 > 127 }
    }

    private companion object {
        /** The letter Alif is about 0.8 em high. */
        const val MOST_ABOVE = 1.1f
    }
}
