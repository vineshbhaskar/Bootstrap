package com.beatx.bootstrap

import android.os.Handler
import android.os.Looper

/**
 * Detects 3 volume-down presses within 2 seconds and fires a callback.
 * Used as the hidden admin trigger on all Bootstrap screens.
 *
 * Usage in an Activity:
 *   override fun dispatchKeyEvent(event: KeyEvent): Boolean {
 *       if (volumeGate.onKeyEvent(event)) return true
 *       return super.dispatchKeyEvent(event)
 *   }
 */
class VolumeGate(private val onTriplePress: () -> Unit) {

    private var pressCount = 0
    private val resetHandler = Handler(Looper.getMainLooper())
    private val resetRunnable = Runnable { pressCount = 0 }

    /** Call from dispatchKeyEvent. Returns true (consumes event) if key was a volume-down. */
    fun onKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode != android.view.KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (event.action != android.view.KeyEvent.ACTION_DOWN) return true // consume UP too

        pressCount++
        resetHandler.removeCallbacks(resetRunnable)

        if (pressCount >= 3) {
            pressCount = 0
            onTriplePress()
        } else {
            // Reset counter if no new press arrives within 2 seconds
            resetHandler.postDelayed(resetRunnable, 2_000L)
        }

        return true // consume the event — prevents volume bar from appearing
    }

    fun reset() {
        pressCount = 0
        resetHandler.removeCallbacks(resetRunnable)
    }
}
