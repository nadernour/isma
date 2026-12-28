package app.isma

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

private const val PREFERENCES = "app_language"
private const val LANGUAGE_KEY = "language"

/** The languages of the app. Each has its name in that language, so that everyone finds their own. */
val appLanguages = listOf("ar" to "العربية", "en" to "English", "id" to "Bahasa Indonesia")

/**
 * The language that the user chose in the app, or null while it follows the phone.
 *
 * Since Android 13 the system keeps this choice, and also offers it in its own settings.
 */
private var Context.chosenLanguage: String?
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getSystemService(LocaleManager::class.java).applicationLocales[0]?.toLanguageTag()
    } else {
        languagePreferences.getString(LANGUAGE_KEY, null)
    }
    set(value) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags(value.orEmpty())
        } else {
            languagePreferences.edit(commit = true) { putString(LANGUAGE_KEY, value) }
        }
    }

private val Context.languagePreferences
    get() = applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

/** Shows the app in this language from now on, or in that of the phone if it is null. */
fun Activity.switchLanguage(language: String?) {
    chosenLanguage = language
    // Newer versions of Android do this by themselves
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recreate()
}

/** Returns a context with the texts in the language of the app. */
fun Context.withAppLanguage(): Context =
    withLanguage(chosenLanguage?.let(Locale::forLanguageTag) ?: resources.configuration.locales[0])

/**
 * Returns a context with the texts in this language.
 *
 * Arabic always has the digits ٠١٢. By default that depends on the country: phones in the Emirates
 * or Morocco use 012.
 */
fun Context.withLanguage(locale: Locale): Context {
    val withDigits = when (locale.language) {
        "ar" -> Locale.Builder().setLocale(locale).setUnicodeLocaleKeyword("nu", "arab").build()
        else -> locale
    }
    return createConfigurationContext(Configuration().apply { setLocale(withDigits) })
}
