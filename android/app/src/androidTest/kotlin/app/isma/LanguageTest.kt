package app.isma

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
    fun theMenuSwitchesTheWholeAppToEveryLanguage() {
        val steps = Steps(compose)
        steps.waitFor(hasText("Al-Fatihah"))
        steps.waitFor(hasText("7 verses"))

        choose(steps, menu = "Menu", language = "Language", name = "العربية")
        steps.waitFor(hasText("الفاتحة"))
        steps.waitFor(hasText("٧ آيات"))
        steps.waitFor(hasText("٠٫٢ م.ب"))

        choose(steps, menu = "القائمة", language = "اللغة", name = "Bahasa Indonesia")
        steps.waitFor(hasText("An-Nisa'"))
        steps.waitFor(hasText("7 ayat"))
        steps.waitFor(hasText("0,2 MB"))

        choose(steps, menu = "Menu", language = "Bahasa", name = "English")
        steps.waitFor(hasText("7 verses"))
    }

    private fun choose(steps: Steps, menu: String, language: String, name: String) {
        compose.onNodeWithContentDescription(menu).performClick()
        steps.waitFor(hasText(language))
        compose.onNodeWithText(language).performClick()
        steps.waitFor(hasText(name))
        compose.onNodeWithText(name).performClick()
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
