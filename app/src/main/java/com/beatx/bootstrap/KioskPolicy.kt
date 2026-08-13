package com.beatx.bootstrap

import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import android.util.Log

class KioskPolicy(private val context: Context) {

    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val admin = BootstrapAdminReceiver.componentName(context)

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(context.packageName)

    // ── Kiosk ON ──────────────────────────────────────────────────────────────

    fun enableKiosk() {
        if (!isDeviceOwner()) { Log.w(TAG, "Not device owner"); return }

        // Re-enable MainActivity so it can act as the HOME launcher.
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, MainActivity::class.java),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }.onFailure { Log.w(TAG, "enableMainActivity failed", it) }

        // Force Bootstrap as persistent HOME launcher.
        runCatching {
            val homeFilter = IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            dpm.addPersistentPreferredActivity(
                admin, homeFilter,
                ComponentName(context, MainActivity::class.java)
            )
        }.onFailure { Log.w(TAG, "addPersistentPreferredActivity failed", it) }

        // Lock-task whitelist — Bootstrap + any whitelisted BEATX/other apps.
        val whitelist = (KioskPrefs.getWhitelistedApps(context) + context.packageName).toTypedArray()
        runCatching { dpm.setLockTaskPackages(admin, whitelist) }
            .onFailure { Log.w(TAG, "setLockTaskPackages failed", it) }

        // Restrictions — safe set that doesn't block ADB.
        val restrictions = listOf(
            UserManager.DISALLOW_ADD_USER,
            UserManager.DISALLOW_FACTORY_RESET,
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_MODIFY_ACCOUNTS,
            UserManager.DISALLOW_CONFIG_VPN,
            UserManager.DISALLOW_CONFIG_TETHERING,
            // Not set: DISALLOW_AIRPLANE_MODE (tile removed; let system manage it)
            // Not set: DISALLOW_INSTALL_APPS (blocks ADB on Android 16)
            // Not set: DISALLOW_DEBUGGING_FEATURES (keep USB debug)
            // Not set: DISALLOW_CONFIG_WIFI (patient may need to choose network)
        )
        for (r in restrictions) {
            runCatching { dpm.addUserRestriction(admin, r) }
                .onFailure { Log.w(TAG, "addUserRestriction($r) failed", it) }
        }

        // Auto-grant runtime permissions — no nag popups in kiosk.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                dpm.setPermissionPolicy(admin, DevicePolicyManager.PERMISSION_POLICY_AUTO_GRANT)
            }.onFailure { Log.w(TAG, "setPermissionPolicy failed", it) }
        }

        // Explicitly grant runtime permissions so WiFi/BT features work without dialogs.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val permsToGrant = buildList {
                add(android.Manifest.permission.ACCESS_FINE_LOCATION)   // WiFi scan + SSID
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(android.Manifest.permission.BLUETOOTH_CONNECT)  // BT enable/disable/scan
                    add(android.Manifest.permission.BLUETOOTH_SCAN)     // BT device discovery
                }
            }
            for (perm in permsToGrant) {
                runCatching {
                    dpm.setPermissionGrantState(
                        admin, context.packageName, perm,
                        DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED
                    )
                }.onFailure { Log.w(TAG, "grantPermission($perm) failed", it) }
            }
        }

        // Allow status bar + notification shade pull-down (WiFi/Bluetooth toggles work).
        // Settings gear in quick-settings is automatically blocked — Settings is not whitelisted.
        // setLockTaskFeatures requires API 28; our device is Android 16 so always present.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dpm.setLockTaskFeatures(
                    admin,
                    // SYSTEM_INFO   → status bar (battery/wifi/clock) visible.
                    // HOME          → required on Samsung to keep the status bar visible.
                    //                  Nav bar buttons are harmless in lock task:
                    //                  Home → kiosk grid, Back → no-op, Recents → blocked.
                    // NOTIFICATIONS → notification shade accessible.
                    DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO or
                        DevicePolicyManager.LOCK_TASK_FEATURE_HOME or
                        DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS
                )
            }.onFailure { Log.w(TAG, "setLockTaskFeatures failed", it) }
        }

        // Disable lock screen — phone wakes directly into kiosk, no swipe/PIN to unlock.
        runCatching { dpm.setKeyguardDisabled(admin, true) }
            .onFailure { Log.w(TAG, "setKeyguardDisabled(true) failed", it) }

        KioskPrefs.setEnabled(context, true)
        KioskCommandService.start(context)           // keep Firebase listener alive in background
        runCatching { FirebaseSync.setKioskStatus(context, true) }
        Log.i(TAG, "Kiosk enabled")
    }

    // ── Kiosk OFF ─────────────────────────────────────────────────────────────

    fun disableKiosk() {
        if (!isDeviceOwner()) { Log.w(TAG, "Not device owner"); return }

        // Let the default Samsung launcher take over HOME again.
        runCatching { dpm.clearPackagePersistentPreferredActivities(admin, context.packageName) }
            .onFailure { Log.w(TAG, "clearPersistentPreferred failed", it) }

        // Clear lock-task whitelist.
        runCatching { dpm.setLockTaskPackages(admin, emptyArray()) }
            .onFailure { Log.w(TAG, "clearLockTaskPackages failed", it) }

        // Lift all user restrictions.
        val restrictions = listOf(
            UserManager.DISALLOW_ADD_USER,
            UserManager.DISALLOW_FACTORY_RESET,
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_MODIFY_ACCOUNTS,
            UserManager.DISALLOW_CONFIG_VPN,
            UserManager.DISALLOW_CONFIG_TETHERING,
        )
        for (r in restrictions) {
            runCatching { dpm.clearUserRestriction(admin, r) }
                .onFailure { Log.w(TAG, "clearUserRestriction($r) failed", it) }
        }

        // Reset lock-task features (re-enables full status bar + quick settings).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE) }
                .onFailure { Log.w(TAG, "clearLockTaskFeatures failed", it) }
        }

        // Disable MainActivity as HOME launcher → Samsung's launcher takes over immediately.
        // Admin panel is still accessible via the Bootstrap icon in the app drawer (AdminActivity).
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, MainActivity::class.java),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }.onFailure { Log.w(TAG, "disableMainActivity failed", it) }

        // Re-enable lock screen so the phone is protected after kiosk ends.
        runCatching { dpm.setKeyguardDisabled(admin, false) }
            .onFailure { Log.w(TAG, "setKeyguardDisabled(false) failed", it) }

        KioskPrefs.setEnabled(context, false)
        KioskCommandService.stop(context)            // no longer need background listener
        UpdateCheckReceiver.unschedule(context)      // stop battery-draining alarm
        runCatching { FirebaseSync.setKioskStatus(context, false) }
        Log.i(TAG, "Kiosk disabled — normal Android restored")
    }

    /** Called on every boot to restore the last saved kiosk state. */
    fun applyAll() {
        if (KioskPrefs.isEnabled(context)) enableKiosk() else disableKiosk()
    }

    companion object {
        private const val TAG = "KioskPolicy"
    }
}
