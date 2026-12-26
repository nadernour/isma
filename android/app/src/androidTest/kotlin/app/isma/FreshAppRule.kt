package app.isma

import androidx.work.WorkManager
import app.isma.data.DownloadState
import app.isma.data.Repetition
import app.isma.data.reciters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.rules.ExternalResource

/** The surah that the tests practise. It has three verses, like the recitation of tones. */
const val TEST_SURAH = 108

/** It has six verses, but the server has the same three for it. */
const val NEXT_SURAH = 109

val testReciter = reciters.first()

/** Starts every test with an app that has no downloads and no choices. */
class FreshAppRule : ExternalResource() {
    override fun before() = runBlocking {
        // The player outlives a test, and would go on with the phrases of the one before
        val player = testApp.container.practicePlayer
        withContext(Dispatchers.Main) {
            reciters.forEach { player.unload(it.id, setOf(TEST_SURAH, NEXT_SURAH)) }
            val left = withTimeoutOrNull(20_000) { player.state.first { it == null }; true }
            checkNotNull(left) { "The player still has ${player.state.first()}" }
        }
        WorkManager.getInstance(testApp).cancelAllWork().result.get()
        testApp.noBackupFilesDir.resolve("recitation").deleteRecursively()
        testApp.server.troubles.clear()
        testApp.server.requestedStarts.clear()
        testApp.container.practiceRepository.setReciter(testReciter)
        testApp.container.practiceRepository.setListening(false)
        testApp.container.practiceRepository.setRepeatsSurah(false)
        testApp.container.practiceRepository.setVerses(TEST_SURAH, 1..3)
        testApp.container.practiceRepository.setRepetition(Repetition(verseRounds = 1))
    }
}

suspend fun downloadTestSurah(surah: Int = TEST_SURAH) {
    val recitation = testApp.container.recitationRepository
    recitation.download(testReciter.id, surah)
    withTimeout(20_000) { recitation.downloads(testReciter.id).first { it[surah] == DownloadState.Ready } }
}
