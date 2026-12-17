package dev.iris.ssh.app

import android.app.Application

class IrisApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AppStrings.init(this)
        container = AppContainer(this)
    }
}
