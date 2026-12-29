package app.isma.data

import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WORDS_IN_BASMALA = 4
private const val INDONESIAN = "indonesian.txt"

/** Marks such as the one for a possible stop have a space before them, but belong to that word. */
private val SpaceBeforeMark = Regex(" (?=[\u06D6-\u06ED])")

/** The number of a footnote in the translation, like [138] or [138 b], and a space before it that isn't needed. */
private val FootnoteNumber = Regex(""" \[\d+( b)?](?![\p{L}(])|\[\d+( b)?]""")

/** How the text of a footnote starts, like "[138] " or "[138]. ". */
private val FootnoteStart = Regex("""\[(\d+(?: b)?)]\.? """)

/** An Indonesian footnote names others by their number in the whole Quran, like "catatan kaki nomor 46, 325, dan 326". */
private val References = Regex("""(?:nomor|no\.) (\d+(?:(?:,? dan |, )\d+)*)""")
private val Digits = Regex("""\d+""")

/** @property place where its number belongs in the text of the translation. */
data class Footnote(val text: String, val place: Int, private val references: List<FootnoteReference> = emptyList()) {
    /** The text, with the numbers of other footnotes as the app counts them: "nomor 2 (Al-Baqarah ayat 26)". */
    fun text(surahName: (Int) -> String): String = buildString {
        var end = 0
        for (reference in references) {
            append(this@Footnote.text, end, reference.digits.first)
            append(reference.number)
            // Some already say it in their own words
            val namesVerse = this@Footnote.text.take(reference.digits.first).contains("ayat ${reference.verse} ")
            if (!namesVerse) append(" (${surahName(reference.surah)} ayat ${reference.verse})")
            end = reference.digits.last + 1
        }
        append(this@Footnote.text, end, this@Footnote.text.length)
    }
}

/** @property digits where the text of a footnote names the other one, which is the [number]th of its verse. */
data class FootnoteReference(val digits: IntRange, val surah: Int, val verse: Int, val number: Int)

/**
 * @property text without the numbers of the footnotes. The translators count them through the whole
 * Quran, up to 2017. The app counts those of a verse from 1.
 */
data class Translation(val text: String, val footnotes: List<Footnote>)

/** A word of the Quran: the number of its verse, or 0 for the basmala, and its place in it from 0. */
data class WordPlace(val verse: Int, val word: Int)

data class WordSpan(val first: WordPlace, val last: WordPlace)

/** The text of a surah, and which words every phrase of a reciter has. */
class SurahText(
    /** The words of every verse. The first one is the basmala before the surah, as verse 0. */
    val verses: List<List<String>>,
    private val translations: List<Translation>,
    private val phrases: List<WordSpan>,
) {
    /** What the sheikh recites in this phrase, exactly as it is written in the Mushaf. */
    fun arabic(phrase: Phrase): String {
        val span = span(phrase)
        return (span.first.verse..span.last.verse).joinToString(" ") { verse ->
            val words = verses[verse]
            val from = if (verse == span.first.verse) span.first.word else 0
            val to = if (verse == span.last.verse) span.last.word else words.lastIndex
            val isEnd = verse > 0 && to == words.lastIndex
            words.subList(from, to + 1).joinToString(" ") + if (isEnd) " ${endOfVerse(verse)}" else ""
        }
    }

    /** A download that doesn't fit the list, which should never happen, still shows the right verses. */
    private fun span(phrase: Phrase): WordSpan {
        val (first, last) = phrase.verses.first to phrase.verses.last
        // One published part of al-Husary (40:33) wrongly names the verse before it too
        return phrases.getOrNull(phrase.index)
            ?.takeIf { it.first.verse in phrase.verses && it.last.verse == last }
            ?: WordSpan(WordPlace(first, 0), WordPlace(last, verses[last].lastIndex))
    }

    /** The translation of whole verses, because he can join two of them. */
    fun translation(verses: IntRange): Translation =
        verses.map(translations::get).reduce { before, next ->
            val start = before.text.length + 1
            Translation(
                text = "${before.text} ${next.text}",
                footnotes = before.footnotes + next.footnotes.map { it.copy(place = start + it.place) },
            )
        }

    /** How much of the verses has been recited, from 0 to 1, after this part of the phrase. */
    fun recited(phrase: Phrase, progress: Float): Float {
        val span = span(phrase)
        fun wordsBefore(place: WordPlace) =
            (phrase.verses.first..<place.verse).sumOf { verses[it].size } + place.word
        val start = wordsBefore(span.first)
        val end = wordsBefore(span.last) + 1
        return (start + (end - start) * progress) / phrase.verses.sumOf { verses[it].size }
    }
}

/** The sign that ends a verse, around its number. */
private fun endOfVerse(verse: Int): String =
    "\u06DD" + verse.toString().map { '\u0660' + (it - '0') }.joinToString("")

/** Reads the texts that come with the app. [openAsset] opens one of its files. */
class QuranText(private val openAsset: (path: String) -> InputStream) {
    /** The surah, the verse and the number in it of every Indonesian footnote, by its number in the whole Quran. */
    private val indonesianFootnotes: Map<String, Triple<Int, Int, Int>> by lazy {
        openAsset("quran/$INDONESIAN").bufferedReader().useLines { lines ->
            lines.filter { it.first().isDigit() }
                .map { it.split("|", limit = 3) }
                .groupBy({ (surah, verse) -> surah.toInt() to verse.toInt() }, { (_, _, text) -> text })
                .flatMap { (place, texts) ->
                    texts.drop(1).flatMap(FootnoteStart::findAll)
                        .mapIndexed { index, start -> start.groupValues[1] to Triple(place.first, place.second, index + 1) }
                }
                .toMap()
        }
    }

    /** @param language of the translation. Arabic needs none, and gets the English one. */
    suspend fun surah(reciter: String, surah: Int, language: String = "en"): SurahText =
        withContext(Dispatchers.IO) {
            val translation = if (language == "id") INDONESIAN else "english.txt"
            SurahText(readVerses(surah), readTranslations(translation, surah), readPhrases(reciter, surah))
        }

    private fun readVerses(surah: Int): List<List<String>> {
        val verses = readVerseLines("arabic.txt", surah).map { (_, text) ->
            text.replace(SpaceBeforeMark, "\u00A0").split(" ")
        }
        // The text has the basmala before the first verse, except where it is a verse or isn't recited
        return if (surah == 1 || surah == 9) {
            listOf(emptyList<String>()) + verses
        } else {
            val first = verses.first()
            listOf(first.take(WORDS_IN_BASMALA), first.drop(WORDS_IN_BASMALA)) + verses.drop(1)
        }
    }

    private fun readTranslations(file: String, surah: Int): List<Translation> {
        // Without its footnotes, which are about al-Fatihah, where it is a verse
        val basmala = readVerseLines(file, 1).take(1)
        val verses = readVerseLines(file, surah).groupBy { (verse, _) -> verse }.values
        return (listOf(basmala) + verses).map { lines -> translation(lines.map { (_, text) -> text }) }
    }

    /** The first line of a verse is its text, and the others are the footnotes. Some have several lines. */
    private fun translation(lines: List<String>): Translation {
        val notes = lines.drop(1).joinToString("\n")
        val starts = FootnoteStart.findAll(notes).toList()
        val ends = starts.drop(1).map { it.range.first } + notes.length
        val text = StringBuilder()
        var end = 0
        val places = FootnoteNumber.findAll(lines.first()).map { number ->
            text.append(lines.first(), end, number.range.first)
            end = number.range.last + 1
            // The number belongs to the word before it, also when the space between them is needed
            if (text.last() == ' ') text.lastIndex else text.length
        }.toList()
        text.append(lines.first(), end, lines.first().length)
        val footnotes = starts.mapIndexed { index, start ->
            val note = notes.substring(start.range.last + 1, ends[index]).trim()
            Footnote(note, places[index], references(note))
        }
        return Translation(text.toString(), footnotes)
    }

    private fun references(note: String): List<FootnoteReference> =
        References.findAll(note).flatMap { Digits.findAll(note.take(it.range.last + 1), it.groups[1]!!.range.first) }
            .map { digits ->
                val (surah, verse, number) = indonesianFootnotes.getValue(digits.value)
                FootnoteReference(digits.range, surah, verse, number)
            }
            .toList()

    /** Returns the number and the text of every verse. */
    private fun readVerseLines(file: String, surah: Int): List<Pair<Int, String>> =
        readLines("quran/$file", surah).map { line ->
            val (verse, text) = line.split("|", limit = 2)
            verse.toInt() to text
        }

    private fun readPhrases(reciter: String, surah: Int): List<WordSpan> =
        readLines("words/$reciter.txt", surah).map { line ->
            val (firstVerse, firstWord, lastVerse, lastWord) = line.split(" ").map(String::toInt)
            WordSpan(WordPlace(firstVerse, firstWord), WordPlace(lastVerse, lastWord))
        }

    /** Every line of a file starts with the number of its surah. Returns the rest of the lines of one. */
    private fun readLines(path: String, surah: Int): List<String> =
        openAsset(path).bufferedReader().useLines { lines ->
            lines.dropWhile { !it.startsWith("$surah|") }
                .takeWhile { it.startsWith("$surah|") }
                .map { it.substringAfter("|") }
                .toList()
        }
}
