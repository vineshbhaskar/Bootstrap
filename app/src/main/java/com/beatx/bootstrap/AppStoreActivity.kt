package com.beatx.bootstrap

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Custom "App Store" shown when BEATX is not yet installed.
 *
 * - Searching "beatx" (case-insensitive partial match) → shows BEATX app card with Install button.
 * - Searching anything else → shows "App Restricted" message.
 * - Empty search → shows idle hint.
 * - Logo tap ×5 → admin gate (same as MainActivity).
 */
class AppStoreActivity : AppCompatActivity() {

    private val volumeGate = VolumeGate {
        startActivity(Intent(this, PinActivity::class.java))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_store)
        hideSystemUi()
        setupViews()
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (volumeGate.onKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    private fun setupViews() {
        val searchBox      = findViewById<EditText>(R.id.searchBox)
        val appCard        = findViewById<LinearLayout>(R.id.appCard)
        val restrictedCard = findViewById<LinearLayout>(R.id.restrictedCard)
        val idleHint       = findViewById<TextView>(R.id.idleHint)
        val installButton  = findViewById<Button>(R.id.installButton)
        val logoText       = findViewById<TextView>(R.id.storeLogoText)

        // If BEATX is already installed when this screen opens, show "Open" instead.
        val alreadyInstalled = packageManager.getLaunchIntentForPackage(Config.BEATX_PACKAGE) != null
        if (alreadyInstalled) installButton.text = getString(R.string.store_open)

        // Search logic.
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString()?.trim() ?: ""
                when {
                    query.isEmpty() -> {
                        appCard.visibility = View.GONE
                        restrictedCard.visibility = View.GONE
                        idleHint.visibility = View.VISIBLE
                    }
                    isBeatxQuery(query) -> {
                        appCard.visibility = View.VISIBLE
                        restrictedCard.visibility = View.GONE
                        idleHint.visibility = View.GONE
                        // Refresh Install/Open label in case BEATX appeared.
                        val installed = packageManager
                            .getLaunchIntentForPackage(Config.BEATX_PACKAGE) != null
                        installButton.text = if (installed)
                            getString(R.string.store_open)
                        else
                            getString(R.string.store_install)
                    }
                    else -> {
                        appCard.visibility = View.GONE
                        restrictedCard.visibility = View.VISIBLE
                        idleHint.visibility = View.GONE
                    }
                }
            }
        })

        // Install / Open button.
        installButton.setOnClickListener {
            val installed = packageManager.getLaunchIntentForPackage(Config.BEATX_PACKAGE) != null
            if (installed) {
                // Already installed — just open it.
                val launchIntent = packageManager
                    .getLaunchIntentForPackage(Config.BEATX_PACKAGE) ?: return@setOnClickListener
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
            } else {
                // Not installed — trigger update/install pipeline.
                if (Config.UPDATE_MANIFEST_URL.startsWith("TODO")) {
                    Toast.makeText(this, getString(R.string.store_install_no_url),
                        Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                installButton.isEnabled = false
                installButton.text = getString(R.string.store_installing)
                Thread {
                    Updater.checkAndInstall(this)
                    runOnUiThread {
                        installButton.isEnabled = true
                        val nowInstalled = packageManager
                            .getLaunchIntentForPackage(Config.BEATX_PACKAGE) != null
                        installButton.text = if (nowInstalled)
                            getString(R.string.store_open)
                        else
                            getString(R.string.store_install)
                        if (nowInstalled) {
                            // BEATX just installed — hand off to launcher flow.
                            finish()
                        }
                    }
                }.start()
            }
        }
    }

    /**
     * Returns true if the query is plausibly a search for BEATX.
     * Partial, case-insensitive match on "beatx", "beat x", "patient".
     */
    private fun isBeatxQuery(query: String): Boolean {
        val q = query.lowercase().replace(" ", "")
        return q.contains("beatx") || q.contains("beat") || q.contains("patient")
    }

    @Suppress("OVERRIDE_DEPRECATION", "MissingSuperCall")
    override fun onBackPressed() {
        // no-op
    }

    private fun hideSystemUi() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { c ->
                c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                c.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        }
    }
}
