package app.isma.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.isma.IsmaApplication
import app.isma.data.DownloadOfAll
import app.isma.data.DownloadState
import app.isma.data.PracticeRepository
import app.isma.data.RecitationRepository
import app.isma.data.Reciter
import app.isma.data.Surah
import app.isma.data.surahs
import app.isma.playback.PracticePlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * @property downloadOfAll its progress counts everything that is on this phone.
 * @property lastSurah the number of the surah that was practised last, if it is on this phone.
 * @property lastVerse the verse that the user reached in it. Verse 0 is the basmala.
 * @property playingSurah the number of the surah that this reciter recites now.
 */
data class SurahListUiState(
    val reciter: Reciter,
    val surahs: List<SurahUiState>,
    val downloadOfAll: DownloadState,
    val lastSurah: Int?,
    val lastVerse: Int,
    val playingSurah: Int? = null,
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
            recitationRepository.downloadOfAll(reciter.id),
            practiceRepository.lastSurah,
            practiceRepository.reachedVerse,
            playingSurah(reciter),
        ) { downloads, downloadOfAll, lastSurah, lastVerse, playingSurah ->
            SurahListUiState(
                reciter,
                surahs.map { SurahUiState(it, downloads[it.number] ?: DownloadState.Missing) },
                downloadOfAll.withTotalProgress(surahs, downloads),
                lastSurah.takeIf { downloads[it] == DownloadState.Ready },
                lastVerse,
                playingSurah,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The list doesn't wait for the player, which takes a moment to start. */
    private fun playingSurah(reciter: Reciter): Flow<Int?> = player.state
        .map { state ->
            state?.takeIf { it.isPlaying && it.phrase.reciter == reciter.id }?.phrase?.surah
        }
        .onStart { emit(null) }
        .distinctUntilChanged()

    fun pause() {
        viewModelScope.launch {
            if (player.state.first()?.isPlaying == true) player.playOrPause()
        }
    }

    /** Whoever was reciting stops, because the screen now shows somebody else. */
    fun setReciter(reciter: Reciter) {
        viewModelScope.launch {
            val playing = player.state.first()?.takeIf { it.isPlaying }
            if (playing != null && playing.phrase.reciter != reciter.id) player.playOrPause()
            practiceRepository.setReciter(reciter)
        }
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

    fun cancelDownloadOfAll() {
        viewModelScope.launch {
            recitationRepository.cancelDownloadOfAll(practiceRepository.reciter.first().id)
        }
    }

    fun downloadAll() {
        viewModelScope.launch {
            recitationRepository.downloadAll(practiceRepository.reciter.first().id)
        }
    }

    fun forgetFailedDownloads() = recitationRepository.forgetFailedDownloads()

    /** Loads the practice again, so that the media controls get it in the new language. */
    fun languageChanged() {
        viewModelScope.launch {
            player.state.first()?.let { player.reload(it.phrase.surah) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as IsmaApplication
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

/** Counts megabytes and not surahs, because al-Baqarah takes as long as many short ones. */
fun DownloadOfAll.withTotalProgress(
    surahs: List<Surah>,
    downloads: Map<Int, DownloadState>,
): DownloadState {
    val progress = (state as? DownloadState.Downloading)?.progress ?: return state
    val received = surahs.sumOf {
        when {
            downloads[it.number] == DownloadState.Ready -> it.downloadBytes.toDouble()
            it.number == surah -> it.downloadBytes * progress.toDouble()
            else -> 0.0
        }
    }
    return DownloadState.Downloading((received / surahs.sumOf(Surah::downloadBytes)).toFloat())
}
