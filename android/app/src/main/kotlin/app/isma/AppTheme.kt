package app.isma

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.content.res.Configuration
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val PREFERENCES = "app_theme"
private const val THEME_KEY = "theme"

/** The colors of the screens. For Android, black is dark too. */
enum class AppTheme { PHONE, LIGHT, DARK, BLACK }

/** What the user chose in the app. */
val Context.appTheme: AppTheme
    get() {
        val name = themePreferences.getString(THEME_KEY, null)
        return AppTheme.entries.find { it.name == name } ?: AppTheme.PHONE
    }

/** The same, and again after every change. Between dark and black, Android doesn't start the screen again. */
val Context.appThemes: Flow<AppTheme>
    get() = callbackFlow {
        val listener = OnSharedPreferenceChangeListener { _, _ -> trySend(appTheme) }
        themePreferences.registerOnSharedPreferenceChangeListener(listener)
        send(appTheme)
        awaitClose { themePreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

private val Context.themePreferences
    get() = applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

/**
 * Shows the app in this theme from now on.
 *
 * Since Android 12 the system knows it too, so that the app already starts in the right color.
 */
fun Activity.switchTheme(theme: AppTheme) {
    themePreferences.edit(commit = true) { putString(THEME_KEY, theme.name) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (theme) {
                AppTheme.PHONE -> UiModeManager.MODE_NIGHT_AUTO
                AppTheme.LIGHT -> UiModeManager.MODE_NIGHT_NO
                AppTheme.DARK, AppTheme.BLACK -> UiModeManager.MODE_NIGHT_YES
            },
        )
    } else {
        recreate()
    }
}

/** Returns a context with the colors of the theme that the user chose. */
fun Context.withAppTheme(): Context {
    val nightMode = when (appTheme) {
        AppTheme.PHONE -> return this
        AppTheme.LIGHT -> Configuration.UI_MODE_NIGHT_NO
        AppTheme.DARK, AppTheme.BLACK -> Configuration.UI_MODE_NIGHT_YES
    }
    val configuration = Configuration().apply {
        uiMode = nightMode
        // Otherwise the new context has the language of the phone, not the one chosen in the app
        setLocales(resources.configuration.locales)
    }
    return createConfigurationContext(configuration)
}
