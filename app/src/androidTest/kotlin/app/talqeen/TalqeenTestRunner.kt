package app.talqeen

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.runner.AndroidJUnitRunner

/** Runs the tests with an app that downloads from [RecitationServer] instead of the internet. */
class TalqeenTestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        classLoader: ClassLoader,
        className: String,
        context: Context,
    ): Application = super.newApplication(classLoader, TestApplication::class.java.name, context)
}

class TestApplication : TalqeenApplication() {
    val server = RecitationServer()

    override val container by lazy { AppContainer(this, recitationUrl = server.url) }
}

val testApp: TestApplication
    get() = ApplicationProvider.getApplicationContext()
