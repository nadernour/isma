package app.isma.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val assets = File("src/main/assets")
private val recitations = File("../../recitation")

val testQuranText = QuranText { path -> assets.resolve(path).inputStream() }

class QuranTextTest {
    private fun phrase(surah: Int, index: Int, verses: IntRange) =
        Phrase("minshawi-1967", surah, index, verses, 1, 1, 0, recitedMs = 1_000, heardMs = 2_000, File(""))

    /** The verses and the stops, as the app gets them with the sound. */
    private fun phrases(reciter: String, surah: Int): List<Phrase> =
        Regex("""\[(\d+), (\d+)]""")
            .findAll(recitations.resolve("$reciter/stops/${"%03d".format(surah)}.json").readText())
            .map { it.groupValues }
            .mapIndexed { index, (_, first, last) -> phrase(surah, index, first.toInt()..last.toInt()) }
            .toList()

    /** The words of the phrases of every surah. */
    private fun wordLines(reciter: String): Map<Int, List<String>> =
        assets.resolve("words/$reciter.txt").readLines()
            .groupBy({ it.substringBefore("|").toInt() }, { it.substringAfter("|") })
            .also { assertEquals((1..114).toList(), it.keys.toList()) }

    @Test
    fun noLetterOfTheQuranIsChanged() = runBlocking {
        val original = assets.resolve("quran/arabic.txt").readLines()
            .filter { it.firstOrNull()?.isDigit() == true }
            .groupBy({ it.substringBefore("|").toInt() }, { it.substringAfterLast("|") })
        assertEquals(6236, original.values.sumOf { it.size })
        for ((surah, verses) in original) {
            val words = testQuranText.surah(testReciter, surah).verses
            val shown = listOf((words[0] + words[1]).joinToString(" ")) + words.drop(2).map { it.joinToString(" ") }
            assertEquals("Surah $surah", verses, shown.map { it.replace('\u00A0', ' ') })
        }
    }

    @Test
    fun everyVerseHasItsTranslation() = runBlocking {
        for (language in listOf("en", "id")) for (surah in 1..114) {
            val text = testQuranText.surah(testReciter, surah, language)
            for (verse in 1..text.verses.lastIndex) {
                val translation = text.translation(verse..verse).text
                assertTrue("$language $surah:$verse", translation.isNotBlank())
                assertFalse("$language $surah:$verse", translation.contains(Regex("""\[\d""")))
            }
        }
    }

    @Test
    fun theTranslationIsInTheLanguageOfTheApp() = runBlocking {
        assertEquals("[All] praise is [due] to Allāh, Lord of the worlds -", testQuranText.surah(testReciter, 1, "en").translation(2..2).text)
        assertEquals("Segala puji bagi Allah, Tuhan semesta alam.", testQuranText.surah(testReciter, 1, "id").translation(2..2).text)
    }

    @Test
    fun footnoteNumbersLeaveNoTrace() = runBlocking {
        suspend fun translation(surah: Int, verse: Int) =
            testQuranText.surah(testReciter, surah, "id").translation(verse..verse).text
        assertTrue(translation(2, 180).contains("secara makruf, (ini adalah)"))
        assertTrue(translation(2, 223).contains("kamu kehendaki. Dan"))
        assertTrue(translation(7, 145).contains("alwāḥ (Taurat)"))
    }

    @Test
    fun everyFootnoteIsAtTheEndOfAWord() = runBlocking {
        for ((language, count) in mapOf("en" to 1904, "id" to 1611)) {
            val footnotes = (1..114).flatMap { surah ->
                val text = testQuranText.surah(testReciter, surah, language)
                (1..text.verses.lastIndex).flatMap { verse ->
                    val translation = text.translation(verse..verse)
                    translation.footnotes.onEachIndexed { index, footnote ->
                        val name = "$language $surah:$verse, footnote ${index + 1}"
                        assertTrue(name, footnote.text.isNotBlank())
                        assertFalse(name, footnote.text.contains(Regex("""\[\d""")))
                        assertFalse(name, translation.text[footnote.place - 1].isWhitespace())
                    }
                }
            }
            assertEquals(language, count, footnotes.size)
        }
    }

    @Test
    fun footnotesAreReadWithTheirPlaces() = runBlocking {
        suspend fun translation(surah: Int, verses: IntRange, language: String) =
            testQuranText.surah(testReciter, surah, language).translation(verses)
        fun Translation.wordsBeforeNumbers() = footnotes.map { text.take(it.place).substringAfterLast(" ") }

        assertEquals(listOf("prayer,", "We"), translation(2, 3..3, "en").wordsBeforeNumbers())
        assertEquals(
            "At its proper times and according to its specified conditions.",
            translation(2, 3..3, "en").footnotes.first().text,
        )
        // In joined verses, the numbers of the second one move with it
        assertEquals(listOf("prayer,", "We"), translation(2, 2..3, "en").wordsBeforeNumbers().takeLast(2))
        // Only al-Fatihah has those of the basmala
        assertEquals(2, translation(1, 1..1, "en").footnotes.size)
        assertEquals(emptyList<Footnote>(), translation(108, 0..0, "en").footnotes)
        // A space before the number, one that is needed, and a footnote of three lines
        assertEquals("alwāḥ", translation(7, 145..145, "id").wordsBeforeNumbers().first())
        val lines = translation(4, 60..60, "id").footnotes.single().text.lines()
        assertEquals(listOf(true, true, true), lines.zip(listOf("Yang", "1.", "2.")) { line, start -> line.startsWith(start) })
    }

    @Test
    fun footnotesNameOthersByTheirVerse() = runBlocking {
        suspend fun footnotes(surah: Int, verse: Int) =
            testQuranText.surah(testReciter, surah, "id").translation(verse..verse).footnotes.map { it.text { "S$it" } }

        assertEquals("Lihat catatan kaki nomor 2 (S2 ayat 26).", footnotes(4, 143).last())
        assertEquals("Lihat catatan kaki nomor 1 (S2 ayat 48), 1 (S4 ayat 85), dan 2 (S4 ayat 85)", footnotes(21, 28).single())
        // This one already names the verses, and only the numbers change
        assertTrue(footnotes(17, 33).any { it.contains("ayat 178 catatan kaki nomor 1, Surah An-Nis\u0101` (4) ayat 92 catatan kaki nomor 2.") })

        val all = (1..114).flatMap { surah ->
            val text = testQuranText.surah(testReciter, surah, "id")
            text.translation(1..text.verses.lastIndex).footnotes
        }
        // None of them still has a number from the whole Quran
        for (footnote in all) {
            val namesOthers = footnote.text.contains(Regex("""nomor \d|no\. \d"""))
            assertEquals(footnote.text, namesOthers, footnote.text { "S$it" } != footnote.text)
        }
    }

    @Test
    fun everyReciterRecitesEveryWord() = runBlocking {
        for (reciter in reciters) for ((surah, lines) in wordLines(reciter.id)) {
            val text = testQuranText.surah(reciter.id, surah)
            val phrases = phrases(reciter.id, surah)
            assertEquals("${reciter.id} $surah", phrases.size, lines.size)

            val places = text.verses.flatMapIndexed { verse, words -> words.indices.map { listOf(verse, it) } }
            var last = if (phrases.first().verses.first == 0) -1 else text.verses[0].size - 1
            lines.map { line -> line.split(" ").map(String::toInt) }.forEachIndexed { index, line ->
                val name = "${reciter.id} $surah, phrase $index"
                val (from, to) = line.chunked(2).map(places::indexOf)
                assertTrue("$name leaves out words", from in 0..last + 1)
                assertTrue("$name doesn't go on", to > last && to >= from)
                assertEquals(name, phrases[index].verses, line[0]..line[2])
                last = to
            }
            assertEquals("${reciter.id} $surah ends too early", places.lastIndex, last)
        }
    }

    @Test
    fun aVerseEndsWithItsNumber() = runBlocking {
        val text = testQuranText.surah(testReciter, 112)
        val lines = assets.resolve("quran/arabic.txt").readLines()
        assertEquals("${lines.first { it.startsWith("112|2|") }.drop(6)} \u06DD\u0662", text.arabic(phrase(112, 99, 2..2)))
        assertEquals(lines.first().drop(4), text.arabic(phrase(112, 99, 0..0)))
    }

    @Test
    fun theTranslationMovesWithTheRecitation() = runBlocking {
        val text = testQuranText.surah(testReciter, 112)
        assertEquals(0f, text.recited(phrase(112, 99, 1..2), 0f))
        assertEquals(0.5f, text.recited(phrase(112, 99, 1..2), 0.5f))
        assertEquals(1f, text.recited(phrase(112, 99, 1..2), 1f))
    }

    private companion object {
        val testReciter = reciters.first().id
    }
}
