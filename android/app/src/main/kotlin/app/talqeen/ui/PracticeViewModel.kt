package app.talqeen.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.talqeen.TalqeenApplication
import app.talqeen.data.LongPhrases
import app.talqeen.data.PracticeRepository
import app.talqeen.data.Surah
import app.talqeen.playback.PlayerState
import app.talqeen.playback.PracticePlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property player null until the surah is loaded. */
data class PracticeUiState(
    val verses: IntRange,
    val isListening: Boolean,
    val longPhrases: LongPhrases,
    val player: PlayerState?,
)

class PracticeViewModel(
    private val practiceRepository: PracticeRepository,
    private val player: PracticePlayer,
) : ViewModel() {
    private val openSurah = MutableStateFlow<Surah?>(null)
    private val playerState = player.state.stateWhileUsed()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<PracticeUiState?> = combine(
        openSurah.filterNotNull(),
        practiceRepository.reciter,
        ::Pair,
    ).flatMapLatest { (surah, reciter) ->
        val surahState = playerState.map { state ->
            state?.takeIf { it.phrase.reciter == reciter.id && it.phrase.surah == surah.number }
        }
        combine(
            practiceRepository.practice(reciter.id, surah),
            practiceRepository.isListening,
            practiceRepository.longPhrases,
            // Keeps the end of a surah on the screen until the screen follows to the next one
            surahState.runningReduce { last, state -> state ?: last },
        ) { practice, isListening, longPhrases, player ->
            PracticeUiState(practice.verses, isListening, longPhrases, player)
        }
    }.stateWhileUsed()

    fun open(surah: Surah) {
        openSurah.value = surah
        viewModelScope.launch {
            player.open(practiceRepository.reciter.first().id, surah.number)
        }
    }

    fun setVerses(verses: IntRange) {
        val surah = openSurah.value ?: return
        viewModelScope.launch {
            practiceRepository.setVerses(surah.number, verses)
            player.reload(surah.number)
        }
    }

    /** The current phrase starts again in the other mode. */
    fun setListening(isListening: Boolean) {
        val surah = openSurah.value ?: return
        viewModelScope.launch {
            practiceRepository.setListening(isListening)
            player.reload(surah.number, keepPlaying = true)
        }
    }

    fun setLongPhrases(longPhrases: LongPhrases) {
        viewModelScope.launch { practiceRepository.setLongPhrases(longPhrases) }
    }

    fun playOrPause() {
        viewModelScope.launch { player.playOrPause() }
    }

    fun previousPhrase() {
        viewModelScope.launch { player.previousPhrase() }
    }

    fun nextPhrase() {
        viewModelScope.launch { player.nextPhrase() }
    }

    /** Keeps the last value for a moment, for example while the screen rotates. */
    private fun <T> Flow<T>.stateWhileUsed(): StateFlow<T?> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TalqeenApplication).container
                PracticeViewModel(container.practiceRepository, container.practicePlayer)
            }
        }
    }
}
