package app.isma.ui

import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** The page about the app has its verse in the texts of the app, and not from the Quran's file. */
class AboutTextTest {
    private fun verse(language: String, place: String) =
        File("../../app_data/assets/quran/$language.txt").useLines { lines ->
            lines.first { it.startsWith("$place|") }.removePrefix("$place|")
        }

    private fun text(folder: String, name: String): String {
        val texts = File("src/main/res/$folder/strings.xml").readText()
        return checkNotNull(Regex("""<string name="$name"[^>]*>(.*)</string>""").find(texts)).groupValues[1]
    }

    @Test
    fun noLetterOfTheQuranIsChanged() {
        assertEquals(verse("arabic", "1|1"), text("values", "about_basmala"))
        assertEquals(verse("arabic", "75|18"), text("values", "about_verse"))
    }

    @Test
    fun theVersionHasTheDigitsOfTheLanguage() {
        assertEquals("1.10", versionFor(Locale.ENGLISH, "1.10"))
        assertEquals("١.١٠", versionFor(Locale.forLanguageTag("ar-u-nu-arab"), "1.10"))
    }

    @Test
    fun theTranslationsAreNotChanged() {
        assertEquals(verse("english", "75|18"), text("values", "about_verse_meaning"))
        assertEquals(verse("indonesian", "75|18"), text("values-in", "about_verse_meaning"))
    }
}
