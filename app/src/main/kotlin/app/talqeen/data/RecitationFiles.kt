package app.talqeen.data

import android.annotation.SuppressLint
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

private const val PHRASES_FILE = "phrases.txt"

/**
 * The downloaded surahs, each in a folder that is named after its number.
 *
 * Such a folder has a sound file for every phrase, 0.opus and so on, and a text file that describes
 * them line by line.
 */
class RecitationFiles(private val folder: File) {
    private val phrases = ConcurrentHashMap<Int, List<Phrase>>()

    fun downloadedSurahs(): Set<Int> =
        folder.list().orEmpty().mapNotNull(String::toIntOrNull).toSet()

    /** Returns the phrases of a downloaded surah in the order of the recitation. */
    fun phrases(surah: Int): List<Phrase> =
        phrases.getOrPut(surah) { readPhrases(surah, folder.resolve("$surah")) }

    /** Returns the phrase with this [Phrase.id], or null if no phrase has such an id. */
    fun phrase(id: String): Phrase? {
        val (surah, index) = id.split("/").mapNotNull(String::toIntOrNull).takeIf { it.size == 2 }
            ?: return null
        return phrases(surah).getOrNull(index)
    }

    /** The file to download a surah into. It stays there until the surah is complete. */
    fun archive(surah: Int): File {
        folder.mkdirs()
        return folder.resolve("$surah.zip")
    }

    /** How many bytes there is still room for. Android clears caches by itself when it gets low. */
    @get:SuppressLint("UsableSpace")
    val freeSpace: Long get() = folder.usableSpace

    /**
     * Unpacks a downloaded archive and deletes it, even if it turns out to be damaged.
     *
     * The folder gets its name only at the end, so a surah is either complete or not there.
     */
    @Throws(IOException::class)
    fun unpack(surah: Int) {
        val archive = archive(surah)
        val unpacked = folder.resolve("$surah.unpacked")
        unpacked.deleteRecursively()
        unpacked.mkdirs()
        try {
            ZipInputStream(archive.inputStream().buffered()).use { zip ->
                generateSequence(zip::getNextEntry).forEach { entry ->
                    unpacked.resolve(File(entry.name).name).outputStream().use(zip::copyTo)
                }
            }
        } finally {
            archive.delete()
        }
        val isComplete = readPhrases(surah, unpacked).all { it.audio.exists() }
        if (!isComplete || !unpacked.renameTo(folder.resolve("$surah"))) {
            throw IOException("Can't keep surah $surah")
        }
    }

    private fun readPhrases(surah: Int, surahFolder: File): List<Phrase> =
        surahFolder.resolve(PHRASES_FILE).readLines().mapIndexed { index, line ->
            val (firstVerse, lastVerse, number, phrasesInVerse, recitedMs) =
                line.split(" ").map(String::toInt)
            Phrase(
                surah = surah,
                index = index,
                verses = firstVerse..lastVerse,
                number = number,
                phrasesInVerse = phrasesInVerse,
                recitedMs = recitedMs.toLong(),
                audio = surahFolder.resolve("$index.opus"),
            )
        }
}
