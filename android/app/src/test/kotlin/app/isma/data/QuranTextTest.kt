package app.isma.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val assets = File("../../app_data/assets")
private val recitations = File("../../app_data/recitation")

val testQuranText = QuranText({ { surah -> "S$surah" } }) { path -> assets.resolve(path).inputStream() }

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
    fun arabicReadsNoTranslation() = runBlocking {
        val opened = mutableListOf<String>()
        val quranText = QuranText({ { "" } }) { path ->
            opened += path
            assets.resolve(path).inputStream()
        }
        assertFalse(quranText.surah(testReciter, 1, "ar").hasTranslation)
        assertEquals(listOf("quran/arabic.txt", "words/$testReciter.txt"), opened)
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

    private suspend fun footnotes(language: String, surah: Int, verse: Int) =
        testQuranText.surah(testReciter, surah, language).translation(verse..verse).footnotes

    private suspend fun allFootnotes(language: String) = (1..114).flatMap { surah ->
        val text = testQuranText.surah(testReciter, surah, language)
        (1..text.verses.lastIndex).flatMap { text.translation(it..it).footnotes }
    }

    /** The places and the numbers of the footnotes that this one quotes, like "2:19 [1]". */
    private fun Footnote.quoted() =
        quotes.map { (place, translation) -> "${place.surah}:${place.verse} ${translation.footnotes.map { it.number }}" }

    @Test
    fun indonesianFootnotesNameOthersByTheirVerse() = runBlocking {
        suspend fun texts(surah: Int, verse: Int) = footnotes("id", surah, verse).map { it.text }

        assertEquals("Lihat catatan kaki nomor 2 (S2 ayat 26).", texts(4, 143).last())
        assertEquals("Lihat catatan kaki nomor 1 (S2 ayat 48), 1 (S4 ayat 85), dan 2 (S4 ayat 85)", texts(21, 28).single())
        // This one already names the verses, and only the numbers change
        assertTrue(texts(17, 33).any { it.contains("ayat 178 catatan kaki nomor 1, Surah An-Nis\u0101` (4) ayat 92 catatan kaki nomor 2.") })
    }

    @Test
    fun footnotesQuoteTheVersesThatTheyReferTo() = runBlocking {
        suspend fun quoted(language: String, surah: Int, verse: Int) = footnotes(language, surah, verse).map { it.quoted() }

        // "See footnote to 2:19."
        assertEquals(listOf("2:19 [1]"), quoted("en", 2, 29).first())
        // "See footnotes to 2:19 and 7:54."
        assertEquals(listOf("2:19 [1]", "7:54 [1]"), quoted("en", 10, 3).first())
        // "Refer to footnote of 2:37." Both are about the word "Repentance"
        assertEquals(listOf("2:37 [2]"), quoted("en", 110, 3).single())
        // "Refer to footnotes of 6:18."
        assertEquals(listOf("6:18 [1, 2]"), quoted("en", 11, 1).last())
        // "See footnote to verse 40." and "See previous footnote."
        assertEquals(listOf("6:40 [1]"), quoted("en", 6, 46).first())
        assertEquals(listOf("2:196 [4]"), quoted("en", 2, 197).first())
        // The translators refer to 3:5, which has no footnote
        assertEquals(emptyList<String>(), quoted("en", 14, 47).last())

        assertEquals(listOf("2:26 [2]"), quoted("id", 4, 143).last())
        assertEquals(listOf("2:48 [1]", "4:85 [1, 2]"), quoted("id", 21, 28).single())
        // "Surah Al-Anbiy\u0101` (21) ayat 92" and "ayat 75 surah ini"
        assertEquals(listOf("21:92 [1]"), quoted("id", 23, 52).last())
        assertEquals(listOf("23:75 [1, 2]"), quoted("id", 23, 76).single())

        val quote = footnotes("en", 110, 3).single().quotes.single()
        assertTrue(quote.translation.text.startsWith("Then Adam received from his Lord [some] words, and"))
        assertTrue(quote.translation.footnotes.first().text.startsWith("Literally, He who perpetually returns"))
    }

    @Test
    fun englishFootnotesNameTheSurahsThatTheyReferTo() = runBlocking {
        suspend fun texts(surah: Int, verse: Int) = footnotes("en", surah, verse).map { it.text }

        assertEquals("See footnotes to S2\u00A02:19 and S7\u00A07:54.", texts(10, 3).first())
        assertEquals("See footnote to verse 40.", texts(6, 46).first())
        // Only where it refers to a footnote
        assertTrue(texts(6, 103).first().endsWith("See 75:22-23."))
    }

    @Test
    fun oneEnglishFootnoteIsMeantExceptWhereTheWordsDiffer() = runBlocking {
        val unclear = allFootnotes("en").filter { footnote ->
            Regex("footnote\\b").containsMatchIn(footnote.text) && footnote.quotes.any { it.translation.footnotes.size > 1 }
        }
        assertEquals(
            listOf(
                "See footnote to S14\u00A014:16.",
                "See footnote to S38\u00A038:1.",
                "i.e., the eastern horizon, where the sun rises. See footnote to S53\u00A053:6.",
            ),
            unclear.map { it.text },
        )
    }

    /** The first footnote of 38:1 refers to 2:1, which isn't what 50:1 is about. */
    @Test
    fun quotedFootnotesQuoteNoOthers() = runBlocking {
        val quote = footnotes("en", 50, 1).last().quotes.single()
        assertEquals("See footnote to S2\u00A02:1.", quote.translation.footnotes.first().text)
        assertTrue(quote.translation.footnotes.all { it.quotes.isEmpty() })
    }

    @Test
    fun everyQuoteExplainsSomething() = runBlocking {
        val onlyRefers = Regex("(See|Refer to|Lihat)[^.]*(footnote|catatan kaki)[^.]*\\.?")
        for (language in listOf("en", "id")) {
            val quotes = allFootnotes(language).flatMap { it.quotes }
            assertTrue(quotes.size > 100)
            assertEquals(emptyList<Quote>(), quotes.filter { quote -> quote.translation.footnotes.all { onlyRefers.matches(it.text) } })
        }
    }

    @Test
    fun everyFootnoteThatRefersToOthersQuotesThem() = runBlocking {
        val withoutQuotes = mapOf("en" to "footnote", "id" to "(catatan kaki|nomor|no\\.) (surah|ayat|\\d)").mapValues { (language, reference) ->
            val refersToOthers = Regex(reference, RegexOption.IGNORE_CASE)
            allFootnotes(language).filter { refersToOthers.containsMatchIn(it.text) != it.quotes.isNotEmpty() }.map { it.text }
        }
        val missing = "Refer to footnote for S3\u00A03:5."
        assertEquals(mapOf("en" to listOf(missing, missing), "id" to emptyList()), withoutQuotes)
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

    /** What the app shows while the sheikh recites: every part of the verse once, in order. */
    private suspend fun meanings(surah: Int, verse: Int, reciter: String = testReciter, language: String = "en"): List<Translation> {
        val text = testQuranText.surah(reciter, surah, language)
        return phrases(reciter, surah).filter { it.verses == verse..verse }.map(text::meaning)
    }

    @Test
    fun onlyTheMeaningOfTheRecitedPartIsShown() = runBlocking {
        assertEquals(
            listOf(
                "Allāh has set a seal upon their hearts and upon their hearing,",
                "and over their vision is a veil. And for them is a great punishment.",
            ),
            meanings(2, 7).map { it.text },
        )
        // The number of the footnote stays the same as in the whole verse
        assertEquals(listOf(emptyList(), listOf("veil.")), meanings(2, 7).map { part -> part.footnotes.map { part.text.take(it.place).substringAfterLast(" ") } })
        assertEquals(
            listOf(
                "Allah telah mengunci mati hati dan pendengaran mereka,",
                "dan penglihatan mereka ditutup. Dan bagi mereka siksa yang amat berat.",
            ),
            meanings(2, 7, language = "id").map { it.text },
        )
    }

    /** Through the whole surah, because a sheikh can join the last part of a verse to the next one. */
    @Test
    fun thePartsTogetherHaveTheWholeTranslation() = runBlocking {
        for (language in listOf("en", "id")) for (reciter in reciters) for (surah in 1..114) {
            val text = testQuranText.surah(reciter.id, surah, language)
            val phrases = phrases(reciter.id, surah)
            val whole = text.translation(phrases.first().verses.first..text.verses.lastIndex)
            val shownNotes = mutableSetOf<Int>()
            var start = 0
            var end = 0
            for (phrase in phrases) {
                val part = text.meaning(phrase)
                val name = "$language ${reciter.id} $surah:${phrase.verses}: ${part.text}"
                // He can repeat some words, but never goes back further than the part before
                start = whole.text.indexOf(part.text, start)
                assertTrue("$name isn't in the translation", part.text.isNotBlank() && start >= 0)
                // Only the space between two parts may be left out
                assertTrue("$name leaves out words before it", start <= end + 1)
                end = maxOf(end, start + part.text.length)
                for (footnote in part.footnotes) {
                    assertEquals(name, text.translation(phrase.verses).footnotes[footnote.number - 1].text, footnote.text)
                    shownNotes += start + footnote.place
                }
                assertTrue(name, text.recited(phrase, 0f) >= 0f && text.recited(phrase, 1f) <= 1f)
            }
            assertEquals("$language ${reciter.id} $surah", whole.text.length, end)
            assertEquals("$language ${reciter.id} $surah", whole.footnotes.map { it.place }, shownNotes.toList())
        }
    }

    private companion object {
        val testReciter = reciters.first().id
    }
}
