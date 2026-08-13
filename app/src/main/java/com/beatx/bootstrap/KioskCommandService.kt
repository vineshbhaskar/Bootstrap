package com.beatx.bootstrap

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * Foreground service that keeps the Firebase Firestore listener alive.
 *
 * Without this service, the Firestore listener registered in MainActivity
 * would die as soon as BEATX moved to the foreground (Bootstrap moved to background).
 * With this service running, remote commands (showUnlock, endKiosk) are received
 * immediately — even while the patient is inside the BEATX app.
 *
 * The notification is SILENT and not visible to the patient because kiosk mode
 * disables the status bar. It exists only to satisfy Android's foreground-service rule.
 *
 * Lifecycle:
 *   Started  → when kiosk mode is enabled  (MainActivity.onResume / KioskPolicy.enableKiosk)
 *   Stopped  → when kiosk mode is disabled (KioskPolicy.disableKiosk)
 */
class KioskCommandService : Service() {

    private val handler  = Handler(Looper.getMainLooper())
    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            FirebaseSync.heartbeat(applicationContext)
            handler.postDelayed(this, HEARTBEAT_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        Log.i(TAG, "Service started — Firebase listener active")

        // Connect to Firebase and start listening for commands.
        FirebaseSync.start(applicationContext)
        // First heartbeat after 5 minutes, then repeat.
        handler.postDelayed(heartbeatRunnable, HEARTBEAT_MS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int =
        START_STICKY   // Restart automatically if killed by the OS.

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(heartbeatRunnable)
        FirebaseSync.stop()
        Log.i(TAG, "Service stopped")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ── Notification (required for foreground service) ─────────────────────────

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Kiosk Monitor",
            NotificationManager.IMPORTANCE_MIN   // No sound, no pop-up, no badge.
        ).apply {
            description = "Keeps device management active"
            setShowBadge(false)
        }
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun buildNotification() =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Device managed")
            .setContentText("Bootstrap kiosk active")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .build()

    // ── Companion ──────────────────────────────────────────────────────────────

    companion object {
        private const val TAG          = "KioskCmdService"
        private const val CHANNEL_ID   = "kiosk_monitor"
        private const val NOTIF_ID     = 1001
        private const val HEARTBEAT_MS = 5 * 60 * 1000L  // 5 minutes

        fun start(context: Context) {
            context.startForegroundService(Intent(context, KioskCommandService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KioskCommandService::class.java))
        }
    }
}
