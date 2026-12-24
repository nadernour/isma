package app.talqeen

import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import app.talqeen.data.DownloadState
import app.talqeen.data.SurahDownloadWorker
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule

class DownloadTest {
    @get:Rule
    val freshApp = FreshAppRule()

    private val server = testApp.server
    private val recitation = testApp.container.recitationRepository
    private val files = testApp.container.recitationFiles

    @Test
    fun downloadedSurahIsReadyToPractise() = runBlocking {
        assertNotEquals(DownloadState.Ready, recitation.downloads(testReciter.id).first()[TEST_SURAH])

        downloadTestSurah()

        assertEquals("/${testReciter.release}/$TEST_SURAH.zip", server.requestedPaths.last())
        val phrases = recitation.phrases(testReciter.id, TEST_SURAH)
        assertEquals(listOf(0..0, 1..1, 2..2, 2..2, 3..3), phrases.map { it.verses })
        assertEquals(phrases, phrases.filter { it.audio.length() > 0 })
    }

    @Test
    fun interruptedDownloadContinuesWithTheMissingPart() = runBlocking {
        server.troubles += Trouble.CONNECTION_LOST_HALFWAY

        assertEquals(Result.retry(), download())
        val received = files.archive(testReciter.id, TEST_SURAH).length().toInt()
        assertEquals(Result.success(), download(retries = 1))

        assertContentEquals(listOf(0, received), server.requestedStarts)
        assertEquals(DownloadState.Ready, recitation.downloads(testReciter.id).first()[TEST_SURAH])
    }

    @Test
    fun downloadThatOnlyHasToBeUnpackedIsNotRepeated() = runBlocking {
        files.archive(testReciter.id, TEST_SURAH).writeBytes(server.archive)

        assertEquals(Result.success(), download())

        assertEquals(DownloadState.Ready, recitation.downloads(testReciter.id).first()[TEST_SURAH])
    }

    @Test
    fun serverThatCannotContinueStartsAgain() = runBlocking {
        files.archive(testReciter.id, TEST_SURAH).writeText("an old part")
        server.troubles += Trouble.RANGES_NOT_SUPPORTED

        assertEquals(Result.success(), download())

        assertEquals(DownloadState.Ready, recitation.downloads(testReciter.id).first()[TEST_SURAH])
    }

    @Test
    fun damagedDownloadStartsAgain() = runBlocking {
        files.archive(testReciter.id, TEST_SURAH).writeBytes(ByteArray(server.archive.size))

        assertEquals(Result.retry(), download())
        assertEquals(Result.success(), download(retries = 1))

        assertContentEquals(listOf(server.archive.size, 0), server.requestedStarts)
    }

    @Test
    fun downloadFailsWhenNothingArrivesForLong() = runBlocking {
        server.troubles += listOf(Trouble.SERVER_ERROR, Trouble.SERVER_ERROR)

        assertEquals(Result.retry(), download(retries = 3))
        assertEquals(Result.failure(), download(retries = 4))
    }

    @Test
    fun badConnectionIsTriedAgainAsLongAsSomethingArrives() = runBlocking {
        server.troubles += Trouble.CONNECTION_LOST_HALFWAY

        assertEquals(Result.retry(), download(retries = 50))
        assertEquals(Result.success(), download(retries = 51))
    }

    @Test
    fun fullPhoneIsNotTriedAgain() = runBlocking {
        server.troubles += Trouble.LARGER_THAN_THE_PHONE

        val storageFull = workDataOf(SurahDownloadWorker.STORAGE_FULL_KEY to true)
        assertEquals(Result.failure(storageFull), download())
        assertEquals(0, files.archive(testReciter.id, TEST_SURAH).length())
    }

    private suspend fun download(retries: Int = 0): Result =
        TestListenableWorkerBuilder<SurahDownloadWorker>(
            testApp,
            SurahDownloadWorker.input(testReciter.id, TEST_SURAH),
            runAttemptCount = retries,
        ).build().doWork()
}
