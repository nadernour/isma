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

/**
 * A footnote in the file.
 *
 * @property id is what the translators call it, like "138" or "138 b".
 * @property word that it explains.
 */
data class Note(val verse: VersePlace, val number: Int, val id: String, val word: String, val text: String)

/** Where a verse has a footnote, like [138] or [138 b], and a space before it that isn't needed. */
private val NoteMark = Regex(""" \[\d+( b)?](?![\p{L}(])|\[\d+( b)?]""")

/** How a footnote starts, like "[138] " or "[138]. ". */
private val NoteStart = Regex("""\[(\d+(?: b)?)]\.? """)

/**
 * The translation of the whole Quran, because a footnote can refer to any verse. The files of all languages
 * are alike, but each has its own words to refer to other footnotes.
 */
abstract class TranslationFile(lines: Sequence<String>, protected val surahName: (Int) -> String) {
    /** The lines of every verse. The first is its text, and the others are its footnotes. Some have several lines. */
    protected val verses: Map<VersePlace, List<String>> = lines
        .filter { it.first().isDigit() }
        .map { it.split("|", limit = 3) }
        .groupBy({ (surah, verse) -> VersePlace(surah.toInt(), verse.toInt()) }, { (_, _, text) -> text })

    /** The other footnotes that this one refers to. */
    protected abstract fun referredNotes(note: Note): List<Note>

    /** The text with the names of the surahs that it refers to. */
    protected abstract fun text(note: Note): String

    /** Every verse of a surah. The first one is the basmala before it, as verse 0. */
    fun surah(number: Int): List<Translation> {
        // Its footnotes are about al-Fatihah, where it is a verse
        val basmala = translation(VersePlace(1, 1), shownNotes = emptyList())
        return listOf(basmala) + verses.keys.filter { it.surah == number }.map { translation(it) }
    }

    protected fun notes(verse: VersePlace): List<Note> {
        val text = verses.getValue(verse).first()
        val words = NoteMark.findAll(text).map { mark ->
            text.take(mark.range.first).trimEnd { !it.isLetter() }.takeLastWhile { it.isLetter() }.lowercase()
        }.toList()
        val lines = verses.getValue(verse).drop(1).joinToString("\n")
        val starts = NoteStart.findAll(lines).toList()
        val ends = starts.drop(1).map { it.range.first } + lines.length
        return starts.zip(ends).mapIndexed { index, (start, end) ->
            val note = lines.substring(start.range.last + 1, end).trim()
            Note(verse, index + 1, id = start.groupValues[1], word = words[index], text = note)
        }
    }

    /** @param place where [note] names a verse: the surah, which can be left out if it is the same, and the verse. */
    protected fun notes(place: MatchResult, note: Note): List<Note> {
        val (surah, verse) = place.destructured
        return notes(VersePlace(surah.toIntOrNull() ?: note.verse.surah, verse.toInt()))
    }

    /**
     * @param isQuoted a quoted footnote doesn't quote another verse again. Where one refers to yet another verse,
     * it is about a different word than the footnote that the user opened.
     */
    private fun translation(
        verse: VersePlace,
        shownNotes: List<Note> = notes(verse),
        isQuoted: Boolean = false,
    ): Translation {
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
            footnotes = shownNotes.map {
                Footnote(it.number, text(it), places[it.number - 1], if (isQuoted) emptyList() else quotes(it))
            },
        )
    }

    private fun quotes(note: Note): List<Quote> =
        referredNotes(note).groupBy { it.verse }
            .map { (verse, notes) -> Quote(verse, translation(verse, notes, isQuoted = true)) }
}

/** Refers to verses: "See footnotes to 2:19 and 7:54", "See footnote to verse 40" or "See previous footnote". */
class EnglishTranslation(lines: Sequence<String>, surahName: (Int) -> String) : TranslationFile(lines, surahName) {
    private val reference = Regex("""(previous )?(footnotes?)([^.]*)""")
    private val versePlace = Regex("""(?:(\d+): ?)?(\d+)""")

    override fun referredNotes(note: Note): List<Note> = reference.findAll(note.text).toList().flatMap { match ->
        val (previous, footnote, places) = match.destructured
        if (previous.isNotEmpty()) {
            listOf(noteBefore(note))
        } else {
            versePlace.findAll(places).toList().flatMap { place ->
                val notes = notes(place, note)
                // One "footnote" is about the same word, like "wise" in 31:2 and 10:1. Three times the words differ
                if (footnote == "footnote") notes.filter { it.word == note.word }.ifEmpty { notes } else notes
            }
        }
    }

    /** "See footnote to 2:19." becomes "See footnote to Al-Baqarah 2:19." */
    override fun text(note: Note): String = reference.replace(note.text) { match ->
        versePlace.replace(match.value) { place ->
            val surah = place.groupValues[1]
            if (surah.isEmpty()) place.value else "${surahName(surah.toInt())}\u00A0${place.value}"
        }
    }

    /** It can belong to an earlier verse. */
    private fun noteBefore(note: Note): Note =
        notes(note.verse).getOrNull(note.number - 2)
            ?: verses.keys.takeWhile { it != note.verse }.last { notes(it).isNotEmpty() }.let(::notes).last()
}

/** Refers to footnotes: "catatan kaki nomor 46, 325, dan 326", and only twice to a verse: "catatan kaki ayat 75". */
class IndonesianTranslation(lines: Sequence<String>, surahName: (Int) -> String) : TranslationFile(lines, surahName) {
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
