package app.isma.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.isma.IsmaApplication
import app.isma.data.DownloadState
import app.isma.data.RecitationRepository
import app.isma.data.Reciter
import app.isma.data.Surah
import app.isma.data.reciters
import app.isma.data.surahs
import app.isma.playback.PracticePlayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What is on the phone of one reciter.
 *
 * @property downloadOfAll its progress counts everything that is on this phone.
 */
data class ReciterDownloads(
    val reciter: Reciter,
    val surahCount: Int,
    val downloadedCount: Int,
    val downloadedBytes: Long,
    val missingBytes: Long,
    val downloadOfAll: DownloadState,
)

class DownloadsViewModel(
    private val surahs: (Reciter) -> List<Surah>,
    private val recitationRepository: RecitationRepository,
    private val player: PracticePlayer,
) : ViewModel() {
    /** Null until the downloads are known. */
    val uiState: StateFlow<List<ReciterDownloads>?> =
        combine(reciters.map(::downloads)) { it.toList() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun downloads(reciter: Reciter): Flow<ReciterDownloads> {
        val surahs = surahs(reciter)
        return combine(
            recitationRepository.downloads(reciter.id),
            recitationRepository.downloadOfAll(reciter.id),
        ) { downloads, downloadOfAll ->
            val (downloaded, missing) =
                surahs.partition { downloads[it.number] == DownloadState.Ready }
            ReciterDownloads(
                reciter = reciter,
                surahCount = surahs.size,
                downloadedCount = downloaded.size,
                downloadedBytes = downloaded.sumOf(Surah::downloadBytes),
                missingBytes = missing.sumOf(Surah::downloadBytes),
                downloadOfAll = downloadOfAll.withTotalProgress(surahs, downloads),
            )
        }
    }

    fun downloadAll(reciter: Reciter) = recitationRepository.downloadAll(reciter.id)

    fun cancelDownload(reciter: Reciter) {
        viewModelScope.launch { recitationRepository.cancelDownloadOfAll(reciter.id) }
    }

    fun removeAll(reciter: Reciter) {
        viewModelScope.launch {
            val downloaded = recitationRepository.downloads(reciter.id).first()
                .filterValues { it == DownloadState.Ready }.keys
            player.unload(reciter.id, downloaded)
            recitationRepository.delete(reciter.id, downloaded)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as IsmaApplication
                DownloadsViewModel(
                    app.resources::surahs,
                    app.container.recitationRepository,
                    app.container.practicePlayer,
                )
            }
        }
    }
}
