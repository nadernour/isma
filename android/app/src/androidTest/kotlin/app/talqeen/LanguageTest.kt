package app.talqeen

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

class LanguageTest {
    @get:Rule(order = 0)
    val freshApp = FreshAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @AfterTest
    fun followPhoneAgain() = compose.runOnUiThread { compose.activity.switchLanguage(null) }

    @Test
    fun oneTapSwitchesTheWholeAppToArabicAndBack() {
        val steps = Steps(compose)
        steps.waitFor(hasText("Al-Fatihah"))
        steps.waitFor(hasText("7 verses"))

        steps.press(R.string.more_options)
        steps.waitFor(hasText("العربية"))
        compose.onNodeWithText("العربية").performClick()
        steps.waitFor(hasText("الفاتحة"))
        steps.waitFor(hasText("٧ آيات"))
        steps.waitFor(hasText("٠٫٢ م.ب"))

        compose.onNodeWithContentDescription("خيارات أخرى").performClick()
        steps.waitFor(hasText("English"))
        compose.onNodeWithText("English").performClick()
        steps.waitFor(hasText("Al-Fatihah"))
    }

    @Test
    fun arabicIsWrittenWithArabicDigitsInEveryCountry() {
        for (language in listOf("ar", "ar-EG", "ar-SA", "ar-AE", "ar-MA")) {
            assertEquals("الآية ١٢٠", verse(language), language)
        }
        assertEquals("Verse 120", verse("en-US"))
    }

    private fun verse(language: String): String =
        testApp.withLanguage(Locale.forLanguageTag(language)).getString(R.string.verse, 120)
}
