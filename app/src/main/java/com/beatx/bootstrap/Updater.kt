package com.beatx.bootstrap

import android.content.Context
import android.content.pm.PackageInstaller
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Self-update for the BEATX patient app.
 *
 * Flow: fetch JSON manifest → compare versionCode → download APK to app's private files dir
 * → SHA-256 verify → silent install via PackageInstaller (works because Bootstrap is Device Owner).
 *
 * On failure: log and bail. Next alarm tick retries. Never block BEATX from running.
 */
object Updater {

    private const val TAG = "Updater"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    /**
     * Synchronous — call from a background thread / WorkManager / BroadcastReceiver goAsync.
     */
    fun checkAndInstall(context: Context) {
        val manifestUrl = Config.UPDATE_MANIFEST_URL
        if (manifestUrl.isBlank() || manifestUrl.startsWith("TODO")) {
            Log.i(TAG, "UPDATE_MANIFEST_URL not configured — skipping update check")
            return
        }

        val manifest = runCatching { fetchManifest(manifestUrl) }
            .onFailure { Log.w(TAG, "manifest fetch failed", it) }
            .getOrNull() ?: return

        val installedCode = installedVersionCode(context, Config.BEATX_PACKAGE)
        if (manifest.versionCode <= installedCode) {
            Log.i(TAG, "BEATX up to date (installed=$installedCode, latest=${manifest.versionCode})")
            return
        }

        Log.i(TAG, "Updating BEATX: $installedCode → ${manifest.versionCode}")

        val apkFile = runCatching { download(context, manifest.apkUrl) }
            .onFailure { Log.e(TAG, "APK download failed", it) }
            .getOrNull() ?: return

        try {
            val actualSha = sha256(apkFile)
            if (!actualSha.equals(manifest.sha256, ignoreCase = true)) {
                Log.e(TAG, "SHA-256 mismatch: expected ${manifest.sha256}, got $actualSha — aborting install")
                return
            }
            installSilently(context, apkFile)
        } finally {
            apkFile.delete()
        }
    }

    private data class Manifest(
        val versionCode: Long,
        val versionName: String,
        val apkUrl: String,
        val sha256: String,
    )

    private fun fetchManifest(url: String): Manifest {
        val text = (URL(url).openConnection() as HttpURLConnection).runWith { conn ->
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.requestMethod = "GET"
            conn.inputStream.bufferedReader().use { it.readText() }
        }
        val json = JSONObject(text)
        return Manifest(
            versionCode = json.getLong("versionCode"),
            versionName = json.optString("versionName", ""),
            apkUrl = json.getString("apkUrl"),
            sha256 = json.getString("sha256"),
        )
    }

    private fun download(context: Context, apkUrl: String): File {
        val out = File(context.cacheDir, "beatx-update.apk")
        if (out.exists()) out.delete()

        (URL(apkUrl).openConnection() as HttpURLConnection).runWith { conn ->
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.requestMethod = "GET"
            FileOutputStream(out).use { fos ->
                conn.inputStream.copyTo(fos, bufferSize = 64 * 1024)
            }
        }
        return out
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun installSilently(context: Context, apkFile: File) {
        val pi = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(Config.BEATX_PACKAGE)

        val sessionId = pi.createSession(params)
        val session = pi.openSession(sessionId)
        try {
            FileInputStream(apkFile).use { input ->
                session.openWrite("beatx.apk", 0, apkFile.length()).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    session.fsync(output)
                }
            }

            // Result intent — Device Owner installs without user prompt, so we don't actually
            // need to handle the user-consent flow, but PackageInstaller still requires a
            // PendingIntent for the result callback.
            val intent = android.content.Intent(context, InstallResultReceiver::class.java)
            val flags = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S)
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE
            else
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
            val pending = android.app.PendingIntent.getBroadcast(
                context, sessionId, intent, flags
            )
            session.commit(pending.intentSender)
            Log.i(TAG, "Install session committed for ${Config.BEATX_PACKAGE}")
        } finally {
            session.close()
        }
    }

    private fun installedVersionCode(context: Context, pkg: String): Long {
        return try {
            val info = context.packageManager.getPackageInfo(pkg, 0)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P)
                info.longVersionCode
            else
                @Suppress("DEPRECATION") info.versionCode.toLong()
        } catch (_: Exception) {
            0L  // not installed yet → any remote versionCode > 0 triggers install
        }
    }

    private inline fun <T> HttpURLConnection.runWith(block: (HttpURLConnection) -> T): T {
        try {
            return block(this)
        } finally {
            disconnect()
        }
    }
}

/**
 * Receives the PackageInstaller commit result. We don't need to act on success/failure
 * (next alarm tick retries on failure, and on success the OS handles everything), but a
 * receiver is required by the PackageInstaller contract.
 */
class InstallResultReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        Log.i("InstallResult", "BEATX install status=$status msg=$msg")
    }
}
