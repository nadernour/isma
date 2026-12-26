package app.isma

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

private const val EMAIL = "1992please@gmail.com"

fun Context.writeToDeveloper() {
    val subject = "${getString(R.string.app_name)} ${BuildConfig.VERSION_NAME}"
    val email = Intent(Intent.ACTION_SENDTO, "mailto:$EMAIL".toUri())
        .putExtra(Intent.EXTRA_SUBJECT, subject)
    // Unlike the email itself, the chooser also opens on a phone without an email app, and says so
    startActivity(Intent.createChooser(email, null))
}
