package app.isma

import android.content.Intent
import app.isma.playback.PlayButtonReceiver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Rule

class PlayButtonTest {
    @get:Rule
    val freshApp = FreshAppRule()

    private val startsPlayback
        get() = PlayButtonReceiver().shouldStartForegroundService(testApp, Intent(Intent.ACTION_MEDIA_BUTTON))

    @Test
    fun headsetOnlyContinuesASurahThatIsOnThePhone() = runBlocking {
        testApp.container.practiceRepository.setVerses(TEST_SURAH, 1..3)
        assertEquals(false, startsPlayback)

        downloadTestSurah()

        assertEquals(true, startsPlayback)
    }
}
