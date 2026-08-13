package com.beatx.bootstrap

import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Full-screen PIN pad.  Behaviour after a correct PIN depends on [EXTRA_ACTION]:
 *
 *  [ACTION_DISABLE_KIOSK]  → disableKiosk() + open AdminActivity (clear task)
 *  [ACTION_OPEN_SETTINGS]  → open Android Settings, then finish
 *  [ACTION_ENTER_ADMIN]    → open AdminActivity (default / fallback)
 *
 * Wrong PIN  → shake + error label, clear entry.
 * Cancel     → finish() (returns to caller).
 * Auto-close → after 30 s of no interaction.
 */
class PinActivity : AppCompatActivity() {

    companion object {
        /** Intent extra that selects what happens after a correct PIN. */
        const val EXTRA_ACTION       = "pin_action"
        const val ACTION_ENTER_ADMIN   = "enter_admin"
        const val ACTION_DISABLE_KIOSK = "disable_kiosk"
        const val ACTION_OPEN_SETTINGS = "open_settings"

        private const val AUTO_CLOSE_MS = 30_000L
        private const val MAX_PIN       = 8
    }

    private val pin            = StringBuilder()
    private lateinit var dots: List<TextView>
    private lateinit var errorLabel: TextView
    private val autoCloseHandler  = Handler(Looper.getMainLooper())
    private val autoCloseRunnable = Runnable { cancelSafely() }

    // Brute-force protection: lock pad for 30 s after 5 consecutive wrong PINs.
    private var wrongAttempts  = 0
    private var padLocked      = false
    private val unlockPadRunnable = Runnable {
        padLocked     = false
        wrongAttempts = 0
        errorLabel.text = ""
        errorLabel.visibility = View.INVISIBLE
        updateDots()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pin)
        hideSystemUi()
        buildDots()
        buildNumPad()

        errorLabel = findViewById(R.id.pinError)

        findViewById<TextView>(R.id.cancelText).setOnClickListener { cancelSafely() }

        resetAutoClose()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onDestroy() {
        super.onDestroy()
        autoCloseHandler.removeCallbacks(autoCloseRunnable)
        autoCloseHandler.removeCallbacks(unlockPadRunnable)
    }

    @Suppress("OVERRIDE_DEPRECATION", "MissingSuperCall")
    override fun onBackPressed() { cancelSafely() }

    /**
     * Cancel / dismiss this PIN screen.
     * If kiosk is active we ALWAYS return to MainActivity — never to AdminActivity or any
     * other screen.  This prevents bypassing the PIN by simply pressing Cancel.
     */
    private fun cancelSafely() {
        if (KioskPrefs.isEnabled(this)) {
            // Bring the kiosk grid back to the front before finishing, regardless of task state.
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        }
        finish()
    }

    // ── PIN pad construction ───────────────────────────────────────────────────

    private fun buildDots() {
        val row = findViewById<LinearLayout>(R.id.pinDotsRow)
        row.removeAllViews()
        dots = (0 until 4).map {
            TextView(this).apply {
                text = "○"
                textSize = 28f
                setTextColor(0xFF3A5A7A.toInt())
                setPadding(16, 0, 16, 0)
                row.addView(this)
            }
        }
    }

    private fun buildNumPad() {
        val grid   = findViewById<GridLayout>(R.id.numPad)
        val labels = listOf("1","2","3","4","5","6","7","8","9","","0","⌫")
        labels.forEachIndexed { _, label ->
            val size = (72 * resources.displayMetrics.density).toInt()
            val tv = TextView(this).apply {
                text     = label
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(0xFFE0EAF5.toInt())
                gravity  = Gravity.CENTER
                layoutParams = GridLayout.LayoutParams().apply {
                    width  = size
                    height = size
                    setMargins(8, 8, 8, 8)
                }
                if (label.isNotEmpty()) {
                    setBackgroundResource(R.drawable.bg_num_key)
                    setOnClickListener {
                        resetAutoClose()
                        if (label == "⌫") backspace() else digit(label)
                    }
                }
            }
            grid.addView(tv)
        }
    }

    // ── Input logic ────────────────────────────────────────────────────────────

    private fun digit(d: String) {
        if (padLocked || pin.length >= MAX_PIN) return
        pin.append(d)
        updateDots()
        if (pin.length >= 4) verifyPin()
    }

    private fun backspace() {
        if (padLocked || pin.isEmpty()) return
        pin.deleteCharAt(pin.length - 1)
        updateDots()
        errorLabel.visibility = View.INVISIBLE
    }

    private fun verifyPin() {
        val entered = pin.toString()
        if (!PinManager.isCorrect(this, entered)) {
            // ── Wrong PIN ── shake + clear ─────────────────────────────────
            wrongAttempts++
            val dotsRow = findViewById<LinearLayout>(R.id.pinDotsRow)
            dotsRow.animate().translationX(16f).setDuration(60)
                .withEndAction {
                    dotsRow.animate().translationX(-16f).setDuration(60)
                        .withEndAction {
                            dotsRow.animate().translationX(0f).setDuration(60).start()
                        }.start()
                }.start()

            if (wrongAttempts >= 5) {
                // Lock the pad for 30 seconds
                padLocked = true
                errorLabel.text = "Too many attempts — wait 30 s"
                errorLabel.visibility = View.VISIBLE
                autoCloseHandler.postDelayed(unlockPadRunnable, 30_000L)
            } else {
                errorLabel.text = "Wrong PIN  (${5 - wrongAttempts} left)"
                errorLabel.visibility = View.VISIBLE
            }
            pin.clear()
            updateDots()
            return
        }
        wrongAttempts = 0   // reset counter on success

        // ── Correct PIN ── act on EXTRA_ACTION ────────────────────────────
        when (intent.getStringExtra(EXTRA_ACTION) ?: ACTION_ENTER_ADMIN) {

            ACTION_DISABLE_KIOSK -> {
                stopLockTask()                   // exit lock-task mode before disabling kiosk
                KioskPolicy(this).disableKiosk()
                startActivity(
                    Intent(this, AdminActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                )
                // finish() is implicit — CLEAR_TASK removes us from the back stack.
            }

            ACTION_OPEN_SETTINGS -> {
                startActivity(Intent(Settings.ACTION_SETTINGS))
                finish()
            }

            else -> { // ACTION_ENTER_ADMIN
                startActivity(Intent(this, AdminActivity::class.java))
                finish()
            }
        }
    }

    private fun updateDots() {
        val count = pin.length
        dots.forEachIndexed { i, dot ->
            if (i < count) {
                dot.text = "●"
                dot.setTextColor(0xFF4A90D9.toInt())
            } else {
                dot.text = "○"
                dot.setTextColor(0xFF3A5A7A.toInt())
            }
        }
    }

    private fun resetAutoClose() {
        autoCloseHandler.removeCallbacks(autoCloseRunnable)
        autoCloseHandler.postDelayed(autoCloseRunnable, AUTO_CLOSE_MS)
    }

    // ── System UI ──────────────────────────────────────────────────────────────

    private fun hideSystemUi() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(true)   // keep status bar visible (battery/wifi/clock)
            window.insetsController?.let { c ->
                c.hide(WindowInsets.Type.navigationBars())
                c.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        }
    }
}
