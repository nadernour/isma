package app.isma.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import java.io.IOException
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
        assertEquals(Practice(1..286), repository.practice(minshawi, alBaqarah).first())
        assertNull(repository.lastSurah.first())
    }

    @Test
    fun thereIsOnePlaceInTheWholeQuran() = runTest {
        repository.setVerses(2, 30..50)
        repository.setReachedPhrase(phrase(surah = 2, index = 60, verses = 40..40))
        assertEquals(Practice(30..50, 40, 60), repository.practice(minshawi, alBaqarah).first())

        repository.setReachedPhrase(phrase(surah = 67, index = 7, verses = 5..5))

        assertEquals(67, repository.lastSurah.first())
        assertEquals(5, repository.reachedVerse.first())
        assertEquals(Practice(1..30, 5, 7), repository.practice(minshawi, alMulk).first())
        assertEquals(Practice(1..286), repository.practice(minshawi, alBaqarah).first())
    }

    @Test
    fun anotherReciterGoesOnWithTheSameVerse() = runTest {
        repository.setReachedPhrase(phrase(surah = 2, index = 60, verses = 40..40))

        assertEquals(Practice(1..286, 40, reachedPhrase = null), repository.practice("husary", alBaqarah).first())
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

        assertEquals(Practice(255..257), repository.practice(minshawi, alBaqarah).first())
    }

    @Test
    fun modeIsRemembered() = runTest {
        assertEquals(false, repository.isListening.first())

        repository.setListening(true)

        assertEquals(true, repository.isListening.first())
        assertEquals(false, repository.repeatsSurah.first())

        repository.setRepeatsSurah(true)

        assertEquals(true, repository.repeatsSurah.first())
    }

    @Test
    fun repetitionIsRemembered() = runTest {
        assertEquals(Repetition(partRounds = 1, verseRounds = 3, rangeRounds = 1), repository.repetition.first())

        val endless = Repetition(2, 5, Repetition.WITHOUT_END)
        repository.setRepetition(endless)

        assertEquals(endless, repository.repetition.first())
    }

    @Test
    fun listeningGoesOnAtTheSamePlaceInTheWholeSurah() = runTest {
        repository.setVerses(2, 255..257)
        repository.setReachedPhrase(phrase(surah = 2, index = 400, verses = 256..256))

        assertEquals(Practice(1..286, 256, 400), repository.listening(minshawi, alBaqarah).first())

        repository.setReachedPhrase(phrase(surah = 2, index = 7, verses = 3..3))
        assertEquals(Practice(255..257, 3, 7), repository.practice(minshawi, alBaqarah).first())
    }

    @Test
    fun fullStorageStopsNothing() = runTest {
        val fullStore = object : DataStore<Preferences> by InMemoryDataStore() {
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                throw IOException("No space left on device")
        }
        val repository = PracticeRepository(fullStore)

        repository.setReachedPhrase(phrase(surah = 2, index = 40))
        repository.setVerses(2, 1..5)
        repository.setReciter(reciters.last())
        repository.setListening(true)
        repository.setRepeatsSurah(true)
        repository.setRepetition(Repetition(2, 2, 2))

        assertNull(repository.lastSurah.first())
    }
}
