package app.isma

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

private const val EMAIL = "1992please@gmail.com"
private const val PRIVACY_POLICY = "https://nadernour.github.io/isma/privacy.html"

fun Context.writeToDeveloper() {
    val subject = "${getString(R.string.app_name)} ${BuildConfig.VERSION_NAME}"
    val email = Intent(Intent.ACTION_SENDTO, "mailto:$EMAIL".toUri())
        .putExtra(Intent.EXTRA_SUBJECT, subject)
    // Unlike the email itself, the chooser also opens on a phone without an email app, and says so
    startActivity(Intent.createChooser(email, null))
}

fun Context.openPrivacyPolicy() {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, PRIVACY_POLICY.toUri()))
    } catch (_: ActivityNotFoundException) {
        // Nothing can show a web page on a device without a browser
    }
}
