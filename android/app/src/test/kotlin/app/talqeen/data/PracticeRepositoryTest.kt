package app.talqeen.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class PracticeRepositoryTest {
    private val repository = PracticeRepository(InMemoryDataStore())
    private val alBaqarah = Surah(2, verseCount = 286, downloadBytes = 0)
    private val alMulk = Surah(67, verseCount = 30, downloadBytes = 0)

    @Test
    fun newPracticeIsTheWholeSurah() = runTest {
        assertEquals(Practice(1..286, reachedPhrase = 0), repository.practice(minshawi, alBaqarah).first())
        assertNull(repository.lastSurah.first())
    }

    @Test
    fun everySurahKeepsItsOwnPlace() = runTest {
        repository.setReachedPhrase(phrase(surah = 2, index = 40))
        repository.setReachedPhrase(phrase(surah = 67, index = 7))

        assertEquals(40, repository.practice(minshawi, alBaqarah).first().reachedPhrase)
        assertEquals(7, repository.practice(minshawi, alMulk).first().reachedPhrase)
        assertEquals(67, repository.lastSurah.first())
    }

    @Test
    fun everyReciterHasItsOwnPlace() = runTest {
        repository.setReachedPhrase(phrase(surah = 2, index = 40))
        repository.setReachedPhrase(phrase(surah = 2, index = 7, reciter = "husary"))

        assertEquals(40, repository.practice(minshawi, alBaqarah).first().reachedPhrase)
        assertEquals(7, repository.practice("husary", alBaqarah).first().reachedPhrase)
    }

    @Test
    fun chosenReciterIsRemembered() = runTest {
        val store = InMemoryDataStore()
        assertEquals(reciters.first(), PracticeRepository(store).reciter.first())

        PracticeRepository(store).setReciter(reciters.last())

        assertEquals(reciters.last(), PracticeRepository(store).reciter.first())
    }

    @Test
    fun otherVersesStartFromTheBeginning() = runTest {
        repository.setReachedPhrase(phrase(surah = 2, index = 40))

        repository.setVerses(2, 255..257)

        assertEquals(Practice(255..257, reachedPhrase = 0), repository.practice(minshawi, alBaqarah).first())
    }

    @Test
    fun finishedSurahStartsAgain() = runTest {
        repository.setReachedPhrase(phrase(surah = 67, index = 7))

        repository.startAgain(minshawi, 67)

        assertEquals(0, repository.practice(minshawi, alMulk).first().reachedPhrase)
    }

    @Test
    fun modeIsRemembered() = runTest {
        assertEquals(false, repository.isListening.first())

        repository.setListening(true)

        assertEquals(true, repository.isListening.first())
    }

    @Test
    fun longPhrasesAreRemembered() = runTest {
        assertEquals(LongPhrases(seconds = 15, rounds = 3), repository.longPhrases.first())

        repository.setLongPhrases(LongPhrases(seconds = 10, rounds = 5))

        assertEquals(LongPhrases(seconds = 10, rounds = 5), repository.longPhrases.first())
    }
}
