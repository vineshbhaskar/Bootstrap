package com.beatx.bootstrap

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.os.Bundle
import android.os.UserManager
import android.util.Log

/**
 * Temporarily lifts the DISALLOW_INSTALL_APPS restriction so ADB can push updates.
 * Bootstrap re-applies the restriction automatically on next resume / reboot.
 *
 * Usage (from PC while USB debug is on):
 *   adb shell am start -n com.beatx.bootstrap/.DevUnlockActivity
 *   adb install -r new-bootstrap.apk   (or beatx.apk)
 *   -- restriction is re-applied next time Bootstrap comes to foreground --
 */
class DevUnlockActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val dpm = getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = BootstrapAdminReceiver.componentName(this)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_APPS)
            Log.i("DevUnlock", "DISALLOW_INSTALL_APPS lifted — safe to adb install now")
        } catch (e: Exception) {
            Log.e("DevUnlock", "Failed to lift restriction", e)
        }
        finish()
    }
}
