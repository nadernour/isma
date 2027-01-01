package app.isma

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.annotation.StringRes
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.platform.app.InstrumentationRegistry
import app.isma.data.Reciter
import app.isma.data.surahName
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

private const val TIMEOUT_MS = 20_000L

/** Runs a command like "adb shell" does, and waits until it is finished. */
fun runShellCommand(command: String) {
    val output = InstrumentationRegistry.getInstrumentation().uiAutomation
        .executeShellCommand(command)
    ParcelFileDescriptor.AutoCloseInputStream(output).use {
        it.copyTo(ByteArrayOutputStream())
    }
}

/** What a user does in the app. The texts of [context] tell in which language the app is. */
@OptIn(ExperimentalTestApi::class)
class Steps(private val compose: ComposeTestRule, private val context: Context = testApp) {
    /** The button "Continue" can have the same name, but not the number. */
    private val surah = hasText(context.resources.surahName(TEST_SURAH)) and
        hasText(text(R.string.number, TEST_SURAH))
    val downloadedSurah = surah and hasStateDescription(text(R.string.downloaded))

    /** Leaves the surah paused at its start. */
    fun openTestSurah() {
        downloadTestSurahFromList()
        if (!isPractising()) {
            compose.onNode(downloadedSurah).performClick()
            waitFor(hasContentDescription(text(R.string.pause)))
            press(R.string.pause)
            // Its parts are so short that the next one can already play
            runBlocking(Dispatchers.Main) { testApp.container.practicePlayer.goToVerse(1) }
        }
        waitFor(hasContentDescription(text(R.string.play)))
    }

    /** Leaves the practice. A tablet has the list next to it, and no such button. */
    fun goBack() {
        val back = hasContentDescription(text(R.string.back))
        if (compose.onAllNodes(back).fetchSemanticsNodes().isEmpty()) return
        compose.onNode(back).performClick()
        compose.waitUntilDoesNotExist(back, TIMEOUT_MS)
    }

    fun scrollToTop() {
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
    }

    /** Makes the whole row of the surah visible. The end of the list can leave it half under the top bar. */
    fun scrollToTestSurah() {
        // The card "Continue" is the first item, so this is the surah before it
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(TEST_SURAH - 1)
    }

    fun isTablet(): Boolean = context.resources.configuration.screenWidthDp >= 840

    /** The boxes above the verses have the same numbers, but also a name. */
    fun tapVerse(verse: Int) {
        val hasName = hasText(text(R.string.from_verse)) or hasText(text(R.string.to_verse)) or
            hasText(text(R.string.go_to_verse))
        compose.onNode(hasText(text(R.string.number, verse)) and hasClickAction() and isInSheet and !hasName)
            .performClick()
    }

    fun openDownloads() {
        press(R.string.menu)
        waitForText(R.string.downloads)
        compose.onNodeWithText(text(R.string.downloads)).performClick()
        waitFor(hasContentDescription(text(R.string.back)))
    }

    fun openAbout() {
        waitForText(testReciter.name)
        press(R.string.menu)
        waitForText(R.string.about)
        compose.onNodeWithText(text(R.string.about)).performClick()
        waitForText(R.string.about_text)
    }

    /** A sheet has a window of its own, and the list of surahs behind it has numbers too. */
    private val isInSheet = hasAnyAncestor(hasAnyDescendant(hasText(text(R.string.which_verses)))) or
        hasAnyAncestor(hasAnyDescendant(hasText(text(R.string.go_to_verse)) and !hasClickAction()))

    private fun isPractising(): Boolean =
        compose.onAllNodesWithText(text(R.string.practise)).fetchSemanticsNodes().isNotEmpty()

    fun downloadTestSurahFromList() {
        scrollToSurah()
        val isDownloaded = compose.onAllNodes(downloadedSurah).fetchSemanticsNodes().isNotEmpty()
        if (!isDownloaded) pressDownloadOfTestSurah()
        waitFor(downloadedSurah)
    }

    fun pressDownloadOfTestSurah() {
        compose.onNode(hasContentDescription(text(R.string.download)) and hasAnyAncestor(surah)).performClick()
    }

    fun tapTestSurah() {
        scrollToSurah()
        compose.onNode(surah).performClick()
    }

    private fun scrollToSurah() {
        waitFor(hasScrollToNodeAction())
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(surah)
    }

    fun press(@StringRes button: Int) {
        compose.onNodeWithContentDescription(text(button)).performClick()
    }

    /** The name of the reciter is above the list, and in the sheet that it opens. */
    fun chooseReciter(from: Reciter, to: Reciter) {
        waitFor(hasText(text(from.name)) and hasClickAction())
        compose.onNode(hasText(text(from.name)) and hasClickAction()).performClick()
        waitForText(to.name)
        compose.onNodeWithText(text(to.name)).performClick()
        compose.waitUntilDoesNotExist(hasText(text(from.name)), TIMEOUT_MS)
    }

    fun chooseMode(@StringRes mode: Int) {
        // The word is in the ring as well
        val button = hasText(text(mode)) and hasClickAction()
        waitFor(button) // A sheet that is just closing can still cover it
        compose.onNode(button).performClick()
    }

    fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntilAtLeastOneExists(matcher, TIMEOUT_MS)

    fun waitForText(@StringRes id: Int, vararg values: Any) = waitFor(hasText(text(id, *values)))

    fun text(@StringRes id: Int, vararg values: Any): String = context.getString(id, *values)
}
