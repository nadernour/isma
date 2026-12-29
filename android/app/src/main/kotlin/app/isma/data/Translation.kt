package app.isma.data

/** A verse of the Quran. */
data class VersePlace(val surah: Int, val verse: Int)

/** @property text without the numbers of the footnotes. */
data class Translation(val text: String, val footnotes: List<Footnote>)

/**
 * @property number in its verse, from 1. The translators count through the whole Quran, up to 2017.
 * @property place where the number belongs in the text of the translation.
 * @property quotes what the footnote refers to, because many only say something like "See footnote to 2:19."
 */
data class Footnote(val number: Int, val text: String, val place: Int, val quotes: List<Quote>)

/** A verse that a footnote refers to, with only those of its footnotes that are meant. */
data class Quote(val verse: VersePlace, val translation: Translation)

/** A footnote in the file. The translators call it by its [id], like "138" or "138 b". */
data class Note(val verse: VersePlace, val number: Int, val id: String, val text: String)

/** Where a verse has a footnote, like [138] or [138 b], and a space before it that isn't needed. */
private val NoteMark = Regex(""" \[\d+( b)?](?![\p{L}(])|\[\d+( b)?]""")

/** How a footnote starts, like "[138] " or "[138]. ". */
private val NoteStart = Regex("""\[(\d+(?: b)?)]\.? """)

/**
 * The translation of the whole Quran, because a footnote can refer to any verse. The files of all languages
 * are alike, but each has its own words to refer to other footnotes.
 */
abstract class TranslationFile(lines: Sequence<String>) {
    /** The lines of every verse. The first is its text, and the others are its footnotes. Some have several lines. */
    protected val verses: Map<VersePlace, List<String>> = lines
        .filter { it.first().isDigit() }
        .map { it.split("|", limit = 3) }
        .groupBy({ (surah, verse) -> VersePlace(surah.toInt(), verse.toInt()) }, { (_, _, text) -> text })

    /** The other footnotes that this one refers to. */
    protected abstract fun referredNotes(note: Note): List<Note>

    /** What the app shows of the footnote. */
    protected open fun text(note: Note): String = note.text

    /** Every verse of a surah. The first one is the basmala before it, as verse 0. */
    fun surah(number: Int): List<Translation> {
        // Its footnotes are about al-Fatihah, where it is a verse
        val basmala = translation(VersePlace(1, 1), shownNotes = emptyList())
        return listOf(basmala) + verses.keys.filter { it.surah == number }.map { translation(it) }
    }

    protected fun notes(verse: VersePlace): List<Note> {
        val lines = verses.getValue(verse).drop(1).joinToString("\n")
        val starts = NoteStart.findAll(lines).toList()
        val ends = starts.drop(1).map { it.range.first } + lines.length
        return starts.zip(ends).mapIndexed { index, (start, end) ->
            Note(verse, index + 1, id = start.groupValues[1], text = lines.substring(start.range.last + 1, end).trim())
        }
    }

    /** @param place where [note] names a verse: the surah, which can be left out if it is the same, and the verse. */
    protected fun notes(place: MatchResult, note: Note): List<Note> {
        val (surah, verse) = place.destructured
        return notes(VersePlace(surah.toIntOrNull() ?: note.verse.surah, verse.toInt()))
    }

    private fun translation(verse: VersePlace, shownNotes: List<Note> = notes(verse)): Translation {
        val line = verses.getValue(verse).first()
        val text = StringBuilder()
        var end = 0
        val places = NoteMark.findAll(line).map { mark ->
            text.append(line, end, mark.range.first)
            end = mark.range.last + 1
            // The number belongs to the word before it, also when the space between them is needed
            if (text.last() == ' ') text.lastIndex else text.length
        }.toList()
        text.append(line, end, line.length)
        return Translation(
            text = text.toString(),
            footnotes = shownNotes.map { Footnote(it.number, text(it), places[it.number - 1], quotes(it)) },
        )
    }

    private fun quotes(note: Note): List<Quote> =
        referredNotes(note).groupBy { it.verse }.map { (verse, notes) -> Quote(verse, translation(verse, notes)) }
}

/** Refers to verses: "See footnotes to 2:19 and 7:54", "See footnote to verse 40" or "See previous footnote". */
class EnglishTranslation(lines: Sequence<String>) : TranslationFile(lines) {
    private val reference = Regex("""(previous )?footnotes?([^.]*)""")
    private val versePlace = Regex("""(?:(\d+): ?)?(\d+)""")

    override fun referredNotes(note: Note): List<Note> = reference.findAll(note.text).toList().flatMap { match ->
        val (previous, places) = match.destructured
        if (previous.isNotEmpty()) {
            listOf(noteBefore(note))
        } else {
            versePlace.findAll(places).toList().flatMap { notes(it, note) }
        }
    }

    /** It can belong to an earlier verse. */
    private fun noteBefore(note: Note): Note =
        notes(note.verse).getOrNull(note.number - 2)
            ?: verses.keys.takeWhile { it != note.verse }.last { notes(it).isNotEmpty() }.let(::notes).last()
}

/** Refers to footnotes: "catatan kaki nomor 46, 325, dan 326", and only twice to a verse: "catatan kaki ayat 75". */
class IndonesianTranslation(lines: Sequence<String>, private val surahName: (Int) -> String) : TranslationFile(lines) {
    private val idList = Regex("""(?:nomor|no\.) \d+(?:(?:,? dan |, )\d+)*""")
    private val digits = Regex("""\d+""")
    private val versePlace = Regex("""[Cc]atatan [Kk]aki (?:Surah \S+ \((\d+)\) )?ayat (\d+)""")

    private fun noteWithId(id: String): Note {
        val verse = verses.keys.first { verse -> verses.getValue(verse).any { it.startsWith("[$id]") } }
        return notes(verse).first { it.id == id }
    }

    override fun referredNotes(note: Note): List<Note> {
        val byId = idList.findAll(note.text).flatMap { digits.findAll(it.value) }.map { noteWithId(it.value) }
        val byVerse = versePlace.findAll(note.text).flatMap { notes(it, note) }
        return (byId + byVerse).toList()
    }

    /** Names the others as the app counts them: "nomor 34" becomes "nomor 2 (Al-Baqarah ayat 26)". */
    override fun text(note: Note): String = idList.replace(note.text) { list ->
        val before = note.text.take(list.range.first)
        digits.replace(list.value) { id ->
            val other = noteWithId(id.value)
            val (surah, verse) = other.verse
            // Some already name the verse in their own words
            if ("ayat $verse " in before) "${other.number}" else "${other.number} (${surahName(surah)} ayat $verse)"
        }
    }
}
