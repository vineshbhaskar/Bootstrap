package com.beatx.bootstrap

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable,
)

object AppManager {

    /** Returns all user-launchable apps excluding Bootstrap itself and the system launcher. */
    fun getInstalled(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            .mapNotNull { ri ->
                val pkg = ri.activityInfo.packageName
                if (pkg == ctx.packageName) return@mapNotNull null // skip Bootstrap itself
                AppInfo(
                    packageName = pkg,
                    label = ri.loadLabel(pm).toString(),
                    icon = ri.loadIcon(pm),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun getLaunchIntent(ctx: Context, pkg: String): Intent? =
        ctx.packageManager.getLaunchIntentForPackage(pkg)
}
