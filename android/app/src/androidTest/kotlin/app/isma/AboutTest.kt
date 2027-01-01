package app.isma

import android.app.Activity
import android.app.Instrumentation.ActivityMonitor
import android.app.Instrumentation.ActivityResult
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

class AboutTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val steps = Steps(compose)

    @Test
    fun contactUsStartsAnEmail() = assertOpens(R.string.contact_us, IntentFilter(Intent.ACTION_CHOOSER))

    @Test
    fun theProjectOpensInTheBrowser() = assertOpens(R.string.project, page("github.com"))

    @Test
    fun theSourceOfTheQuranOpensInTheBrowser() = assertOpens(R.string.tanzil, page("tanzil.net"))

    @Test
    fun bothWaysBackLeadToTheSurahs() {
        steps.openAbout()
        steps.press(R.string.back)
        steps.waitForText(testReciter.name)

        steps.openAbout()
        Espresso.pressBack()
        steps.waitForText(testReciter.name)
    }

    @Test
    fun theVersionIsAtTheEnd() {
        steps.openAbout()
        compose.onNodeWithText(steps.text(R.string.version, BuildConfig.VERSION_NAME))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun withoutABrowserTheAppStaysOpen() {
        var tries = 0
        val phone = object : ContextWrapper(testApp) {
            override fun startActivity(intent: Intent) {
                tries++
                throw ActivityNotFoundException()
            }
        }
        compose.runOnUiThread { (phone as Context).openPage("https://tanzil.net") }
        assertEquals(1, tries)
    }

    private fun page(host: String) = IntentFilter(Intent.ACTION_VIEW).apply {
        addDataScheme("https")
        addDataAuthority(host, null)
    }

    /** The other app doesn't really open, so the emulator needs no browser and no email. */
    private fun assertOpens(@StringRes row: Int, expected: IntentFilter) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val monitor = ActivityMonitor(expected, ActivityResult(Activity.RESULT_OK, null), true)
        instrumentation.addMonitor(monitor)
        try {
            steps.openAbout()
            compose.onNodeWithText(steps.text(row)).performScrollTo().performClick()
            compose.waitUntil(5_000) { monitor.hits == 1 }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }
}
