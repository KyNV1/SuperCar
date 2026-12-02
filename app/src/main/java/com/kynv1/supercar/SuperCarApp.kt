package com.kynv1.supercar

import android.app.Application
import com.kynv1.supercar.di.AppContainer
import com.kynv1.supercar.notification.NotificationChannels

/** Application entry point; owns the hand-wired [AppContainer] shared by all features. */
class SuperCarApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.create(this)
    }
}
