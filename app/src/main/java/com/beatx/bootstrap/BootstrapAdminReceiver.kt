package com.beatx.bootstrap

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

class BootstrapAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.i(TAG, "Device admin enabled")
        // Only re-apply an already-active kiosk here.
        // QR provisioning path: PROFILE_PROVISIONING_COMPLETE fires next and calls enableKiosk().
        // ADB path: admin opens the app and enables kiosk manually.
        if (KioskPrefs.isEnabled(context)) {
            KioskPolicy(context).enableKiosk()
        }
        UpdateCheckReceiver.schedule(context)
    }

    /**
     * Called after QR-code / NFC fully-managed-device provisioning completes.
     * Bootstrap is now Device Owner — auto-enable kiosk so the device is locked
     * immediately without any manual step.  Default PIN is 1234 (admin changes it later).
     */
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        Log.i(TAG, "QR provisioning complete — auto-enabling kiosk")
        handleProvisioningComplete(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                // Re-apply on every boot — cheap, idempotent, survives OS updates.
                KioskPolicy(context).applyAll()
                UpdateCheckReceiver.schedule(context)
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            // Fallback for devices that send the action string instead of calling the override.
            "android.app.action.PROFILE_PROVISIONING_COMPLETE" -> {
                handleProvisioningComplete(context)
            }
        }
    }

    private fun handleProvisioningComplete(context: Context) {
        KioskPolicy(context).enableKiosk()
        UpdateCheckReceiver.schedule(context)
        context.startActivity(
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
        )
    }

    companion object {
        private const val TAG = "BootstrapAdmin"
        fun componentName(context: Context): ComponentName =
            ComponentName(context, BootstrapAdminReceiver::class.java)
    }
}
