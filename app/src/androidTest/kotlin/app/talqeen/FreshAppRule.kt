package app.talqeen

import androidx.work.WorkManager
import app.talqeen.data.DownloadState
import app.talqeen.data.LongPhrases
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.rules.ExternalResource

/** The surah that the tests practise. It has three verses, like the recitation of tones. */
const val TEST_SURAH = 108

/** Starts every test with an app that has no downloads and no choices. */
class FreshAppRule : ExternalResource() {
    override fun before() = runBlocking {
        WorkManager.getInstance(testApp).cancelAllWork().result.get()
        testApp.noBackupFilesDir.resolve("recitation").deleteRecursively()
        testApp.server.troubles.clear()
        testApp.server.requestedStarts.clear()
        testApp.container.practiceRepository.setVerses(TEST_SURAH, 1..3)
        testApp.container.practiceRepository.setLongPhrases(LongPhrases())
    }
}

suspend fun downloadTestSurah() {
    val recitation = testApp.container.recitationRepository
    recitation.download(TEST_SURAH)
    withTimeout(20_000) { recitation.downloads.first { it[TEST_SURAH] == DownloadState.Ready } }
}
