package app.talqeen.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.talqeen.TalqeenApplication
import app.talqeen.data.DownloadState
import app.talqeen.data.PracticeRepository
import app.talqeen.data.RecitationRepository
import app.talqeen.data.Surah
import app.talqeen.data.surahs
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** @property lastSurah the number of the surah that was practised last, if it is on this phone. */
data class SurahListUiState(val surahs: List<SurahUiState>, val lastSurah: Int?)

data class SurahUiState(val surah: Surah, val download: DownloadState)

class SurahListViewModel(
    surahs: List<Surah>,
    practiceRepository: PracticeRepository,
    private val recitationRepository: RecitationRepository,
) : ViewModel() {
    /** Null until the downloads and the last practice are known. */
    val uiState: StateFlow<SurahListUiState?> = combine(
        recitationRepository.downloads,
        practiceRepository.lastSurah,
    ) { downloads, lastSurah ->
        SurahListUiState(
            surahs.map { SurahUiState(it, downloads[it.number] ?: DownloadState.Missing) },
            lastSurah.takeIf { downloads[it] == DownloadState.Ready },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun download(surah: Surah) = recitationRepository.download(surah.number)

    fun cancelDownload(surah: Surah) = recitationRepository.cancelDownload(surah.number)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TalqeenApplication
                SurahListViewModel(
                    app.resources.surahs(),
                    app.container.practiceRepository,
                    app.container.recitationRepository,
                )
            }
        }
    }
}
