package app.isma

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.isma.data.Repetition
import app.isma.ui.IsmaTheme
import app.isma.ui.RepetitionSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

/** The three numbers of the repeat sheet. */
class PracticeSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun partsVersesAndAllHaveTheirOwnNumber() {
        val range = "Verses 2–3"
        var chosen by mutableStateOf(Repetition())
        compose.setContent {
            IsmaTheme { RepetitionSheet(chosen, range, onChange = { chosen = it }, onDismiss = {}) }
        }
        fun press(button: Int, row: String) = compose
            .onNodeWithContentDescription(testApp.getString(button, row))
            .performScrollTo()
            .performClick()

        repeat(2) { press(R.string.more, testApp.getString(R.string.each_part)) }
        press(R.string.less, testApp.getString(R.string.each_verse))
        press(R.string.more, range)

        compose.runOnIdle { assertEquals(Repetition(3, 2, 2), chosen) }
    }
}
