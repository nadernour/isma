package app.talqeen

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import kotlin.test.Test
import org.junit.Rule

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
