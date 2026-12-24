package app.talqeen.data

import android.content.res.Resources
import app.talqeen.R

/** A surah of the Quran. Its name depends on the language, see [surahName]. */
data class Surah(val number: Int, val verseCount: Int, val downloadBytes: Long)

/** Returns all surahs in the order of the Quran, with the sizes of this recitation. */
fun Resources.surahs(reciter: Reciter): List<Surah> {
    val verseCounts = getIntArray(R.array.verse_counts)
    val downloadBytes = getIntArray(reciter.downloadBytes)
    return verseCounts.indices.map { Surah(it + 1, verseCounts[it], downloadBytes[it].toLong()) }
}

fun Resources.surahName(number: Int): String = getStringArray(R.array.surah_names)[number - 1]
