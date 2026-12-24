package app.talqeen

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.runner.AndroidJUnitRunner

/** Runs the tests with an app that downloads from [RecitationServer] instead of the internet. */
class TalqeenTestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        classLoader: ClassLoader,
        className: String,
        context: Context,
    ): Application = super.newApplication(classLoader, TestApplication::class.java.name, context)

    override fun newActivity(
        classLoader: ClassLoader,
        className: String,
        intent: Intent,
    ): Activity = super.newActivity(classLoader, className, intent).also { activity ->
        configuration?.let(activity::applyOverrideConfiguration)
    }

    companion object {
        /** The language and brightness of the next screens, or null for those of the device. */
        var configuration: Configuration? = null
    }
}

class TestApplication : TalqeenApplication() {
    val server = RecitationServer()

    override val container by lazy { AppContainer(this, soundUrl = server.url) }
}

val testApp: TestApplication
    get() = ApplicationProvider.getApplicationContext()
