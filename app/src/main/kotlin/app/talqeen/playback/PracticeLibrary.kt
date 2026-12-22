package app.talqeen.playback

import android.content.res.Resources
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import app.talqeen.R
import app.talqeen.data.DownloadState
import app.talqeen.data.Phrase
import app.talqeen.data.PracticeRepository
import app.talqeen.data.RecitationRepository
import app.talqeen.data.surahName
import app.talqeen.data.surahs
import kotlinx.coroutines.flow.first

private const val ROOT_ID = "root"
private const val SURAHS_ID = "surahs"

/**
 * The menu in the car, and the phrases to play for each of its entries.
 *
 * The menu is one folder with the downloaded surahs. The id of a surah is its number.
 */
@OptIn(UnstableApi::class)
class PracticeLibrary(
    private val resources: Resources,
    private val recitationRepository: RecitationRepository,
    private val practiceRepository: PracticeRepository,
) {
    val root: MediaItem = folder(ROOT_ID, resources.getString(R.string.app_name))
    private val surahsFolder = folder(SURAHS_ID, resources.getString(R.string.surahs))

    /** Returns null when there is no such folder. */
    suspend fun children(folderId: String): List<MediaItem>? = when (folderId) {
        ROOT_ID -> listOf(surahsFolder)
        SURAHS_ID -> downloadedSurahs().map(::surah)
        else -> null
    }

    /** Returns null when the menu has no such entry. */
    suspend fun item(id: String): MediaItem? =
        (listOf(root, surahsFolder) + downloadedSurahs().map(::surah)).find { it.mediaId == id }

    /**
     * Returns the phrases of a surah that the user practises, starting where they left off. Any
     * other id, such as that of a voice search, continues the last practice.
     */
    suspend fun phrases(id: String): MediaItemsWithStartPosition {
        val number = id.toIntOrNull() ?: practiceRepository.lastSurah.first()
        if (number !in downloadedSurahs()) {
            return MediaItemsWithStartPosition(emptyList(), /* startIndex = */ 0, C.TIME_UNSET)
        }
        val surah = resources.surahs().first { it.number == number }
        val practice = practiceRepository.practice(surah).first()
        val phrases = recitationRepository.phrases(surah.number).filter { it.isIn(practice.verses) }
        val reached = phrases.indexOfFirst { it.index == practice.reachedPhrase }.coerceAtLeast(0)
        val surahName = resources.surahName(surah.number)
        return MediaItemsWithStartPosition(
            phrases.map { phrase(it, surahName) },
            reached,
            C.TIME_UNSET,
        )
    }

    private suspend fun downloadedSurahs(): List<Int> {
        val downloads = recitationRepository.downloads.first()
        return downloads.filterValues { it == DownloadState.Ready }.keys.sorted()
    }

    private fun folder(id: String, title: String): MediaItem = item(
        id,
        MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false),
    )

    private fun surah(number: Int): MediaItem =
        item(number.toString(), playable(resources.surahName(number)))

    private fun phrase(phrase: Phrase, surahName: String): MediaItem {
        val verse = phrase.verses.last
        val title = when (verse) {
            0 -> surahName // The basmala
            else -> resources.getString(R.string.surah_and_verse, surahName, verse)
        }
        return item(phrase.id, playable(title)).buildUpon()
            .setUri(Uri.fromFile(phrase.audio))
            .build()
    }

    private fun playable(title: String): MediaMetadata.Builder = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(resources.getString(R.string.reciter))
        .setIsBrowsable(false)
        .setIsPlayable(true)

    private fun item(id: String, metadata: MediaMetadata.Builder): MediaItem =
        MediaItem.Builder().setMediaId(id).setMediaMetadata(metadata.build()).build()
}
