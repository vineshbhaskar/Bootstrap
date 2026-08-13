package com.beatx.bootstrap

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log

/**
 * Periodic update check. AlarmManager fires this every ~6h (inexact, to be battery-kind).
 * Triggered by:
 *   - BootstrapAdminReceiver.onEnabled (right after Bootstrap becomes Device Owner)
 *   - BootstrapAdminReceiver.onReceive(BOOT_COMPLETED) (every reboot)
 */
class UpdateCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "Update check fired (action=${intent.action})")
        val pending = goAsync()
        Thread {
            try {
                Updater.checkAndInstall(context)
            } catch (t: Throwable) {
                Log.e(TAG, "Update check threw", t)
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        private const val TAG = "UpdateCheck"
        private const val ACTION_CHECK = "com.beatx.bootstrap.action.CHECK_UPDATE"
        private const val REQUEST_CODE = 4711

        fun schedule(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = pendingIntent(context)

            // First tick: 60s after scheduling (gives the device time to settle post-boot).
            // Repeat: every 6h, inexact (battery-friendly; OS may delay by up to ~10%).
            val first = SystemClock.elapsedRealtime() + 60_000L
            val intervalMs = 6L * 60L * 60L * 1000L

            am.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                first,
                intervalMs,
                pi
            )
            Log.i(TAG, "Update check scheduled every 6h, first in 60s")
        }

        fun unschedule(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pendingIntent(context))
            Log.i(TAG, "Update check alarm cancelled")
        }

        private fun pendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, UpdateCheckReceiver::class.java).apply {
                action = ACTION_CHECK
                setPackage(context.packageName)
            }
            // FLAG_IMMUTABLE safe on all our supported API levels (minSdk=26, added in API 23).
            return PendingIntent.getBroadcast(
                context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
