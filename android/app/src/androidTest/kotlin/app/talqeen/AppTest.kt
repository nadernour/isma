package app.talqeen

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.core.app.ActivityScenario
import app.talqeen.data.reciters
import app.talqeen.data.surahName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule

@OptIn(ExperimentalTestApi::class)
class AppTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val steps = Steps(compose)

    @Test
    fun surahIsDownloadedAndPractised() = with(steps) {
        openTestSurah()

        press(R.string.play)
        waitForText(R.string.your_turn)
        waitForText(R.string.verse, 2)
        press(R.string.pause)

        // A tablet has no such button, because the list is next to the practice
        val back = compose.onAllNodesWithContentDescription(text(R.string.back))
        if (back.fetchSemanticsNodes().isNotEmpty()) back[0].performClick()
        waitFor(downloadedSurah)
    }

    @Test
    fun downloadIsRemovedWhileItPlays() = with(steps) {
        openTestSurah()
        press(R.string.play)
        waitFor(hasContentDescription(text(R.string.pause)))
        val back = compose.onAllNodesWithContentDescription(text(R.string.back))
        if (back.fetchSemanticsNodes().isNotEmpty()) {
            back[0].performClick()
            // Until then the practice still covers the list
            compose.waitUntilDoesNotExist(hasContentDescription(text(R.string.back)), 20_000)
        }
        waitFor(downloadedSurah)

        scrollPastTestSurah()
        press(R.string.remove_download)
        waitForText(R.string.keep)
        compose.onNodeWithText(text(R.string.keep)).performClick()
        compose.waitForIdle()
        waitFor(downloadedSurah)

        press(R.string.remove_download)
        compose.onNodeWithText(text(R.string.remove)).performClick()
        compose.waitUntilDoesNotExist(downloadedSurah, 20_000)
        assertFalse(testApp.noBackupFilesDir.resolve("recitation/${testReciter.id}/$TEST_SURAH").exists())
        // On a tablet the practice of the surah closes too
        compose.waitUntilDoesNotExist(hasContentDescription(text(R.string.pause)), 20_000)

        // It can be downloaded and practised again
        openTestSurah()
        press(R.string.play)
        waitForText(R.string.your_turn)
        press(R.string.pause)
    }

    @Test
    fun allSurahsAreDownloadedAndRemoved() = with(steps) {
        waitForText(R.string.download_all)
        compose.onNodeWithText(text(R.string.remove_all)).assertDoesNotExist()

        compose.onNodeWithText(text(R.string.download_all)).performClick()
        waitForText(R.string.not_now)
        compose.onNodeWithText(text(R.string.not_now)).performClick()
        waitForText(R.string.download_all)

        compose.onNodeWithText(text(R.string.download_all)).performClick()
        waitForText(R.string.download)
        compose.onNodeWithText(text(R.string.download)).performClick()
        val folder = testApp.noBackupFilesDir.resolve("recitation/${testReciter.id}")
        compose.waitUntil(120_000) { folder.list().orEmpty().toSet() == (1..114).map(Int::toString).toSet() }
        waitForText(R.string.remove_all)
        compose.waitUntilDoesNotExist(hasText(text(R.string.download_all)), 20_000)

        compose.onNodeWithText(text(R.string.remove_all)).performClick()
        waitForText(R.string.remove)
        compose.onNodeWithText(text(R.string.remove)).performClick()
        waitForText(R.string.download_all)
        compose.waitUntilDoesNotExist(hasText(text(R.string.remove_all)), 20_000)
        assertEquals(emptyList(), folder.list().orEmpty().toList())
    }

    @Test
    fun everyReciterHasHisOwnDownloads() = with(steps) {
        openTestSurah()
        press(R.string.play)
        waitFor(hasContentDescription(text(R.string.pause)))
        val back = compose.onAllNodesWithContentDescription(text(R.string.back))
        if (back.fetchSemanticsNodes().isNotEmpty()) {
            back[0].performClick()
            compose.waitUntilDoesNotExist(hasContentDescription(text(R.string.back)), 20_000)
        }

        chooseReciter(from = testReciter, to = reciters[1])
        compose.waitUntilDoesNotExist(downloadedSurah, 20_000)
        val player = testApp.container.practicePlayer
        runBlocking(Dispatchers.Main) {
            withTimeout(20_000) { player.state.first { it?.isPlaying != true } }
        }
        downloadTestSurahFromList()
        val path = "/${reciters[1].release}/$TEST_SURAH.zip"
        assertEquals(path, testApp.server.requestedPaths.last())

        chooseReciter(from = reciters[1], to = testReciter)
        waitFor(downloadedSurah or hasContentDescription(text(R.string.play)))
    }

    @Test
    fun appOpensWhereTheUserLeftOff() = with(steps) {
        openTestSurah()
        press(R.string.next_phrase)
        press(R.string.next_phrase)
        waitForText(R.string.verse, 2)

        compose.activityRule.scenario.close()
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText(R.string.verse, 2)
            waitFor(hasContentDescription(text(R.string.play))) // It waits for the user
        }
    }

    @Test
    fun modeIsSwitched() = with(steps) {
        openTestSurah()

        chooseMode(R.string.listen)
        compose.waitUntilDoesNotExist(hasText(text(R.string.long_phrases)), 20_000)
        press(R.string.next_phrase)
        waitForText(R.string.verse, 1)

        chooseMode(R.string.practise)
        waitForText(R.string.long_phrases)
        waitForText(R.string.verse, 1)
        press(R.string.previous_phrase)
        waitForText(R.string.basmala)
    }

    @Test
    fun screenFollowsToTheNextSurah() = with(steps) {
        runBlocking { downloadTestSurah(NEXT_SURAH) }
        openTestSurah()
        chooseMode(R.string.listen)
        press(R.string.play)

        // The title, and on a tablet also the list, where it is the surah with the other title
        waitFor(hasText(testApp.resources.surahName(NEXT_SURAH)) and !hasClickAction())
        waitForText(R.string.verse, 1)
        press(R.string.pause)
    }

    @Test
    fun chosenVersesArePractised() = with(steps) {
        openTestSurah()

        compose.onNodeWithText(text(R.string.practised_verses)).performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("3").performClick()

        waitForText(R.string.range, 2, 3)
        waitForText(R.string.verse, 2)
        waitForText(R.string.phrase, 1, 2)
    }
}
