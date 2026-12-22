package app.talqeen.data

import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class RecitationFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val files by lazy { RecitationFiles(folder.root) }

    @Test
    fun unpackedSurahHasItsPhrases() {
        writeArchive(
            files.archive(37),
            "phrases.txt" to "151 152 1 1 9000\n153 153 1 2 4000\n",
            "0.opus" to "first sound",
            "1.opus" to "second sound",
        )

        files.unpack(37)

        assertEquals(setOf(37), files.downloadedSurahs())
        val (joined, next) = files.phrases(37)
        assertEquals(151..152, joined.verses)
        assertEquals(9_000, joined.recitedMs)
        assertEquals("first sound", joined.audio.readText())
        assertEquals(1, next.number)
        assertEquals(2, next.phrasesInVerse)
        assertEquals(next, files.phrase(next.id))
    }

    @Test
    fun damagedArchiveIsDeleted() {
        val archive = files.archive(2)
        writeArchive(archive, "0.opus" to "sound ".repeat(1_000))
        val bytes = archive.readBytes()
        bytes[bytes.size / 3] = (bytes[bytes.size / 3] + 1).toByte()
        archive.writeBytes(bytes)

        assertFailsWith<IOException> { files.unpack(2) }

        assertFalse(archive.exists())
        assertEquals(emptySet(), files.downloadedSurahs())
    }

    @Test
    fun surahWithAMissingPhraseIsNotKept() {
        writeArchive(
            files.archive(2),
            "phrases.txt" to "1 1 1 1 600\n2 2 1 1 600\n",
            "0.opus" to "first sound",
        )

        assertFailsWith<IOException> { files.unpack(2) }

        assertEquals(emptySet(), files.downloadedSurahs())
    }

    @Test
    fun fileThatIsNotAnArchiveIsNotKept() {
        files.archive(2).writeBytes(ByteArray(10_000))

        assertFailsWith<IOException> { files.unpack(2) }

        assertEquals(emptySet(), files.downloadedSurahs())
    }

    @Test
    fun surahIsNotDownloadedBeforeItIsUnpacked() {
        files.archive(2).writeText("the first part of the download")
        folder.newFolder("3.unpacked")

        assertEquals(emptySet(), files.downloadedSurahs())
    }

    @Test
    fun idOfASurahIsNotAPhrase() {
        assertNull(files.phrase("2"))
        assertNull(files.phrase(""))
    }

    private fun writeArchive(archive: File, vararg entries: Pair<String, String>) {
        ZipOutputStream(archive.outputStream()).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
            }
        }
    }
}
