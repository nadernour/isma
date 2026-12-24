package app.talqeen

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.talqeen.data.Reciter
import app.talqeen.ui.SurahListScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

class ReciterTest {
    @get:Rule
    val compose = createComposeRule()

    private val name = testApp.getString(testReciter.name)

    // It borrows another text for its name, because the app has only one reciter so far
    private val other = testReciter.copy(id = "other", name = R.string.basmala)

    @Test
    fun anotherReciterCanBeChosen() {
        val chosen = mutableListOf<Reciter>()
        show(listOf(testReciter, other), onReciterChange = chosen::add)

        compose.onNodeWithText(name).performClick()
        compose.onNodeWithText(testApp.getString(other.name)).performClick()

        compose.waitForIdle()
        assertEquals(listOf(other), chosen)
    }

    @Test
    fun onlyReciterIsNotAChoice() {
        show(listOf(testReciter), onReciterChange = {})

        compose.onNode(hasText(name) and hasClickAction()).assertDoesNotExist()
    }

    private fun show(reciters: List<Reciter>, onReciterChange: (Reciter) -> Unit) =
        compose.setContent {
            SurahListScreen(
                reciters = reciters,
                reciter = testReciter,
                surahs = emptyList(),
                openSurah = null,
                onReciterChange = onReciterChange,
                onLanguageSwitch = {},
                onOpen = {},
                onDownload = {},
                onCancelDownload = {},
                onDeleteDownload = {},
            )
        }
}
