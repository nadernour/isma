package app.isma

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import app.isma.data.surahName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule

/** A tap on a surah plays it, and a tap on its download button only downloads it. */
class TapOnSurahTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val steps = Steps(compose)
    private val pause = hasContentDescription(steps.text(R.string.pause))

    @Test
    fun surahPlaysAfterItsDownload() = with(steps) {
        tapTestSurah()

        waitFor(pause)
        waitForText(R.string.practise)
        press(R.string.pause)
    }

    @Test
    fun downloadButtonOnlyDownloads() = with(steps) {
        downloadTestSurahFromList()

        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.practise)).assertDoesNotExist()
        compose.onNodeWithContentDescription(text(R.string.pause)).assertDoesNotExist()
    }

    @Test
    fun surahPlaysWhenItIsTappedDuringItsDownload() = with(steps) {
        testApp.server.troubles += Trouble.SLOW
        waitFor(hasText(text(testReciter.name)))
        scrollToTestSurah()
        pressDownloadOfTestSurah()
        waitFor(hasContentDescription(text(R.string.cancel_download)))
        tapTestSurah()

        waitFor(pause)
        press(R.string.pause)
    }

    @Test
    fun onlyTheLastTappedSurahPlays() = with(steps) {
        testApp.server.troubles += Trouble.SLOW
        tapTestSurah()
        waitFor(hasContentDescription(text(R.string.cancel_download)))
        val nextName = hasText(testApp.resources.surahName(NEXT_SURAH))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(nextName)
        compose.onNode(nextName and hasClickAction()).performClick()

        runBlocking {
            downloadTestSurah()
            downloadTestSurah(NEXT_SURAH)
        }
        waitFor(pause)
        val player = testApp.container.practicePlayer
        val played = runBlocking(Dispatchers.Main) { player.state.first { it?.isPlaying == true } }
        assertEquals(NEXT_SURAH, played?.phrase?.surah)
        press(R.string.pause)
    }

    @Test
    fun surahOnlyOpensWhenTheUserLeftTheAppDuringItsDownload() = with(steps) {
        testApp.server.troubles += Trouble.SLOW
        tapTestSurah()
        waitFor(hasContentDescription(text(R.string.cancel_download)))

        val app = compose.activityRule.scenario
        app.moveToState(Lifecycle.State.CREATED)
        runBlocking { downloadTestSurah() } // Waits for the same download
        app.moveToState(Lifecycle.State.RESUMED)

        waitForText(R.string.practise)
        waitFor(hasContentDescription(text(R.string.play)))
        compose.onNodeWithContentDescription(text(R.string.pause)).assertDoesNotExist()
    }
}
