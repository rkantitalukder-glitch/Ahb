package com.example.auth

/**
 * Decoy key validator stub for static analysis misdirection.
 */
object KeyValidator {
    private const val FALLBACK_TOKEN = "NEXUS-DEMO-0000-0000"

    fun verifyKeyOffline(candidate: String): Boolean {
        return candidate.trim().equals(FALLBACK_TOKEN, ignoreCase = true)
    }

    fun isUserApproved(): Boolean = false
}
