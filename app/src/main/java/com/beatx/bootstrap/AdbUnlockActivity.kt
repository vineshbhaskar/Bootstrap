package com.beatx.bootstrap

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity

/**
 * Emergency ADB escape hatch — requires BOTH USB debugging AND the correct admin PIN.
 *
 * Usage (phone locked in kiosk, USB cable connected, ADB debugging on):
 *
 *   adb shell am start -n com.beatx.bootstrap/.AdbUnlockActivity --es pin "1234"
 *
 * ✅ Correct PIN → disableKiosk() + opens AdminActivity (full admin panel).
 * ❌ Wrong PIN   → silent no-op. A 1 s delay is added to slow brute-force attempts.
 *
 * Security model:
 *   • Attacker needs physical USB access  AND  the admin PIN.
 *   • 1-second throttle per attempt; 4-digit PIN → ~3 h to brute-force.
 *   • For higher security: use a longer PIN (AdminActivity → Change PIN).
 */
class AdbUnlockActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pin = intent.getStringExtra("pin") ?: run {
            Log.w(TAG, "No PIN provided — ignoring")
            finish()
            return
        }

        if (PinManager.isCorrect(this, pin)) {
            Log.i(TAG, "ADB unlock: correct PIN — disabling kiosk")
            stopLockTask()
            KioskPolicy(this).disableKiosk()
            startActivity(
                Intent(this, AdminActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
            )
        } else {
            Log.w(TAG, "ADB unlock: wrong PIN — ignoring")
            // Throttle to slow automated brute-force attempts over ADB.
            Thread.sleep(1_000)
        }

        finish()
    }

    companion object {
        private const val TAG = "AdbUnlock"
    }
}
