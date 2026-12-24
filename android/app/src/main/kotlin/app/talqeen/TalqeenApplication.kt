package app.talqeen

import android.app.Application

open class TalqeenApplication : Application() {
    open val container: AppContainer by lazy { AppContainer(this) }
}
