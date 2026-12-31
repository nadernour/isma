package app.isma.ui

import androidx.lifecycle.viewModelScope
import app.isma.data.InMemoryDataStore
import app.isma.data.PracticeRepository
import app.isma.data.Repetition
import app.isma.data.Surah
import app.isma.data.phrase
import app.isma.data.testQuranText
import app.isma.playback.PlayerState
import app.isma.playback.PracticePlayer
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeViewModelTest {
    private val alMulk = Surah(67, verseCount = 30, downloadBytes = 0)
    private val player = FakePracticePlayer()
    private val practiceRepository = PracticeRepository(InMemoryDataStore())
    private val viewModel by lazy {
        PracticeViewModel(practiceRepository, player, testQuranText).apply { setLanguage("en") }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        // The text is read on another thread, and must not come back when there is no main thread
        runBlocking { viewModel.viewModelScope.coroutineContext.job.cancelAndJoin() }
        Dispatchers.resetMain()
    }

    @Test
    fun openedSurahIsShownWhenThePlayerHasIt() = runTest {
        player.state.value = PlayerState(phrase(surah = 2))

        viewModel.open(alMulk)

        assertEquals(listOf("open 67"), player.calls)
        val beforeLoading = viewModel.uiState.filterNotNull().first()
        assertEquals(PracticeUiState(1..30, isListening = false, Repetition(), player = null, text = null), beforeLoading)

        val loaded = PlayerState(phrase(surah = 67))
        player.state.value = loaded
        assertEquals(loaded, viewModel.uiState.filterNotNull().first { it.player != null }.player)
    }

    @Test
    fun followingThePlayerGivesItNoOrders() = runTest {
        player.state.value = PlayerState(phrase(surah = 67))

        viewModel.follow(alMulk)

        assertEquals(67, viewModel.uiState.filterNotNull().first { it.player != null }.player?.phrase?.surah)
        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun translationFollowsTheLanguage() = runTest {
        viewModel.open(alMulk)
        suspend fun translationWhen(accept: (String) -> Boolean) = viewModel.uiState.filterNotNull()
            .mapNotNull { it.text?.translation(phrase(surah = 67).verses)?.text }.first(accept)
        val english = translationWhen { true }

        viewModel.setLanguage("id")

        assertTrue(translationWhen { it != english }.contains("Allah"))
    }

    @Test
    fun tappedSurahPlays() = runTest {
        viewModel.open(alMulk, play = true)

        assertEquals(listOf("open 67 and play"), player.calls)
    }

    @Test
    fun chosenVersesAreLoaded() = runTest {
        viewModel.open(alMulk)

        viewModel.setVerses(5..10)

        assertEquals(5..10, viewModel.uiState.filterNotNull().first { it.verses != 1..30 }.verses)
        assertEquals(listOf("open 67", "reload 67"), player.calls)
    }

    @Test
    fun switchingTheModeGoesOnPlaying() = runTest {
        viewModel.open(alMulk)

        viewModel.setListening(true)

        assertTrue(viewModel.uiState.filterNotNull().first { it.isListening }.isListening)
        assertEquals(listOf("open 67", "reload 67 and keep playing"), player.calls)
    }

    @Test
    fun endStaysOnTheScreenUntilTheNextSurahIsOpened() = runTest {
        viewModel.open(alMulk)
        val end = PlayerState(phrase(surah = 67))
        player.state.value = end
        viewModel.uiState.filterNotNull().first { it.player == end }

        player.state.value = PlayerState(phrase(surah = 68))

        assertEquals(end, viewModel.uiState.filterNotNull().first().player)
    }

    @Test
    fun nothingIsShownBeforeASurahIsOpened() = runTest {
        assertNull(viewModel.uiState.value)
    }
}

private class FakePracticePlayer : PracticePlayer {
    val calls = mutableListOf<String>()
    override val state = MutableStateFlow<PlayerState?>(null)

    override suspend fun open(reciter: String, surah: Int, play: Boolean) {
        calls += "open $surah" + if (play) " and play" else ""
    }

    override suspend fun restore() {
        calls += "restore"
    }

    override suspend fun reload(surah: Int, keepPlaying: Boolean) {
        calls += "reload $surah" + if (keepPlaying) " and keep playing" else ""
    }

    override suspend fun unload(reciter: String, surahs: Set<Int>) = Unit

    override suspend fun playOrPause() = Unit

    override suspend fun previousPhrase() = Unit

    override suspend fun nextPhrase() = Unit

    override suspend fun goToVerse(verse: Int) {
        calls += "go to $verse"
    }
}
