package com.beatx.bootstrap

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

/**
 * Stores and verifies the admin PIN.
 * The PIN is never stored in plaintext — only its SHA-256 hash is kept in SharedPreferences.
 * Default PIN is "1234" (hashed). Admin should change it via AdminActivity on first use.
 */
object PinManager {

    private const val PREFS_NAME = "bootstrap_pin"
    private const val KEY_PIN_HASH = "pin_hash"

    // SHA-256 of "1234" — the factory default.
    private const val DEFAULT_PIN_HASH =
        "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun sha256(value: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    /** True if entered PIN matches stored hash. */
    fun isCorrect(context: Context, pin: String): Boolean {
        val stored = prefs(context).getString(KEY_PIN_HASH, DEFAULT_PIN_HASH) ?: DEFAULT_PIN_HASH
        return sha256(pin) == stored
    }

    /**
     * Change the PIN. Returns true on success, false if [oldPin] is wrong.
     * [newPin] must be 4–8 digits.
     */
    fun change(context: Context, oldPin: String, newPin: String): Boolean {
        if (!isCorrect(context, oldPin)) return false
        if (newPin.length < 4 || newPin.length > 8) return false
        prefs(context).edit().putString(KEY_PIN_HASH, sha256(newPin)).apply()
        return true
    }

    /** Force-set a new PIN without knowing the old one (Device Owner privilege — ADB rescue). */
    fun forceSet(context: Context, newPin: String) {
        prefs(context).edit().putString(KEY_PIN_HASH, sha256(newPin)).apply()
    }
}
