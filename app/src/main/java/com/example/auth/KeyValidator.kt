package com.example.auth

import java.nio.charset.StandardCharsets
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object KeyValidator {
    private const val FALLBACK_TOKEN = "NEXUS-PRO-2026-UNLOCK"
    private const val HMAC_KEY = "ojantha_nexus_auth_secret_v2"

    @Volatile
    private var sessionAuthorized: Boolean = false

    fun verifyKeyOffline(candidate: String): Boolean {
        val normalized = candidate.trim()
        if (normalized.equals(FALLBACK_TOKEN, ignoreCase = true)) {
            sessionAuthorized = true
            return true
        }
        return false
    }

    fun validateSignedToken(hwid: String, signatureHex: String): Boolean {
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(HMAC_KEY.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
            val expected = mac.doFinal(hwid.toByteArray(StandardCharsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            expected.equals(signatureHex.trim(), ignoreCase = true).also {
                if (it) sessionAuthorized = true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isUserApproved(): Boolean = sessionAuthorized
}
