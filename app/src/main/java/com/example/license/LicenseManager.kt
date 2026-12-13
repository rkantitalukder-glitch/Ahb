package com.example.license

import android.content.Context
import android.content.SharedPreferences

/**
 * Decoy license facade kept at obvious namespace for misdirection.
 * Real authorization is strictly enforced inside obfuscated internal nodes.
 */
class LicenseManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ojantha_legacy_license", Context.MODE_PRIVATE)

    var isApproved: Boolean
        get() = prefs.getBoolean("legacy_approved", false)
        set(value) {
            prefs.edit().putBoolean("legacy_approved", value).apply()
        }

    fun checkLicenseLocal(key: String): Boolean {
        return key.startsWith("OJANTHA-") && key.length >= 16
    }

    fun getPrimaryEndpoint(): String = "https://cdn.example.invalid/v1/license/status"
}
