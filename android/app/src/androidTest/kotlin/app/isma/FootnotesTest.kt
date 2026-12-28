package app.isma

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import app.isma.data.Phrase
import app.isma.playback.PlayerState
import app.isma.ui.IsmaTheme
import app.isma.ui.QURAN_TEXT_TAG
import app.isma.ui.QuranTextView
import java.io.File
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Rule

/** A tap on a verse with footnotes opens them. */
class FootnotesTest {
    @get:Rule
    val compose = createComposeRule()

    private var player by mutableStateOf(at(verse = 3))

    private fun at(verse: Int) =
        PlayerState(Phrase(testReciter.id, 2, verse, verse..verse, 1, 1, 0, 10_000, 10_000, File("")))

    private fun showVerse() {
        val text = runBlocking { testApp.container.quranText.surah(testReciter.id, 2) }
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("en"))) {
                IsmaTheme { QuranTextView(text, player, Modifier.fillMaxSize()) }
            }
        }
    }

    @Test
    fun footnotesOpenAndStayWhileTheRecitationGoesOn() {
        showVerse()
        val verse = compose.onNodeWithTag(QURAN_TEXT_TAG)
        val note = compose.onNodeWithText("At its proper times and according to its specified conditions.")
        note.assertDoesNotExist()
        verse.assertHasClickAction().performClick()
        note.assertIsDisplayed()
        compose.onNodeWithText("10").assertIsDisplayed()

        player = at(verse = 12)
        compose.waitForIdle()
        note.assertIsDisplayed()
        Espresso.pressBack()
        compose.waitForIdle()
        note.assertDoesNotExist()
        // This verse has none
        verse.assertHasNoClickAction()
    }

    @Test
    fun footnotesCloseWhenTheFingerRestsAfterPullingThemDown() {
        showVerse()
        compose.onNodeWithTag(QURAN_TEXT_TAG).performClick()
        val note = compose.onNodeWithText("At its proper times and according to its specified conditions.")

        note.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 12.dp.toPx())) }
            advanceEventTime(200)
            up()
        }
        note.assertDoesNotExist()
    }
}
