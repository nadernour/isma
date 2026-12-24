package app.talqeen.data

import java.io.File

/**
 * What the sheikh recites between two of his stops.
 *
 * @property reciter the id of the [Reciter].
 * @property index its place in the surah, starting at 0.
 * @property verses the verse it belongs to, or two verses that he joins without a stop. Verse 0 is
 * the basmala before the first verse.
 * @property number its place among the phrases of its verse, starting at 1.
 * @property phrasesInVerse how many phrases its verse has.
 * @property audio his voice, followed by a silence of the same length for the user to recite.
 */
data class Phrase(
    val reciter: String,
    val surah: Int,
    val index: Int,
    val verses: IntRange,
    val number: Int,
    val phrasesInVerse: Int,
    val recitedMs: Long,
    val audio: File,
) {
    /** Names the phrase in the player. See [RecitationFiles.phrase]. */
    val id: String get() = "$reciter/$surah/$index"

    /** A practice that starts with the first verse also includes the basmala. */
    fun isIn(practisedVerses: IntRange): Boolean =
        verses.first <= practisedVerses.last && maxOf(verses.last, 1) >= practisedVerses.first
}
