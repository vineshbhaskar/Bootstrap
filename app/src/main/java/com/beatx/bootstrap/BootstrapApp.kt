package com.beatx.bootstrap

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import com.google.firebase.FirebaseApp

class BootstrapApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Firebase must be initialised before any FirebaseSync call.
        FirebaseApp.initializeApp(this)

        // On fresh install (or after kiosk is disabled), MainActivity must NOT act as the HOME
        // launcher — Samsung's launcher should own the Home button.
        // enableKiosk() re-enables it when kiosk is turned on.
        if (!KioskPrefs.isEnabled(this)) {
            runCatching {
                packageManager.setComponentEnabledSetting(
                    ComponentName(this, MainActivity::class.java),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
