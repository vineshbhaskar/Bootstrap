package com.beatx.bootstrap

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial

/**
 * Admin panel — the home screen when kiosk is OFF.
 *
 *  • Kiosk toggle: turn kiosk ON/OFF
 *  • Per-app switches: choose which apps appear in the kiosk grid
 *  • Open Settings / Open Play Store / Change PIN buttons
 *
 * Reached via:
 *   - automatic redirect from MainActivity when kiosk is OFF
 *   - PinActivity(ACTION_DISABLE_KIOSK) after correct PIN
 *   - PinActivity(ACTION_ENTER_ADMIN)   after correct PIN (future use)
 */
class AdminActivity : AppCompatActivity() {

    private lateinit var kioskStatusLabel: TextView
    private lateinit var kioskToggle: SwitchMaterial
    private lateinit var appToggleList: RecyclerView
    private val kioskPolicy by lazy { KioskPolicy(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin)

        kioskStatusLabel = findViewById(R.id.kioskStatusLabel)
        kioskToggle      = findViewById(R.id.kioskToggle)
        appToggleList    = findViewById(R.id.appToggleList)

        appToggleList.layoutManager = LinearLayoutManager(this)

        // ── Open Settings ──────────────────────────────────────────────────
        findViewById<Button>(R.id.btnOpenSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }

        // ── Open Play Store ────────────────────────────────────────────────
        findViewById<Button>(R.id.btnOpenPlayStore).setOnClickListener {
            val marketIntent = Intent(Intent.ACTION_VIEW,
                Uri.parse("market://details?id=${BuildConfig.BEATX_PACKAGE}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (packageManager.resolveActivity(marketIntent, 0) != null) {
                startActivity(marketIntent)
            } else {
                startActivity(
                    Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=${BuildConfig.BEATX_PACKAGE}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }

        // ── Change PIN ─────────────────────────────────────────────────────
        findViewById<Button>(R.id.btnChangePIN).setOnClickListener {
            showChangePinDialog()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshKioskToggle()
        loadAppList()
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private fun refreshKioskToggle() {
        val enabled = KioskPrefs.isEnabled(this)
        kioskStatusLabel.text = getString(
            if (enabled) R.string.kiosk_status_on else R.string.kiosk_status_off
        )

        // Set state without firing the listener to avoid re-entry.
        kioskToggle.setOnCheckedChangeListener(null)
        kioskToggle.isChecked = enabled
        kioskToggle.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                // ── Turn kiosk ON ──────────────────────────────────────────
                kioskPolicy.enableKiosk()
                // Hand off to MainActivity which now shows the kiosk grid.
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                )
                // Don't finish() — FLAG_ACTIVITY_CLEAR_TASK handles the back stack.
            } else {
                // ── Turn kiosk OFF ─────────────────────────────────────────
                kioskPolicy.disableKiosk()
                refreshKioskToggle()
            }
        }
    }

    private fun loadAppList() {
        val allApps = AppManager.getInstalled(this)
        appToggleList.adapter = AppToggleAdapter(
            apps      = allApps,
            isChecked = { app -> KioskPrefs.isAppWhitelisted(this, app.packageName) },
            onToggle  = { app, checked ->
                val current = KioskPrefs.getWhitelistedApps(this)
                if (checked) current.add(app.packageName) else current.remove(app.packageName)
                KioskPrefs.setWhitelistedApps(this, current)
            }
        )
    }

    private fun showChangePinDialog() {
        val oldField = EditText(this).apply {
            hint = getString(R.string.change_pin_old)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val newField = EditText(this).apply {
            hint = getString(R.string.change_pin_new)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val confirmField = EditText(this).apply {
            hint = getString(R.string.change_pin_confirm)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(48, 16, 48, 16)
            addView(oldField)
            addView(newField)
            addView(confirmField)
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.change_pin_title))
            .setView(container)
            .setPositiveButton(getString(R.string.ok)) { _, _ ->
                val oldPin  = oldField.text.toString()
                val newPin  = newField.text.toString()
                val confirm = confirmField.text.toString()
                when {
                    newPin != confirm   -> toast(getString(R.string.change_pin_mismatch))
                    newPin.length < 4   -> toast(getString(R.string.change_pin_too_short))
                    !PinManager.change(this, oldPin, newPin) ->
                        toast(getString(R.string.change_pin_wrong_old))
                    else                -> toast(getString(R.string.change_pin_success))
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

}
