package app.isma

import android.content.res.Configuration
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import app.isma.ui.MEANING_TEXT_TAG
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.junit.Assume.assumeTrue
import org.junit.Rule

/**
 * Checks nothing, but takes a picture of every screen for tools/dev.py.
 *
 * The script names the folder on the device for them. Without it there are no pictures.
 */
class ScreenshotsTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val folder = InstrumentationRegistry.getArguments().getString("screenshots")

    @BeforeTest
    fun needsFolder() = assumeTrue(folder != null)

    @AfterTest
    fun useOwnConfiguration() {
        IsmaTestRunner.configuration = null
    }

    @Test
    fun englishLight() = takePictures("en", Configuration.UI_MODE_NIGHT_NO)

    @Test
    fun englishDark() = takePictures("en", Configuration.UI_MODE_NIGHT_YES)

    @Test
    fun arabicLight() = takePictures("ar-EG", Configuration.UI_MODE_NIGHT_NO)

    @Test
    fun arabicDark() = takePictures("ar-EG", Configuration.UI_MODE_NIGHT_YES)

    @Test
    fun indonesianLight() = takePictures("id", Configuration.UI_MODE_NIGHT_NO)

    @Test
    fun indonesianDark() = takePictures("id", Configuration.UI_MODE_NIGHT_YES)

    private fun takePictures(language: String, nightMode: Int) {
        val configuration = Configuration().apply {
            setLocale(Locale.forLanguageTag(language))
            uiMode = nightMode
        }
        IsmaTestRunner.configuration = configuration
        val steps = Steps(compose, testApp.createConfigurationContext(configuration))
        val brightness = if (nightMode == Configuration.UI_MODE_NIGHT_YES) "dark" else "light"
        val name = "${language.take(2)}-$brightness"

        ActivityScenario.launch(MainActivity::class.java).use {
            steps.waitForText(testReciter.name)
            takePicture("$name-1-surahs")

            steps.press(R.string.menu)
            takePicture("$name-2-menu")
            compose.onNodeWithText(steps.text(R.string.theme)).performClick()
            takePicture("$name-3-theme")
            Espresso.pressBack()
            compose.waitForIdle()

            compose.onNodeWithText(steps.text(testReciter.name)).performClick()
            takePicture("$name-4-reciters")
            Espresso.pressBack()
            compose.waitForIdle()

            steps.openTestSurah()
            takePicture("$name-5-listen")

            steps.press(R.string.play)
            steps.waitForText(R.string.your_turn)
            steps.press(R.string.pause)
            takePicture("$name-6-your-turn")

            compose.onNodeWithText(steps.text(R.string.practised_verses)).performClick()
            takePicture("$name-7-verses")
            Espresso.pressBack()
            compose.waitForIdle()

            compose.onNodeWithText(steps.text(R.string.repeat_each_verse)).performClick()
            takePicture("$name-8-repeat")
            Espresso.pressBack()
            compose.waitForIdle()

            steps.chooseMode(R.string.listen_only)
            steps.waitForText(R.string.go_to_verse)
            takePicture("$name-9-listening-mode")
            steps.chooseMode(R.string.practise) // The player keeps the mode for the next pictures
            steps.waitForText(R.string.repeat_each_verse)

            if (!language.startsWith("ar")) {
                for (verse in listOf(2, 2, 3)) { // The second one has two parts
                    steps.press(R.string.next_phrase)
                    steps.waitForText(R.string.verse, verse)
                }
                compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(MEANING_TEXT_TAG))).onFirst().performClick()
                takePicture("$name-10-footnote")
                Espresso.pressBack()
                compose.waitForIdle()
            }

            steps.goBack()
            steps.scrollToTop()
            takePicture("$name-11-continue")
            steps.openDownloads()
            steps.waitForText(testReciter.name)
            takePicture("$name-12-downloads")
            Espresso.pressBack()
            steps.openAbout()
            takePicture("$name-13-about")
            compose.onNodeWithText(steps.text(R.string.about_text)).performTouchInput { swipeUp(endY = -5_000f) }
            takePicture("$name-14-sources")
        }
    }

    private fun takePicture(name: String) {
        compose.waitForIdle()
        Thread.sleep(1_000) // The bars of the system move on their own
        runShellCommand("screencap -p $folder/$name.png")
    }
}
