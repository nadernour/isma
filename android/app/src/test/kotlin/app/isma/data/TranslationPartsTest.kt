package app.isma.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private val assets = File("src/main/assets")

/** Checks the lists of the parts of the translations, and says which lines to add or correct. */
class TranslationPartsTest {
    /** Before a word inside a verse. It is written as in the list, so that a missing line can be copied from the message. */
    private data class Place(val surah: Int, val verse: Int, val word: Int) {
        override fun toString() = "$surah|$verse|$word|"
    }

    private data class Line(val place: Place, val start: String, val reason: String?) {
        override fun toString() = "$place$start" + reason?.let { "|$it" }.orEmpty()
    }

    /** @param notDoneYet has the surahs without lines. Take one out when it has its lines. */
    private class PartsList(val language: String, val name: String, val notDoneYet: Set<Int>) {
        val lines = assets.resolve("quran/$name-parts.txt").readLines()
            .filter { !it.startsWith("#") }
            .map { line ->
                val parts = line.split("|")
                val (surah, verse, word) = parts.take(3).map(String::toInt)
                Line(Place(surah, verse, word), parts[3], parts.getOrNull(4))
            }
    }

    private val lists = listOf(
        PartsList("en", "english", notDoneYet = (3..114).toSet()),
        PartsList("id", "indonesian", notDoneYet = (1..114).toSet()),
    )

    private val inOrder = compareBy(Place::surah, Place::verse, Place::word)

    /** Every place inside a verse where a reciter stops or starts. */
    private fun places(): List<Place> = runBlocking {
        val verses = (1..114).associateWith { testQuranText.surah(reciters.first().id, it, "ar").verses }
        reciters.flatMap { reciter ->
            assets.resolve("words/${reciter.id}.txt").readLines().flatMap { line ->
                val surah = line.substringBefore("|").toInt()
                val (firstVerse, firstWord, lastVerse, lastWord) = line.substringAfter("|").split(" ").map(String::toInt)
                listOf(Place(surah, firstVerse, firstWord), Place(surah, lastVerse, lastWord + 1))
            }
        }
            .filter { (surah, verse, word) -> word in 1..verses.getValue(surah)[verse].lastIndex }
            .distinct()
            .sortedWith(inOrder)
    }

    private fun assertNone(problem: String, found: List<Any>) =
        assertEquals("$problem:\n${found.joinToString("\n")}\n", 0, found.size)

    @Test
    fun everyPlaceHasOneLine() {
        val places = places()
        for (list in lists) {
            val name = list.name
            val listed = list.lines.map { it.place }
            assertNone("$name, missing", places.filter { it.surah !in list.notDoneYet } - listed.toSet())
            assertNone("$name, no reciter stops or starts here", listed - places.toSet())
            assertNone("$name, in the list twice", listed.groupBy { it }.filterValues { it.size > 1 }.keys.toList())
            assertEquals("$name, the order", listed.sortedWith(inOrder), listed)
            assertNone("$name, done, so take it out of notDoneYet", listed.map { it.surah }.distinct().filter { it in list.notDoneYet })
        }
    }

    /** After the part before it, and only once, or the app would split at the wrong place. */
    @Test
    fun theFirstWordsAreInTheTranslation() = runBlocking {
        for (list in lists) {
            val wrong = list.lines.filter { it.start != NO_SPLIT }.groupBy { it.place.surah }.flatMap { (surah, ofSurah) ->
                val text = testQuranText.surah(reciters.first().id, surah, list.language)
                ofSurah.groupBy { it.place.verse }.flatMap { (verse, ofVerse) -> wrongStarts(text.translation(verse..verse).text, ofVerse) }
            }
            assertNone("${list.name}, not found after the part before it, or more than once", wrong)
        }
    }

    private fun wrongStarts(translation: String, lines: List<Line>): List<Line> {
        var place = 0
        return lines.filter { line ->
            val found = translation.indexOf(" ${line.start}", place)
            val isWrong = line.start.isBlank() || found < 0 || translation.indexOf(" ${line.start}", found + 1) >= 0
            if (!isWrong) place = found + 1
            isWrong
        }
    }

    @Test
    fun onlyAPlaceWithoutSplitHasAReason() {
        for (list in lists) {
            assertNone("${list.name}, wrong", list.lines.filter { (it.start == NO_SPLIT) == it.reason.isNullOrBlank() })
        }
    }

    /** A new version can have other words, so look at its changes before you write its number in the list. */
    @Test
    fun theListIsForThisTranslation() {
        val version = Regex("""version (\d+(\.\d+)*)""")
        fun versionIn(file: String) =
            assets.resolve("quran/$file").useLines { lines -> lines.firstNotNullOf { version.find(it) }.groupValues[1] }
        for (list in lists) assertEquals(list.name, versionIn("${list.name}.txt"), versionIn("${list.name}-parts.txt"))
    }
}
