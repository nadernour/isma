package app.talqeen

import android.content.res.Configuration
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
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
        TalqeenTestRunner.configuration = null
    }

    @Test
    fun englishLight() = takePictures("en", Configuration.UI_MODE_NIGHT_NO)

    @Test
    fun englishDark() = takePictures("en", Configuration.UI_MODE_NIGHT_YES)

    @Test
    fun arabicLight() = takePictures("ar-EG", Configuration.UI_MODE_NIGHT_NO)

    @Test
    fun arabicDark() = takePictures("ar-EG", Configuration.UI_MODE_NIGHT_YES)

    private fun takePictures(language: String, nightMode: Int) {
        val configuration = Configuration().apply {
            setLocale(Locale.forLanguageTag(language))
            uiMode = nightMode
        }
        TalqeenTestRunner.configuration = configuration
        val steps = Steps(compose, testApp.createConfigurationContext(configuration))
        val brightness = if (nightMode == Configuration.UI_MODE_NIGHT_YES) "dark" else "light"
        val name = "${language.take(2)}-$brightness"

        ActivityScenario.launch(MainActivity::class.java).use {
            steps.waitForText(R.string.app_name)
            takePicture("$name-1-surahs")

            steps.press(R.string.more_options)
            takePicture("$name-8-more-options")
            Espresso.pressBack()
            compose.waitForIdle()

            compose.onNodeWithText(steps.text(testReciter.name)).performClick()
            takePicture("$name-9-reciters")
            Espresso.pressBack()
            compose.waitForIdle()

            steps.downloadTestSurahFromList()
            steps.scrollPastTestSurah()
            steps.press(R.string.remove_download)
            takePicture("$name-7-remove-download")
            compose.onNodeWithText(steps.text(R.string.keep)).performClick()

            steps.openTestSurah()
            takePicture("$name-2-listen")

            steps.press(R.string.play)
            steps.waitForText(R.string.your_turn)
            steps.press(R.string.pause)
            takePicture("$name-3-your-turn")

            compose.onNodeWithText(steps.text(R.string.practised_verses)).performScrollTo().performClick()
            takePicture("$name-4-verses")
            Espresso.pressBack()
            compose.waitForIdle()

            compose.onNodeWithText(steps.text(R.string.long_phrases)).performScrollTo().performClick()
            takePicture("$name-5-long-phrases")
            Espresso.pressBack()
            compose.waitForIdle()

            steps.chooseMode(R.string.listen)
            takePicture("$name-6-listening-mode")
            steps.chooseMode(R.string.practise) // The player keeps the mode for the next pictures
            steps.waitForText(R.string.long_phrases)
        }
    }

    private fun takePicture(name: String) {
        compose.waitForIdle()
        Thread.sleep(1_000) // The bars of the system move on their own
        runShellCommand("screencap -p $folder/$name.png")
    }
}
