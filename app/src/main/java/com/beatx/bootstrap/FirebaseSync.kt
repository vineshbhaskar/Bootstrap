package com.beatx.bootstrap

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * Handles all Firebase interaction:
 *  • Signs in anonymously (device doesn't need an admin account).
 *  • Registers / updates this device's document in Firestore → visible in web dashboard.
 *  • Listens for remote commands written by the web dashboard.
 *
 * Commands the web dashboard can send:
 *   showUnlock    → PinActivity(ACTION_DISABLE_KIOSK) pops up on the phone.
 *   endKiosk      → disableKiosk() immediately, AdminActivity opens.
 *   wipeAndRelease→ clearDeviceOwnerApp() — removes Bootstrap as Device Owner.
 */
object FirebaseSync {

    private const val TAG        = "FirebaseSync"
    private const val COLLECTION = "devices"

    private val auth: FirebaseAuth        get() = FirebaseAuth.getInstance()
    private val db:   FirebaseFirestore   get() = FirebaseFirestore.getInstance()

    private var commandListener: ListenerRegistration? = null

    // ── Device ID ─────────────────────────────────────────────────────────────

    /** Stable identifier — ANDROID_ID is unique per device + user and survives reboots. */
    fun deviceId(context: Context): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?: "unknown"

    // ── Start ─────────────────────────────────────────────────────────────────

    /**
     * Call once when the app starts (or when kiosk is enabled).
     * Signs in anonymously → registers the device → starts command listener.
     */
    fun start(context: Context) {
        if (auth.currentUser != null) {
            // Already signed in — just ensure listener is running.
            registerDevice(context)
            startCommandListener(context)
            return
        }
        auth.signInAnonymously()
            .addOnSuccessListener {
                Log.i(TAG, "Anonymous sign-in OK — uid=${it.user?.uid}")
                registerDevice(context)
                startCommandListener(context)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Anonymous sign-in failed: ${e.message}")
            }
    }

    // ── Stop ──────────────────────────────────────────────────────────────────

    fun stop() {
        commandListener?.remove()
        commandListener = null
        Log.i(TAG, "Command listener stopped")
    }

    // ── Device registration ────────────────────────────────────────────────────

    /**
     * Write / merge device info into Firestore.
     * The web dashboard reads these fields to populate the device cards.
     */
    fun registerDevice(context: Context) {
        val id = deviceId(context)
        val data = hashMapOf<String, Any?>(
            "deviceModel"    to "${Build.MANUFACTURER} ${Build.MODEL}",
            "androidVersion" to Build.VERSION.RELEASE,
            "appVersion"     to BuildConfig.VERSION_NAME,
            "status"         to if (KioskPrefs.isEnabled(context)) "active" else "released",
            "kioskTarget"    to BuildConfig.BEATX_PACKAGE,
            "kioskAppLabel"  to "BEATX",
            "batteryLevel"   to getBatteryLevel(context),
            "lastSeenAt"     to com.google.firebase.firestore.FieldValue.serverTimestamp(),
        )
        db.collection(COLLECTION).document(id)
            .set(data, SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "registerDevice failed: ${it.message}") }
    }

    // ── Heartbeat ─────────────────────────────────────────────────────────────

    /** Call every ~5 min to keep lastSeenAt fresh (determines Online/Offline in dashboard). */
    fun heartbeat(context: Context) {
        val id = deviceId(context)
        val data = mapOf(
            "lastSeenAt"   to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            "batteryLevel" to getBatteryLevel(context),
            "status"       to if (KioskPrefs.isEnabled(context)) "active" else "released",
        )
        db.collection(COLLECTION).document(id)
            .update(data)
            .addOnFailureListener { Log.w(TAG, "heartbeat failed: ${it.message}") }
    }

    // ── Kiosk status update ───────────────────────────────────────────────────

    fun setKioskStatus(context: Context, enabled: Boolean) {
        val id = deviceId(context)
        val data = mutableMapOf<String, Any?>(
            "status"    to if (enabled) "active" else "released",
            "lastSeenAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
        )
        if (enabled) {
            data["lockedAt"] = com.google.firebase.firestore.FieldValue.serverTimestamp()
        }
        db.collection(COLLECTION).document(id)
            .update(data)
            .addOnFailureListener { Log.w(TAG, "setKioskStatus failed: ${it.message}") }
    }

    // ── Command listener ──────────────────────────────────────────────────────

    private fun startCommandListener(context: Context) {
        commandListener?.remove()
        val id = deviceId(context)
        commandListener = db.collection(COLLECTION).document(id)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "Snapshot error: ${err.message}"); return@addSnapshotListener }
                val command = snap?.getString("command") ?: return@addSnapshotListener
                if (command.isBlank()) return@addSnapshotListener
                Log.i(TAG, "Remote command received: $command")
                handleCommand(context, command)
                // Clear the command so it isn't re-executed on next snapshot.
                snap.reference.update("command", null, "commandAt", null)
            }
    }

    // ── Command execution ─────────────────────────────────────────────────────

    private fun handleCommand(context: Context, command: String) {
        when (command) {

            "showUnlock" -> {
                // Show PIN screen on top of whatever is running (e.g. BEATX).
                context.startActivity(
                    Intent(context, PinActivity::class.java).apply {
                        putExtra(PinActivity.EXTRA_ACTION, PinActivity.ACTION_DISABLE_KIOSK)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                )
            }

            "endKiosk" -> {
                // Direct unlock — no PIN required from web dashboard.
                // disableKiosk() saves state; then bring MainActivity to front.
                // MainActivity.onResume() sees kiosk=OFF, calls stopLockTask(), then
                // opens AdminActivity — this is the only safe way to exit lock-task
                // from a background service (stopLockTask must be called from an Activity).
                KioskPolicy(context).disableKiosk()
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    }
                )
            }

            "wipeAndRelease" -> {
                // Remove Bootstrap as Device Owner entirely. Phone returns to normal Android.
                context.startActivity(
                    Intent(context, SelfClearActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }

            else -> Log.w(TAG, "Unknown command: $command")
        }
    }

    // ── Battery helper ────────────────────────────────────────────────────────

    private fun getBatteryLevel(context: Context): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }
}
