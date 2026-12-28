package app.isma

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import kotlin.test.Test
import kotlin.test.assertFalse
import org.junit.Rule

class ScreenOnTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun screenStaysOnOnlyWhileThePracticePlays() = with(Steps(compose)) {
        openTestSurah()
        assertFalse(isScreenKeptOn())

        press(R.string.play)
        compose.waitUntil(20_000) { isScreenKeptOn() }
        press(R.string.pause)
        compose.waitUntil(20_000) { !isScreenKeptOn() }

        press(R.string.play)
        compose.waitUntil(20_000) { isScreenKeptOn() }
        if (!isTablet()) { // There, the practice stays beside the list
            goBack()
            waitFor(hasContentDescription(text(R.string.menu)))
            compose.waitUntil(20_000) { !isScreenKeptOn() }
        }
    }

    private fun isScreenKeptOn(): Boolean =
        compose.runOnUiThread { compose.activity.window.decorView.keepsScreenOn() }

    private fun View.keepsScreenOn(): Boolean =
        keepScreenOn || this is ViewGroup && (0..<childCount).any { getChildAt(it).keepsScreenOn() }
}
