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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property player null until the surah is loaded. */
data class PracticeUiState(
    val verses: IntRange,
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
        combine(
            practiceRepository.practice(reciter.id, surah),
            practiceRepository.longPhrases,
            playerState,
        ) { practice, longPhrases, playerState ->
            PracticeUiState(
                practice.verses,
                longPhrases,
                playerState?.takeIf {
                    it.phrase.reciter == reciter.id && it.phrase.surah == surah.number
                },
            )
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

    fun setLongPhrases(longPhrases: LongPhrases) {
        viewModelScope.launch { practiceRepository.setLongPhrases(longPhrases) }
    }

    fun playOrPause() {
        viewModelScope.launch { player.playOrPause() }
    }

    fun repeatPhrase() {
        viewModelScope.launch { player.repeatPhrase() }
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
