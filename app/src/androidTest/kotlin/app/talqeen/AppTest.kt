package app.talqeen

import androidx.annotation.StringRes
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import app.talqeen.data.surahName
import kotlin.test.Test
import org.junit.Rule

private const val TIMEOUT_MS = 20_000L

@OptIn(ExperimentalTestApi::class)
class AppTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val surah = hasText(testApp.resources.surahName(TEST_SURAH))
    private val downloadedSurah = surah and hasStateDescription(text(R.string.downloaded))

    @Test
    fun surahIsDownloadedAndPractised() {
        openTestSurah()

        press(R.string.play)
        waitForText(text(R.string.your_turn))
        waitForText(text(R.string.verse, 2))
        press(R.string.pause)

        // A tablet has no such button, because the list is next to the practice
        val back = compose.onAllNodesWithContentDescription(text(R.string.back))
        if (back.fetchSemanticsNodes().isNotEmpty()) back[0].performClick()
        compose.waitUntilAtLeastOneExists(downloadedSurah, TIMEOUT_MS)
    }

    @Test
    fun chosenVersesArePractised() {
        openTestSurah()

        compose.onNodeWithText(text(R.string.practised_verses)).performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("3").performClick()

        waitForText(text(R.string.range, 2, 3))
        waitForText(text(R.string.verse, 2))
        waitForText(text(R.string.phrase, 1, 2))
    }

    private fun openTestSurah() {
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), TIMEOUT_MS)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(surah)
        compose.onNode(surah).performClick()
        compose.waitUntilAtLeastOneExists(downloadedSurah, TIMEOUT_MS)
        compose.onNode(surah).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.play)), TIMEOUT_MS)
    }

    private fun press(@StringRes button: Int) =
        compose.onNodeWithContentDescription(text(button)).performClick()

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), TIMEOUT_MS)

    private fun text(@StringRes id: Int, vararg values: Any): String =
        testApp.getString(id, *values)
}
