package app.isma.data

import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WORDS_IN_BASMALA = 4

/** Marks such as the one for a possible stop have a space before them, but belong to that word. */
private val SpaceBeforeMark = Regex(" (?=[\u06D6-\u06ED])")

/** A word of the Quran: the number of its verse, or 0 for the basmala, and its place in it from 0. */
data class WordPlace(val verse: Int, val word: Int)

data class WordSpan(val first: WordPlace, val last: WordPlace)

/** The text of a surah, and which words every phrase of a reciter has. */
class SurahText(
    /** The words of every verse. The first one is the basmala before the surah, as verse 0. */
    val verses: List<List<String>>,
    /** Is null in Arabic, which shows none. */
    private val translations: List<Translation>?,
    private val phrases: List<WordSpan>,
) {
    val hasTranslation get() = translations != null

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
        verses.map(checkNotNull(translations)::get).reduce { before, next ->
            val start = before.text.length + 1
            Translation(
                text = "${before.text} ${next.text}",
                footnotes = before.footnotes + next.footnotes.map {
                    it.copy(number = before.footnotes.size + it.number, place = start + it.place)
                },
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

/**
 * Reads the texts that come with the app.
 *
 * @param surahNames gets a language, for the footnotes that refer to another surah.
 * @param openAsset opens one of the files of the app.
 */
class QuranText(
    private val surahNames: (language: String) -> (Int) -> String,
    private val openAsset: (path: String) -> InputStream,
) {
    /** @param language of the translation. Arabic needs none. */
    suspend fun surah(reciter: String, surah: Int, language: String = "en"): SurahText =
        withContext(Dispatchers.IO) {
            val translations = if (language == "ar") null else readTranslation(language).surah(surah)
            SurahText(readVerses(surah), translations, readPhrases(reciter, surah))
        }

    private fun readTranslation(language: String): TranslationFile {
        val surahName = surahNames(language)
        return when (language) {
            "id" -> openAsset("quran/indonesian.txt").bufferedReader().useLines { IndonesianTranslation(it, surahName) }
            else -> openAsset("quran/english.txt").bufferedReader().useLines { EnglishTranslation(it, surahName) }
        }
    }

    private fun readVerses(surah: Int): List<List<String>> {
        val verses = readLines("quran/arabic.txt", surah).map { line ->
            line.substringAfter("|").replace(SpaceBeforeMark, "\u00A0").split(" ")
        }
        // The text has the basmala before the first verse, except where it is a verse or isn't recited
        return if (surah == 1 || surah == 9) {
            listOf(emptyList<String>()) + verses
        } else {
            val first = verses.first()
            listOf(first.take(WORDS_IN_BASMALA), first.drop(WORDS_IN_BASMALA)) + verses.drop(1)
        }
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
