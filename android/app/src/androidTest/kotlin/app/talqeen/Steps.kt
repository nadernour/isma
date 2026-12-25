package app.talqeen

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.annotation.StringRes
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.platform.app.InstrumentationRegistry
import app.talqeen.data.Reciter
import app.talqeen.data.surahName
import java.io.ByteArrayOutputStream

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
    private val surah = hasText(context.resources.surahName(TEST_SURAH))
    val downloadedSurah = surah and hasStateDescription(text(R.string.downloaded))

    fun openTestSurah() {
        downloadTestSurahFromList()
        compose.onNode(surah).performClick()
        waitFor(hasContentDescription(text(R.string.play)))
    }

    fun downloadTestSurahFromList() {
        waitFor(hasScrollToNodeAction())
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(surah)
        // A tap on a downloaded surah would open it
        val isDownloaded = compose.onAllNodes(downloadedSurah).fetchSemanticsNodes().isNotEmpty()
        if (!isDownloaded) compose.onNode(surah).performClick()
        waitFor(downloadedSurah)
    }

    /** The surah can be half outside the screen, where its button can't be pressed. */
    fun scrollPastTestSurah() {
        val laterSurah = hasText(context.resources.surahName(TEST_SURAH + 2))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(laterSurah)
    }

    fun press(@StringRes button: Int) {
        compose.onNodeWithContentDescription(text(button)).performClick()
    }

    /** The name of the reciter is above the list, and in the sheet that it opens. */
    fun chooseReciter(from: Reciter, to: Reciter) {
        compose.onNode(hasScrollToNodeAction()).performTouchInput { swipeDown() } // Shows the name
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
        compose.onNode(button).performScrollTo().performClick()
    }

    fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntilAtLeastOneExists(matcher, TIMEOUT_MS)

    fun waitForText(@StringRes id: Int, vararg values: Any) = waitFor(hasText(text(id, *values)))

    fun text(@StringRes id: Int, vararg values: Any): String = context.getString(id, *values)
}
