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
import app.talqeen.data.Reciter
import app.talqeen.data.Surah
import app.talqeen.data.surahs
import app.talqeen.playback.PracticePlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property lastSurah the number of the surah that was practised last, if it is on this phone. */
data class SurahListUiState(
    val reciter: Reciter,
    val surahs: List<SurahUiState>,
    val lastSurah: Int?,
)

data class SurahUiState(val surah: Surah, val download: DownloadState)

class SurahListViewModel(
    private val surahs: (Reciter) -> List<Surah>,
    private val practiceRepository: PracticeRepository,
    private val recitationRepository: RecitationRepository,
    private val player: PracticePlayer,
) : ViewModel() {
    /** Null until the downloads and the last practice are known. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SurahListUiState?> = practiceRepository.reciter.flatMapLatest { reciter ->
        val surahs = surahs(reciter)
        combine(
            recitationRepository.downloads(reciter.id),
            practiceRepository.lastSurah,
        ) { downloads, lastSurah ->
            SurahListUiState(
                reciter,
                surahs.map { SurahUiState(it, downloads[it.number] ?: DownloadState.Missing) },
                lastSurah.takeIf { downloads[it] == DownloadState.Ready },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setReciter(reciter: Reciter) {
        viewModelScope.launch { practiceRepository.setReciter(reciter) }
    }

    fun download(surah: Surah) {
        viewModelScope.launch {
            recitationRepository.download(practiceRepository.reciter.first().id, surah.number)
        }
    }

    fun cancelDownload(surah: Surah) {
        viewModelScope.launch {
            recitationRepository.cancelDownload(practiceRepository.reciter.first().id, surah.number)
        }
    }

    fun deleteDownload(surah: Surah) {
        viewModelScope.launch {
            val reciter = practiceRepository.reciter.first().id
            player.unload(reciter, surah.number)
            recitationRepository.delete(reciter, surah.number)
        }
    }

    /** Loads the practice again, so that the media controls get it in the new language. */
    fun languageChanged() {
        viewModelScope.launch {
            player.state.first()?.let { player.reload(it.phrase.surah) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TalqeenApplication
                SurahListViewModel(
                    app.resources::surahs,
                    app.container.practiceRepository,
                    app.container.recitationRepository,
                    app.container.practicePlayer,
                )
            }
        }
    }
}
