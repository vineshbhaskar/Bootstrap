package com.beatx.bootstrap

import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Build
import android.text.InputType
import android.util.Log
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private val volumeGate = VolumeGate {
        startActivity(
            Intent(this, PinActivity::class.java).apply {
                putExtra(PinActivity.EXTRA_ACTION, PinActivity.ACTION_DISABLE_KIOSK)
            }
        )
    }

    private lateinit var appGrid: RecyclerView
    private lateinit var emptyState: View
    private lateinit var adapter: AppAdapter

    // Quick-settings tile containers (background switches ON ↔ OFF)
    private lateinit var wifiIconBg: FrameLayout
    private lateinit var btIconBg: FrameLayout

    // Status labels
    private lateinit var wifiStatus: TextView
    private lateinit var btStatus: TextView

    // Held while a Bluetooth device-picker dialog is open; released on dismiss or onPause.
    private var btScanReceiver: BroadcastReceiver? = null

    // Guard against double-registering the connectivity receiver (onResume can fire multiple times).
    private var connectivityReceiverRegistered = false

    // Receives WiFi / BT state-change broadcasts → refreshes icons live.
    private val connectivityReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = refreshQuickToggles()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        hideSystemUi()

        appGrid      = findViewById(R.id.appGrid)
        emptyState   = findViewById(R.id.emptyState)

        wifiIconBg = findViewById(R.id.wifiIconBg)
        btIconBg   = findViewById(R.id.btIconBg)
        wifiStatus = findViewById(R.id.wifiStatus)
        btStatus   = findViewById(R.id.btStatus)

        adapter = AppAdapter(emptyList()) { app ->
            AppManager.getLaunchIntent(this, app.packageName)?.let { startActivity(it) }
        }
        appGrid.layoutManager = GridLayoutManager(this, 4)
        appGrid.adapter = adapter

        // Quick toggles — tap to toggle, long-press WiFi to pick a network.
        findViewById<View>(R.id.wifiTile).apply {
            setOnClickListener     { toggleWifi() }
            setOnLongClickListener { showWifiNetworks(); true }
        }
        findViewById<View>(R.id.btTile).apply {
            setOnClickListener     { toggleBluetooth() }
            setOnLongClickListener { showBluetoothDevices(); true }
        }
        // Settings — PIN-gated.
        findViewById<View>(R.id.settingsTile).setOnClickListener {
            startActivity(
                Intent(this, PinActivity::class.java).apply {
                    putExtra(PinActivity.EXTRA_ACTION, PinActivity.ACTION_OPEN_SETTINGS)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        volumeGate.reset()

        if (!KioskPrefs.isEnabled(this)) {
            runCatching { stopLockTask() }
            finish()
            return
        }

        KioskPolicy(this).applyAll()
        enterLockTaskIfNeeded()
        FirebaseSync.registerDevice(this)
        refreshGrid()
        refreshQuickToggles()

        if (!connectivityReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            // RECEIVER_NOT_EXPORTED required on API 34+ even for targetSdk < 33
            if (Build.VERSION.SDK_INT >= 34) {
                registerReceiver(connectivityReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(connectivityReceiver, filter)
            }
            connectivityReceiverRegistered = true
        }
    }

    override fun onPause() {
        super.onPause()
        if (connectivityReceiverRegistered) {
            runCatching { unregisterReceiver(connectivityReceiver) }
            connectivityReceiverRegistered = false
        }
        // Cancel any in-progress BT scan so we don't leak the receiver
        stopBtScan()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (volumeGate.onKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    // ── Lock task ─────────────────────────────────────────────────────────────

    private fun enterLockTaskIfNeeded() {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) startLockTask()
    }

    // ── App grid ──────────────────────────────────────────────────────────────

    private fun refreshGrid() {
        val whitelisted = KioskPrefs.getWhitelistedApps(this)
        val apps = AppManager.getInstalled(this).filter { it.packageName in whitelisted }
        adapter.update(apps)
        appGrid.visibility    = if (apps.isNotEmpty()) View.VISIBLE else View.GONE
        emptyState.visibility = if (apps.isNotEmpty()) View.GONE    else View.VISIBLE
    }

    // ── Quick-settings state ──────────────────────────────────────────────────

    private fun refreshQuickToggles() {
        // WiFi — show "Connected" or SSID hint when on
        val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val wifiEnabled = runCatching { wm.isWifiEnabled }.getOrDefault(false)
        val wifiConnected = if (wifiEnabled) {
            val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } else false
        @Suppress("DEPRECATION", "MissingPermission")
        val wifiLabel = when {
            wifiConnected -> runCatching { wm.connectionInfo?.ssid?.removeSurrounding("\"") }
                .getOrNull()
                ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
                ?: "Connected"
            wifiEnabled   -> "On"
            else          -> "Off"
        }
        setTile(wifiIconBg, wifiStatus,
            on        = wifiEnabled,
            statusOn  = wifiLabel,
            statusOff = "Off")

        // Bluetooth
        val btOn = runCatching {
            getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
        }.getOrDefault(false)
        setTile(btIconBg, btStatus,
            on        = btOn,
            statusOn  = "On",
            statusOff = "Off")

    }

    /**
     * Blue circle + bright status when ON.
     * Dark circle + dim status when OFF.
     */
    private fun setTile(
        bg: FrameLayout, status: TextView,
        on: Boolean, statusOn: String, statusOff: String
    ) {
        bg.setBackgroundResource(
            if (on) R.drawable.bg_qs_tile_on else R.drawable.bg_qs_tile_off
        )
        status.text = if (on) statusOn else statusOff
        status.setTextColor(
            if (on) 0xFF64B5F6.toInt() else 0xFF3A5A70.toInt()
        )
    }

    // ── Toggles ───────────────────────────────────────────────────────────────

    @Suppress("DEPRECATION")
    private fun toggleWifi() {
        val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        runCatching { wm.setWifiEnabled(!wm.isWifiEnabled) }
        Handler(Looper.getMainLooper()).postDelayed({ refreshQuickToggles() }, 400)
    }

    @Suppress("MissingPermission")
    private fun toggleBluetooth() {
        // BluetoothManager is the modern API (API 18+); avoids deprecated getDefaultAdapter().
        // enable()/disable() require BLUETOOTH_PRIVILEGED on Android 13+ — grant it once via:
        //   adb shell pm grant com.beatx.bootstrap android.permission.BLUETOOTH_PRIVILEGED
        val bt = getSystemService(BluetoothManager::class.java)?.adapter ?: return
        runCatching { if (bt.isEnabled) bt.disable() else bt.enable() }
        Handler(Looper.getMainLooper()).postDelayed({ refreshQuickToggles() }, 600)
    }


    // ── WiFi network picker ───────────────────────────────────────────────────

    @Suppress("DEPRECATION", "MissingPermission")
    private fun showWifiNetworks() {
        val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager

        // Make sure WiFi is on before scanning
        if (!runCatching { wm.isWifiEnabled }.getOrDefault(false)) {
            runCatching { wm.setWifiEnabled(true) }
            Handler(Looper.getMainLooper()).postDelayed({ showWifiNetworks() }, 1500)
            return
        }

        // Kick off a fresh background scan (best-effort; throttled on API 28+)
        runCatching { wm.startScan() }

        // Show cached scan results immediately
        val results: List<ScanResult> = runCatching { wm.scanResults }
            .getOrDefault(emptyList())
            .filter  { it.SSID.isNotBlank() }
            .sortedByDescending { it.level }
            .distinctBy { it.SSID }   // keep strongest signal per SSID

        if (results.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Wi-Fi Networks")
                .setMessage("No networks found.\nMake sure Wi-Fi is on and try again.")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        // Currently connected SSID (for the ✓ marker)
        val connectedSsid = runCatching {
            wm.connectionInfo?.ssid?.removeSurrounding("\"")
        }.getOrNull()

        val items: Array<String> = results.map { r ->
            val bars  = signalBars(r.level)
            val lock  = if (r.capabilities.contains("WPA") || r.capabilities.contains("WEP")) " 🔒" else ""
            val check = if (r.SSID == connectedSsid) " ✓" else ""
            "$bars  ${r.SSID}$lock$check"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Wi-Fi Networks")
            .setItems(items) { _, index ->
                val chosen   = results[index]
                val secured  = chosen.capabilities.contains("WPA") ||
                               chosen.capabilities.contains("WEP")
                val isAlreadyConnected = chosen.SSID == connectedSsid
                when {
                    isAlreadyConnected -> {
                        Toast.makeText(this,
                            "Already connected to ${chosen.SSID}", Toast.LENGTH_SHORT).show()
                    }
                    secured -> showPasswordDialog(chosen.SSID)
                    else    -> connectWifi(chosen.SSID, null)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showPasswordDialog(ssid: String) {
        // Wrap EditText in a LinearLayout for comfortable padding inside the dialog
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val dp = (resources.displayMetrics.density).toInt()
            setPadding(dp * 20, dp * 8, dp * 20, dp * 4)
        }
        val input = EditText(this).apply {
            hint = "Password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        container.addView(input)

        AlertDialog.Builder(this)
            .setTitle("Connect to \"$ssid\"")
            .setView(container)
            .setPositiveButton("Connect") { _, _ ->
                val pwd = input.text.toString()
                if (pwd.length >= 8) {
                    connectWifi(ssid, pwd)
                } else {
                    Toast.makeText(this,
                        "Password must be at least 8 characters", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()

        // Request focus + show keyboard
        input.requestFocus()
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun connectWifi(ssid: String, password: String?) {
        val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager

        runCatching {
            // Reuse an already-saved config if one exists for this SSID
            val existing = wm.configuredNetworks?.firstOrNull { it.SSID == "\"$ssid\"" }

            val netId: Int = if (existing != null) {
                // Update the saved entry (e.g. new password)
                val updated = existing.apply {
                    if (!password.isNullOrEmpty()) {
                        preSharedKey = "\"$password\""
                        allowedKeyManagement.clear()
                        allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
                    }
                }
                wm.updateNetwork(updated).takeIf { it != -1 } ?: existing.networkId
            } else {
                // Add a brand-new config
                val config = WifiConfiguration().apply {
                    SSID = "\"$ssid\""
                    if (password.isNullOrEmpty()) {
                        allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                    } else {
                        preSharedKey = "\"$password\""
                        allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
                    }
                }
                wm.addNetwork(config)
            }

            if (netId != -1) {
                wm.disconnect()
                wm.enableNetwork(netId, true)
                wm.reconnect()
                Toast.makeText(this, "Connecting to $ssid…", Toast.LENGTH_SHORT).show()
                // Refresh status tile after connection has time to establish
                Handler(Looper.getMainLooper()).postDelayed({ refreshQuickToggles() }, 3000)
            } else {
                Toast.makeText(this, "Could not save network config for $ssid", Toast.LENGTH_SHORT).show()
                Log.w(TAG, "connectWifi: addNetwork returned -1 for $ssid")
            }
        }.onFailure { e ->
            Toast.makeText(this, "Failed to connect: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.w(TAG, "connectWifi failed", e)
        }
    }

    /** Converts raw RSSI to a 4-step signal-bar string. */
    @Suppress("DEPRECATION")
    private fun signalBars(rssi: Int): String = when (WifiManager.calculateSignalLevel(rssi, 4)) {
        0    -> "●○○○"
        1    -> "●●○○"
        2    -> "●●●○"
        else -> "●●●●"
    }

    // ── Bluetooth device picker ───────────────────────────────────────────────

    @Suppress("MissingPermission")
    private fun showBluetoothDevices() {
        val bt = getSystemService(BluetoothManager::class.java)?.adapter ?: return

        // Make sure BT is on
        if (!bt.isEnabled) {
            runCatching { bt.enable() }
            Handler(Looper.getMainLooper()).postDelayed({ showBluetoothDevices() }, 1500)
            return
        }

        // Cancel any previous scan / receiver
        stopBtScan()
        runCatching { bt.cancelDiscovery() }

        // Collect devices: paired ones first, then discovered ones appended live
        val devices = mutableListOf<BluetoothDevice>()
        runCatching { bt.bondedDevices?.let { devices.addAll(it) } }

        fun btLabel(d: BluetoothDevice): String {
            val name  = runCatching { d.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: d.address
            val state = when (d.bondState) {
                BluetoothDevice.BOND_BONDED  -> "✓ Paired"
                BluetoothDevice.BOND_BONDING -> "⟳ Pairing…"
                else                         -> "Available"
            }
            return "$name  [$state]"
        }

        val labels  = devices.map { btLabel(it) }.toMutableList()
        val adapter = android.widget.ArrayAdapter(
            this, android.R.layout.simple_list_item_1, labels)
        val listView = android.widget.ListView(this)
        listView.adapter = adapter

        val statusText = TextView(this).apply {
            text = "⟳  Scanning…"
            textSize = 12f
            setTextColor(0xFF64B5F6.toInt())
            setPadding(48, 16, 48, 4)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(statusText)
            addView(listView)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Bluetooth Devices")
            .setView(container)
            .setNegativeButton("Close") { _, _ -> stopBtScan() }
            .show()

        // Tap a device to pair (or inform if already paired)
        listView.setOnItemClickListener { _, _, idx, _ ->
            val device = devices[idx]
            dialog.dismiss()
            stopBtScan()
            val name = runCatching { device.name }.getOrNull() ?: device.address
            when (device.bondState) {
                BluetoothDevice.BOND_BONDED ->
                    Toast.makeText(this, "$name is already paired", Toast.LENGTH_SHORT).show()
                else -> {
                    runCatching { device.createBond() }
                    Toast.makeText(this, "Pairing with $name…", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // Live discovery receiver — adds new devices as they're found
        btScanReceiver = object : BroadcastReceiver() {
            @Suppress("DEPRECATION")
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice = if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(
                                BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        } ?: return

                        if (devices.none { it.address == device.address }) {
                            devices.add(device)
                            labels.add(btLabel(device))
                            adapter.notifyDataSetChanged()
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        statusText.text = when {
                            devices.isEmpty() -> "No devices found"
                            else -> "✓ Found ${devices.size} device${if (devices.size != 1) "s" else ""}"
                        }
                        // Receiver's job is done — unregister but keep dialog open
                        btScanReceiver?.let {
                            runCatching { unregisterReceiver(it) }
                            btScanReceiver = null
                        }
                    }
                }
            }
        }
        registerReceiver(btScanReceiver, IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        })
        runCatching { bt.startDiscovery() }
    }

    /** Cancels BT discovery and unregisters the scan receiver safely. */
    @Suppress("MissingPermission")
    private fun stopBtScan() {
        btScanReceiver?.let { runCatching { unregisterReceiver(it) }; btScanReceiver = null }
        runCatching { getSystemService(BluetoothManager::class.java)?.adapter?.cancelDiscovery() }
    }

    // ── System UI ─────────────────────────────────────────────────────────────

    private fun hideSystemUi() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(true)
            window.insetsController?.let { c ->
                c.show(WindowInsets.Type.statusBars())       // keep battery / clock / signal visible
                c.hide(WindowInsets.Type.navigationBars())   // hide Home / Back / Recents buttons
                c.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        }
    }

    @Suppress("OVERRIDE_DEPRECATION", "MissingSuperCall")
    override fun onBackPressed() { /* intentional no-op in kiosk */ }

    companion object {
        private const val TAG = "MainActivity"
    }
}
