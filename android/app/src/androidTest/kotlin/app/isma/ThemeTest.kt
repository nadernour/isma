package app.isma

import android.content.res.Configuration
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

class ThemeTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val steps = Steps(compose)

    @AfterTest
    fun followPhoneAgain() = compose.runOnUiThread { compose.activity.switchTheme(AppTheme.PHONE) }

    @Test
    fun darkAndLightAreChosenInTheApp() {
        val ofPhone = nightMode

        choose(R.string.theme_dark)
        compose.waitUntil(20_000) { nightMode == Configuration.UI_MODE_NIGHT_YES }
        assertEquals(AppTheme.DARK, testApp.appTheme)

        choose(R.string.theme_light)
        compose.waitUntil(20_000) { nightMode == Configuration.UI_MODE_NIGHT_NO }

        choose(R.string.theme_phone)
        compose.waitUntil(20_000) { nightMode == ofPhone }
        assertEquals(AppTheme.PHONE, testApp.appTheme)
    }

    private fun choose(theme: Int) {
        steps.waitForText(testReciter.name)
        steps.press(R.string.menu)
        steps.waitForText(R.string.theme)
        compose.onNodeWithText(steps.text(R.string.theme)).performClick()
        steps.waitForText(theme)
        compose.onNodeWithText(steps.text(theme)).performClick()
    }

    private val nightMode: Int
        get() = compose.activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
}
