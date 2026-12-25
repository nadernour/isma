package app.talqeen

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.talqeen.data.DownloadState
import app.talqeen.data.Reciter
import app.talqeen.data.reciters
import app.talqeen.ui.SurahListScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

class ReciterTest {
    @get:Rule
    val compose = createComposeRule()

    private val name = testApp.getString(testReciter.name)

    private val other = reciters[1]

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
                downloadOfAll = DownloadState.Missing,
                openSurah = null,
                onReciterChange = onReciterChange,
                onLanguageSwitch = {},
                onOpen = {},
                onDownload = {},
                onCancelDownload = {},
                onDownloadAll = {},
                onCancelDownloadOfAll = {},
                onDeleteDownloads = {},
            )
        }
}
