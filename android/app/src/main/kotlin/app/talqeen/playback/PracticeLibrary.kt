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
import app.talqeen.data.Reciter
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
    private val currentResources: () -> Resources,
    private val recitationRepository: RecitationRepository,
    private val practiceRepository: PracticeRepository,
) {
    private val resources: Resources get() = currentResources()
    val root: MediaItem get() = folder(ROOT_ID, resources.getString(R.string.app_name))
    private val surahsFolder get() = folder(SURAHS_ID, resources.getString(R.string.surahs))

    /** Returns null when there is no such folder. */
    suspend fun children(folderId: String): List<MediaItem>? = when (folderId) {
        ROOT_ID -> listOf(surahsFolder)
        SURAHS_ID -> surahs()
        else -> null
    }

    /** Returns null when the menu has no such entry. */
    suspend fun item(id: String): MediaItem? =
        (listOf(root, surahsFolder) + surahs()).find { it.mediaId == id }

    /**
     * Returns the phrases of a surah that the user practises, starting where they left off. Any
     * other id, such as that of a voice search, continues the last practice.
     */
    suspend fun phrases(id: String): MediaItemsWithStartPosition {
        val number = id.toIntOrNull() ?: practiceRepository.lastSurah.first()
        val reciter = practiceRepository.reciter.first()
        if (number !in downloadedSurahs(reciter)) {
            return MediaItemsWithStartPosition(emptyList(), /* startIndex = */ 0, C.TIME_UNSET)
        }
        val resources = resources
        val surah = resources.surahs(reciter).first { it.number == number }
        val practice = practiceRepository.practice(reciter.id, surah).first()
        val phrases = recitationRepository.phrases(reciter.id, surah.number)
            .filter { it.isIn(practice.verses) }
        val reached = phrases.indexOfFirst { it.index == practice.reachedPhrase }.coerceAtLeast(0)
        return MediaItemsWithStartPosition(
            phrases.map { phrase(it, reciter, resources) },
            reached,
            C.TIME_UNSET,
        )
    }

    private suspend fun surahs(): List<MediaItem> {
        val reciter = practiceRepository.reciter.first()
        return downloadedSurahs(reciter).map { surah(it, reciter) }
    }

    private suspend fun downloadedSurahs(reciter: Reciter): List<Int> {
        val downloads = recitationRepository.downloads(reciter.id).first()
        return downloads.filterValues { it == DownloadState.Ready }.keys.sorted()
    }

    private fun folder(id: String, title: String): MediaItem = item(
        id,
        MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false),
    )

    private fun surah(number: Int, reciter: Reciter): MediaItem =
        item(number.toString(), playable(resources.surahName(number), reciter, resources))

    private fun phrase(phrase: Phrase, reciter: Reciter, resources: Resources): MediaItem {
        val surahName = resources.surahName(phrase.surah)
        val verse = phrase.verses.last
        val title = when (verse) {
            0 -> surahName // The basmala
            else -> resources.getString(R.string.surah_and_verse, surahName, verse)
        }
        return item(phrase.id, playable(title, reciter, resources)).buildUpon()
            .setUri(Uri.fromFile(phrase.audio))
            .build()
    }

    private fun playable(title: String, reciter: Reciter, resources: Resources) =
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(resources.getString(reciter.name))
            .setIsBrowsable(false)
            .setIsPlayable(true)

    private fun item(id: String, metadata: MediaMetadata.Builder): MediaItem =
        MediaItem.Builder().setMediaId(id).setMediaMetadata(metadata.build()).build()
}
