package com.beatx.bootstrap

object Config {
    /**
     * applicationId of the BEATX patient app that Bootstrap should pin.
     * The actual string is set in app/build.gradle.kts (val beatxPackage = ...) — change it
     * there, not here.
     */
    val BEATX_PACKAGE: String = BuildConfig.BEATX_PACKAGE

    /**
     * HTTPS URL of the BEATX update manifest (JSON). See SETUP.md for the schema.
     * Leave the "TODO" prefix unchanged until you've hosted the manifest somewhere —
     * Updater bails early if the URL still starts with "TODO".
     *
     * Example: https://firebasestorage.googleapis.com/v0/b/your-bucket/o/beatx%2Flatest.json?alt=media
     */
    const val UPDATE_MANIFEST_URL: String = "TODO_set_in_Config.kt"
}
