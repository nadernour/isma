package app.isma

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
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
import app.isma.ui.MEANING_TEXT_TAG
import app.isma.ui.QuranTextView
import java.io.File
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import org.junit.Rule

/** A tap on the number of a footnote opens it. */
class FootnotesTest {
    @get:Rule
    val compose = createComposeRule()

    private var player by mutableStateOf(at(verse = 3))

    private val verse = compose.onNodeWithTag(MEANING_TEXT_TAG)
    private val numbers = compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(MEANING_TEXT_TAG)))
    private val firstNote = compose.onNodeWithText("At its proper times and according to its specified conditions.")
    private val secondNote = compose.onNodeWithText("It is to be noted", substring = true)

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
    fun everyNumberOpensItsOwnFootnote() {
        showVerse()
        numbers.assertCountEquals(2)

        numbers[1].performClick()
        compose.onNodeWithText("Footnote 2").assertIsDisplayed()
        secondNote.assertIsDisplayed()
        firstNote.assertDoesNotExist()
        Espresso.pressBack()
        compose.waitForIdle()

        numbers[0].performClick()
        firstNote.assertIsDisplayed()
        secondNote.assertDoesNotExist()
    }

    @Test
    fun tapNearANumberIsEnough() {
        showVerse()
        val number = numbers[0].fetchSemanticsNode().boundsInRoot
        val text = verse.fetchSemanticsNode().boundsInRoot

        // On the tablet, the number is in the last line, and only 8 dp below it belong to the meaning
        verse.performTouchInput { click(number.bottomCenter - text.topLeft + Offset(0f, 6.dp.toPx())) }
        firstNote.assertIsDisplayed()
        Espresso.pressBack()
        compose.waitForIdle()

        // But the rest of the verse does nothing
        verse.performTouchInput { click(topLeft + Offset(2f, 2f)) }
        firstNote.assertDoesNotExist()
        secondNote.assertDoesNotExist()
    }

    @Test
    fun theOnlyFootnoteOfAVerseHasNoTitle() {
        player = at(verse = 1)
        showVerse()
        numbers[0].performClick()

        compose.onNodeWithText("These are among the fourteen opening letters", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Footnote 1").assertDoesNotExist()
    }

    @Test
    fun footnoteQuotesTheVerseThatItRefersTo() {
        player = at(verse = 29)
        showVerse()
        numbers[0].performClick()

        compose.onNodeWithText("See footnote to Al-Baqarah\u00A02:19.").assertIsDisplayed()
        compose.onNodeWithText("Or [it is] like a rainstorm", substring = true).assertIsDisplayed()
        compose.onNodeWithText("He has certain attributes", substring = true).assertExists()
    }

    @Test
    fun footnoteStaysOpenWhileTheRecitationGoesOn() {
        showVerse()
        numbers[0].performClick()

        player = at(verse = 12)
        compose.waitForIdle()
        firstNote.assertIsDisplayed()
        Espresso.pressBack()
        compose.waitForIdle()
        firstNote.assertDoesNotExist()
        numbers.assertCountEquals(0) // This verse has none
    }

    @Test
    fun footnoteClosesWhenTheFingerRestsAfterPullingItDown() {
        showVerse()
        numbers[0].performClick()

        firstNote.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 12.dp.toPx())) }
            advanceEventTime(200)
            up()
        }
        firstNote.assertDoesNotExist()
    }
}
