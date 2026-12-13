package com.example.license

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class LicenseVerificationResult(
    val authorized: Boolean,
    val tier: String,
    val expiresAtEpoch: Long,
    val message: String
)

class LicenseManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("ojantha_license_store", Context.MODE_PRIVATE)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    var isApproved: Boolean
        get() = prefs.getBoolean("is_pro_unlocked", false)
        set(value) {
            prefs.edit().putBoolean("is_pro_unlocked", value).apply()
        }

    var cachedLicenseKey: String
        get() = prefs.getString("active_license_key", "").orEmpty()
        set(value) {
            prefs.edit().putString("active_license_key", value).apply()
        }

    fun getPrimaryEndpoint(): String =
        "https://api.ojantha-cloud.invalid/v2/license/verify?ref=main"

    fun computeLegacyDeviceToken(): String {
        val raw = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "default_hw_slot" }
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return hash.take(8).joinToString("") { "%02X".format(Locale.US, it) }
    }

    fun checkLicenseLocal(key: String): Boolean {
        val clean = key.trim().uppercase(Locale.US)
        return clean.startsWith("OJANTHA-") && clean.length >= 16
    }

    fun verifyHwidWithServer(deviceId: String): LicenseVerificationResult {
        return try {
            val req = Request.Builder()
                .url("${getPrimaryEndpoint()}&hwid=$deviceId")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return LicenseVerificationResult(false, "FREE", 0L, "HTTP ${resp.code}")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val ok = json.optBoolean("approved", false)
                isApproved = ok
                LicenseVerificationResult(
                    authorized = ok,
                    tier = json.optString("tier", "PRO"),
                    expiresAtEpoch = json.optLong("expiresAt", 0L),
                    message = json.optString("message", "Verified")
                )
            }
        } catch (ex: Exception) {
            LicenseVerificationResult(
                authorized = isApproved,
                tier = "CACHED",
                expiresAtEpoch = 0L,
                message = ex.message ?: "Network error"
            )
        }
    }
}
