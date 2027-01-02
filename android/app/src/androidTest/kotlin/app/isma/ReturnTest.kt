package app.isma

import android.app.ActivityManager
import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import app.isma.data.surahName
import app.isma.playback.PlaybackService
import app.isma.playback.PlayerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule

/** Android stops the player some minutes after a pause, while the screen of the app stays in memory. */
class ReturnTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val steps = Steps(compose)
    private val play = hasContentDescription(steps.text(R.string.play))
    private val player = testApp.container.practicePlayer

    @Test
    fun practiceIsStillThereAfterAndroidStoppedThePlayer() = with(steps) {
        openTestSurah()
        val reached = onMain {
            player.goToVerse(2)
            player.state.first { it?.phrase?.verses?.contains(2) == true }
        }

        // The first time, the screen still remembers what it showed before
        repeat(2) {
            leaveUntilThePlayerIsGone()
            comeBack()
        }

        waitFor(play)
        val restored = onMain { player.state.first { it != null } }
        assertEquals(reached?.phrase, restored?.phrase)
        assertEquals(false, restored?.isPlaying)
    }

    @Test
    fun practiceGoesOnInTheSurahThatThePlayerReachedAlone() = with(steps) {
        runBlocking { downloadTestSurah(NEXT_SURAH) }
        openTestSurah()
        press(R.string.play)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        onMain {
            player.state.first { it?.phrase?.surah == NEXT_SURAH && it.isPlaying }
            player.playOrPause()
            player.state.first { it?.isPlaying == false }
        }

        repeat(2) {
            leaveUntilThePlayerIsGone()
            comeBack()
        }

        waitFor(hasText(testApp.resources.surahName(NEXT_SURAH)))
        waitFor(play)
        assertEquals(NEXT_SURAH, onMain { player.state.first { it != null } }?.phrase?.surah)
    }

    /** Stops the service like Android does. It ends when the screen has closed its connection too. */
    private fun leaveUntilThePlayerIsGone() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        // Only this way of waiting moves the clock of the screen, which closes the connection
        // It takes up to 21 seconds, most of them until the connection closes
        compose.waitUntil(60_000) {
            // Again and again, because a late change of its notification starts the service once more
            testApp.stopService(Intent(testApp, PlaybackService::class.java))
            !isServiceRunning()
        }
    }

    private fun comeBack() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        onMain { player.state.first() } // Waits for the connection to the new service
        compose.waitForIdle()
    }

    @Suppress("DEPRECATION") // It still returns the services of the app itself
    private fun isServiceRunning(): Boolean = testApp.getSystemService(ActivityManager::class.java)
        .getRunningServices(Int.MAX_VALUE)
        .any { it.service.className == PlaybackService::class.java.name }

    private fun onMain(action: suspend () -> PlayerState?): PlayerState? =
        runBlocking(Dispatchers.Main) { withTimeout(20_000) { action() } }
}
