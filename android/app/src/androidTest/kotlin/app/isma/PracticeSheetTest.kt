package app.isma

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.isma.data.Repetition
import app.isma.ui.IsmaTheme
import app.isma.ui.RepetitionSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule

/** The three lists of the repeat sheet. */
class PracticeSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val range = "Repeat verses 2–3"
    private var chosen by mutableStateOf(Repetition())
    private var isDismissed = false

    @Test
    fun partsVersesAndAllHaveTheirOwnList() {
        show()

        press(testApp.getString(R.string.more_options))
        press(testApp.getString(R.string.each_part))
        compose.onNode(hasText(testApp.getString(R.string.without_end))).assertDoesNotExist()
        press(times(5))
        press(range)
        press(testApp.getString(R.string.without_end))
        compose.runOnIdle { assertEquals(false, isDismissed) }
        press(times(2))

        compose.runOnIdle {
            assertEquals(Repetition(5, 2, Repetition.WITHOUT_END), chosen)
            assertTrue(isDismissed)
        }
    }

    /** Version 1.0 had every number up to 10. */
    @Test
    fun olderNumberStaysInTheList() {
        chosen = Repetition(verseRounds = 7)
        show()

        compose.onNode(hasText(times(7)) and hasClickAction()).assertExists()
        compose.onNode(hasText(times(6))).assertDoesNotExist()
    }

    private fun show() = compose.setContent {
        IsmaTheme {
            RepetitionSheet(chosen, range, onChange = { chosen = it }, onDismiss = { isDismissed = true })
        }
    }

    private fun press(text: String) {
        compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
    }

    private fun times(rounds: Int) = testApp.resources.getQuantityString(R.plurals.times, rounds, rounds)
}
