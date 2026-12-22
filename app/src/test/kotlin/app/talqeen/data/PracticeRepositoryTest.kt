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
        assertEquals(Practice(1..286, reachedPhrase = 0), repository.practice(alBaqarah).first())
        assertNull(repository.lastSurah.first())
    }

    @Test
    fun everySurahKeepsItsOwnPlace() = runTest {
        repository.setReachedPhrase(phrase(surah = 2, index = 40))
        repository.setReachedPhrase(phrase(surah = 67, index = 7))

        assertEquals(40, repository.practice(alBaqarah).first().reachedPhrase)
        assertEquals(7, repository.practice(alMulk).first().reachedPhrase)
        assertEquals(67, repository.lastSurah.first())
    }

    @Test
    fun otherVersesStartFromTheBeginning() = runTest {
        repository.setReachedPhrase(phrase(surah = 2, index = 40))

        repository.setVerses(2, 255..257)

        assertEquals(Practice(255..257, reachedPhrase = 0), repository.practice(alBaqarah).first())
    }

    @Test
    fun longPhrasesAreRemembered() = runTest {
        assertEquals(LongPhrases(seconds = 15, rounds = 3), repository.longPhrases.first())

        repository.setLongPhrases(LongPhrases(seconds = 10, rounds = 5))

        assertEquals(LongPhrases(seconds = 10, rounds = 5), repository.longPhrases.first())
    }
}
