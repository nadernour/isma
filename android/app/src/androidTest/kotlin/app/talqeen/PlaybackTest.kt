package app.talqeen

import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import app.talqeen.data.LongPhrases
import app.talqeen.data.Surah
import app.talqeen.playback.PlayerState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Rule

/** The tones last 0.6 s, except for the second phrase of verse 2, which lasts 1.2 s. */
class PlaybackTest {
    @get:Rule
    val freshApp = FreshAppRule()

    private val player = testApp.container.practicePlayer
    private val practice = testApp.container.practiceRepository
    private lateinit var app: ActivityScenario<MainActivity>

    @BeforeTest
    fun openApp() {
        runBlocking {
            downloadTestSurah()
            practice.setLongPhrases(LongPhrases(seconds = 1, rounds = 3))
        }
        app = ActivityScenario.launch(MainActivity::class.java)
    }

    @AfterTest
    fun closeApp() = app.close()

    @Test
    fun everyPhraseIsFollowedByTheUsersTurn() = practise { states, turns ->
        val seconds = playToTheEnd(states, turns, upTo = 15.0)
        val end = states.first()

        val expected = listOf(
            "0" to 1, "1" to 1, "2" to 1, "3" to 1, "3" to 2, "3" to 3, "4" to 1,
        ).flatMap { (phrase, round) -> listOf("$phrase/$round listen", "$phrase/$round recite") }
        assertEquals(expected + "0/1 listen", turns.toList())
        assertEquals(0, end.phrase.index)
        assertTrue(seconds in 11.8..15.0, "All turns took $seconds seconds instead of 12")
    }

    @Test
    fun singlePhraseStartsAgainWithTheFirstRound() = practise { states, turns ->
        practice.setLongPhrases(LongPhrases(seconds = 0, rounds = 2))
        practice.setVerses(TEST_SURAH, 3..3)
        player.reload(TEST_SURAH)
        states.first { it.phrase.index == 4 }
        turns.clear()

        player.playOrPause()
        states.first { it.isPlaying }
        states.first { !it.isPlaying }

        val expected = listOf("4/1 listen", "4/1 recite", "4/2 listen", "4/2 recite", "4/1 listen")
        assertEquals(expected, turns)
    }

    @Test
    fun practiceContinuesWithTheReachedPhrase() = practise { states, _ ->
        player.nextPhrase()
        states.first { it.phrase.index == 1 }
        player.nextPhrase()
        states.first { it.phrase.index == 2 }
        practice.practice(testReciter.id, testSurah).first { it.reachedPhrase == 2 }

        player.reload(TEST_SURAH)

        assertEquals(2, states.first { it.phrase.index != 0 }.phrase.index)
        assertEquals(TEST_SURAH, practice.lastSurah.first())
    }

    @Test
    fun previousStartsThePhraseAgainAndThenGoesBack() = practise { states, _ ->
        repeat(3) { index ->
            player.nextPhrase()
            states.first { it.phrase.index == index + 1 }
        }
        player.playOrPause()
        states.first { it.positionMs > 2_000 }

        player.previousPhrase()

        val repeated = states.first { it.positionMs < 1_000 }
        assertEquals(3, repeated.phrase.index)
        assertTrue(repeated.isPlaying)

        player.previousPhrase()
        assertTrue(states.first { it.phrase.index == 2 }.isPlaying)
    }

    @Test
    fun listeningHasNoTurnsAndNoRounds() = practise { states, turns ->
        practice.setListening(true)
        player.reload(TEST_SURAH)
        states.first { it.isListening }

        val seconds = playToTheEnd(states, turns, upTo = 9.0)

        val expected = listOf(0, 1, 2, 3, 4, 0).map { "$it/1 listen" }
        assertEquals(expected, turns)
        assertTrue(seconds in 6.8..9.0, "Listening took $seconds seconds instead of 7")
    }

    @Test
    fun modeIsSwitchedWhileThePhrasePlays() = practise { states, _ ->
        player.nextPhrase()
        states.first { it.phrase.index == 1 }
        practice.practice(testReciter.id, testSurah).first { it.reachedPhrase == 1 }
        player.playOrPause()
        states.first { it.isPlaying }

        practice.setListening(true)
        player.reload(TEST_SURAH, keepPlaying = true)

        assertEquals(1, states.first { it.isListening }.phrase.index)
        states.first { it.phrase.index == 2 && it.isListening && it.isPlaying }
    }

    @Test
    fun practiceGoesOnToTheNextSurah() = goesOnToTheNextSurah(isListening = false)

    @Test
    fun listeningGoesOnToTheNextSurah() = goesOnToTheNextSurah(isListening = true)

    private fun goesOnToTheNextSurah(isListening: Boolean) = practise { states, _ ->
        downloadTestSurah(NEXT_SURAH)
        practice.setLongPhrases(LongPhrases(seconds = 1, rounds = 1))
        practice.setListening(isListening)
        player.reload(TEST_SURAH)
        states.first { it.isListening == isListening && it.phrase.index == 0 }

        player.playOrPause()
        val next = states.first { it.phrase.surah == NEXT_SURAH }
        assertEquals(0, next.phrase.index)
        assertEquals(isListening, next.isListening)
        states.first { it.phrase.surah == NEXT_SURAH && it.phrase.index == 1 && it.isPlaying }
        practice.lastSurah.first { it == NEXT_SURAH }
        // The finished surah starts again the next time
        assertEquals(0, practice.practice(testReciter.id, testSurah).first().reachedPhrase)

        // There is no surah after it, so it ends and returns to its own beginning
        val end = states.first { !it.isPlaying }
        assertEquals(NEXT_SURAH, end.phrase.surah)
        assertEquals(0, end.phrase.index)
    }

    @Test
    fun missingSurahDoesNotBreakThePlayer() = practise { states, _ ->
        player.reload(NEXT_SURAH)
        player.state.first { it == null }

        player.reload(TEST_SURAH)
        player.state.first { it != null }
        player.playOrPause()

        states.first { it.phrase.index == 1 && it.isPlaying }
    }

    @Test
    fun chosenVersesDoNotGoOnToTheNextSurah() = practise { states, _ ->
        downloadTestSurah(NEXT_SURAH)
        practice.setVerses(TEST_SURAH, 3..3)
        player.reload(TEST_SURAH)
        states.first { it.phrase.index == 4 }

        player.playOrPause()
        states.first { it.isPlaying }
        assertEquals(TEST_SURAH, states.first { !it.isPlaying }.phrase.surah)
    }

    /**
     * Returns how many seconds it takes to play everything.
     *
     * The sound of an emulator sometimes gets stuck for a few seconds, so it plays again when that is more
     * than [upTo]. A pause that the app makes itself is there every time.
     */
    private suspend fun playToTheEnd(
        states: Flow<PlayerState>,
        turns: MutableList<String>,
        upTo: Double,
    ): Double {
        var seconds = Double.MAX_VALUE
        repeat(3) {
            if (seconds <= upTo) return seconds
            turns.clear()
            val start = SystemClock.elapsedRealtime()
            player.playOrPause()
            states.first { it.isPlaying }
            states.first { !it.isPlaying }
            seconds = (SystemClock.elapsedRealtime() - start) / 1000.0
        }
        return seconds
    }

    /** Opens the test surah and runs [test] with the states of the player and all turns so far. */
    private fun practise(
        test: suspend (Flow<PlayerState>, turns: MutableList<String>) -> Unit,
    ) = runBlocking {
        withContext(Dispatchers.Main) {
            withTimeout(70_000) {
                val states = MutableStateFlow<PlayerState?>(null)
                val turns = mutableListOf<String>()
                val observing = launch {
                    player.state.filterNotNull().collect { state ->
                        val turn = if (state.isUsersTurn) "recite" else "listen"
                        val description = "${state.phrase.index}/${state.round} $turn"
                        if (turns.lastOrNull() != description) turns += description
                        states.value = state
                    }
                }
                player.reload(TEST_SURAH)
                states.filterNotNull().first()
                turns.clear()
                test(states.filterNotNull(), turns)
                if (states.value?.isPlaying == true) player.playOrPause()
                observing.cancel()
            }
        }
    }

    private companion object {
        val testSurah = Surah(TEST_SURAH, verseCount = 3, downloadBytes = 0)
    }
}
