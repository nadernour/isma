package app.isma

import android.app.Application

open class IsmaApplication : Application() {
    open val container: AppContainer by lazy { AppContainer(this) }
}
