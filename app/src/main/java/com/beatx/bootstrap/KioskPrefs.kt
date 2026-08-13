package com.beatx.bootstrap

import android.content.Context

object KioskPrefs {
    private const val PREFS = "kiosk_prefs"
    private const val KEY_ENABLED = "kiosk_enabled"
    private const val KEY_APPS = "whitelisted_apps"

    fun isEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_ENABLED, false)

    fun setEnabled(ctx: Context, on: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_ENABLED, on).apply()

    fun getWhitelistedApps(ctx: Context): MutableSet<String> =
        prefs(ctx).getStringSet(KEY_APPS, mutableSetOf())?.toMutableSet() ?: mutableSetOf()

    fun setWhitelistedApps(ctx: Context, apps: Set<String>) =
        prefs(ctx).edit().putStringSet(KEY_APPS, apps).apply()

    fun isAppWhitelisted(ctx: Context, pkg: String): Boolean =
        getWhitelistedApps(ctx).contains(pkg)

    /** Toggles an app in/out of the whitelist. Returns the new state (true = now whitelisted). */
    fun toggle(ctx: Context, pkg: String): Boolean {
        val apps = getWhitelistedApps(ctx)
        return if (apps.contains(pkg)) {
            apps.remove(pkg); setWhitelistedApps(ctx, apps); false
        } else {
            apps.add(pkg); setWhitelistedApps(ctx, apps); true
        }
    }

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
