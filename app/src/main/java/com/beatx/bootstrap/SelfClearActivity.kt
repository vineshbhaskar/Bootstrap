package com.beatx.bootstrap

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.os.Bundle
import android.util.Log

/**
 * Rescue activity — clears Bootstrap as Device Owner and exits kiosk.
 *
 * Run from PC (USB debug must be on):
 *   adb shell am start -n com.beatx.bootstrap/.SelfClearActivity
 *
 * Device returns to normal Android immediately. No factory reset needed.
 */
class SelfClearActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val dpm = getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager
            dpm.clearDeviceOwnerApp(packageName)
            Log.i("SelfClear", "Bootstrap Device Owner cleared — kiosk exited")
        } catch (e: Exception) {
            Log.e("SelfClear", "Failed to clear Device Owner", e)
        }
        finish()
    }
}
