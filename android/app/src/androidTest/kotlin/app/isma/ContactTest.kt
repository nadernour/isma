package app.isma

import android.app.Activity
import android.app.Instrumentation.ActivityMonitor
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.test.Test
import org.junit.Rule

class ContactTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun contactUsStartsAnEmail() = assertOpens(R.string.contact_us, IntentFilter(Intent.ACTION_CHOOSER))

    @Test
    fun privacyPolicyOpensItsPage() {
        val page = IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("https")
            addDataAuthority("nadernour.github.io", null)
        }
        assertOpens(R.string.privacy_policy, page)
    }

    /** The other app doesn't really open, so the emulator needs no browser and no email. */
    private fun assertOpens(@StringRes menuItem: Int, expected: IntentFilter) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val monitor = ActivityMonitor(expected, ActivityResult(Activity.RESULT_OK, null), true)
        instrumentation.addMonitor(monitor)
        try {
            val steps = Steps(compose)
            steps.waitForText(R.string.download_all)
            steps.press(R.string.more_options)
            steps.waitForText(menuItem)
            compose.onNodeWithText(steps.text(menuItem)).performClick()
            compose.waitUntil(5_000) { monitor.hits == 1 }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }
}
