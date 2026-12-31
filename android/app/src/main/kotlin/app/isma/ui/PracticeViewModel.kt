package app.isma.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.isma.IsmaApplication
import app.isma.data.PracticeRepository
import app.isma.data.QuranText
import app.isma.data.Repetition
import app.isma.data.Surah
import app.isma.data.SurahText
import app.isma.playback.PlayerState
import app.isma.playback.PracticePlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * @property repeatsSurah whether the surah starts again at its end while the user only listens.
 * @property player null until the surah is loaded.
 * @property text null for the moment until it is read.
 */
data class PracticeUiState(
    val verses: IntRange,
    val isListening: Boolean,
    val repetition: Repetition,
    val player: PlayerState?,
    val text: SurahText?,
    val repeatsSurah: Boolean = false,
)

class PracticeViewModel(
    private val practiceRepository: PracticeRepository,
    private val player: PracticePlayer,
    private val quranText: QuranText,
) : ViewModel() {
    private val openSurah = MutableStateFlow<Surah?>(null)
    private val language = MutableStateFlow<String?>(null)
    private val playerState = player.state.stateWhileUsed()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<PracticeUiState?> = combine(
        openSurah.filterNotNull(),
        practiceRepository.reciter,
        language.filterNotNull(),
        ::Triple,
    ).flatMapLatest { (surah, reciter, language) ->
        val surahState = playerState.map { state ->
            state?.takeIf { it.phrase.reciter == reciter.id && it.phrase.surah == surah.number }
        }
        val text = flow {
            emit(null)
            emit(quranText.surah(reciter.id, surah.number, language))
        }
        combine(
            practiceRepository.practice(reciter.id, surah),
            practiceRepository.isListening,
            practiceRepository.repetition,
            // Keeps the end of a surah on the screen until the screen follows to the next one
            surahState.runningReduce { last, state -> state ?: last },
            text,
        ) { practice, isListening, repetition, player, text ->
            PracticeUiState(practice.verses, isListening, repetition, player, text)
        }.combine(practiceRepository.repeatsSurah) { state, repeatsSurah ->
            state.copy(repeatsSurah = repeatsSurah)
        }
    }.stateWhileUsed()

    /** The language of the translation. This object stays when the user switches the language. */
    fun setLanguage(code: String) {
        language.value = code
    }

    /** @param play whether it also starts to play. */
    fun open(surah: Surah, play: Boolean = false) {
        openSurah.value = surah
        viewModelScope.launch {
            player.open(practiceRepository.reciter.first().id, surah.number, play)
        }
    }

    /** Shows the surah that the player has gone on to. Opening it could undo what the player did since. */
    fun follow(surah: Surah) {
        openSurah.value = surah
    }

    /** Call it when the user comes back to the app, which may have lost its player in the meantime. */
    fun restore() {
        viewModelScope.launch { player.restore() }
    }

    fun setVerses(verses: IntRange) {
        val surah = openSurah.value ?: return
        viewModelScope.launch {
            practiceRepository.setVerses(surah.number, verses)
            player.reload(surah.number)
        }
    }

    /** Goes on at the same place, or with the first of the chosen verses if it isn't one of them. */
    fun setListening(isListening: Boolean) {
        val surah = openSurah.value ?: return
        viewModelScope.launch {
            practiceRepository.setListening(isListening)
            player.reload(surah.number, keepPlaying = true)
        }
    }

    fun setRepetition(repetition: Repetition) {
        viewModelScope.launch { practiceRepository.setRepetition(repetition) }
    }

    fun setRepeatsSurah(repeatsSurah: Boolean) {
        viewModelScope.launch { practiceRepository.setRepeatsSurah(repeatsSurah) }
    }

    fun goToVerse(verse: Int) {
        viewModelScope.launch { player.goToVerse(verse) }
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
                val container = (this[APPLICATION_KEY] as IsmaApplication).container
                PracticeViewModel(
                    container.practiceRepository,
                    container.practicePlayer,
                    container.quranText,
                )
            }
        }
    }
}
