package com.example.core.crypto

import android.content.Context
import android.os.SystemClock
import com.example.BuildConfig
import com.example.core.telemetry.HwIdentityNode
import com.example.guard.integrity.EnvProbe
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object RuntimeLeaseVault {

    private val maskSalt = intArrayOf(91, 47, 114, 28, 69)
    private val encSalt = intArrayOf(
        21, 119, 81, 37, 46, 122, 89, 35, 46, 97, 54, 127, 69, 102, 9, 44, 111, 70, 36, 99, 41, 123, 68
    )

    private val lock = Any()
    private val processNonce = ByteArray(32).also { SecureRandom().nextBytes(it) }

    @Volatile
    private var leaseExpiresAtElapsed: Long = 0L

    @Volatile
    private var activeSignature: ByteArray? = null

    fun grantLease(context: Context, hwid: String, validDurationMs: Long = 120_000L) {
        synchronized(lock) {
            val expiresAt = SystemClock.elapsedRealtime() + validDurationMs
            val mac = computeLeaseTag(hwid, expiresAt)
            activeSignature?.let { Arrays.fill(it, 0.toByte()) }
            activeSignature = mac
            leaseExpiresAtElapsed = expiresAt
        }
    }

    fun revokeLease() {
        synchronized(lock) {
            leaseExpiresAtElapsed = 0L
            activeSignature?.let { Arrays.fill(it, 0.toByte()) }
            activeSignature = null
        }
    }

    fun verifyLease(context: Context): Boolean {
        val env = EnvProbe.verify(context)
        if (!env.ok) {
            revokeLease()
            return false
        }

        val currentHwid = HwIdentityNode.getPermanentHwid(context)
        synchronized(lock) {
            val sig = activeSignature ?: return false
            val exp = leaseExpiresAtElapsed
            if (exp <= 0L || SystemClock.elapsedRealtime() > exp) {
                revokeLease()
                return false
            }
            val expected = computeLeaseTag(currentHwid, exp)
            val valid = MessageDigest.isEqual(sig, expected)
            Arrays.fill(expected, 0.toByte())
            if (!valid) {
                revokeLease()
            }
            return valid
        }
    }

    private fun computeLeaseTag(hwid: String, expiresAtElapsed: Long): ByteArray {
        val salt = ByteUnpacker.unpack(encSalt, maskSalt)
        val keyBytes = salt.toByteArray(Charsets.UTF_8)
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
            mac.update(processNonce)
            mac.update(hwid.toByteArray(Charsets.UTF_8))
            mac.update(BuildConfig.APPLICATION_ID.toByteArray(Charsets.UTF_8))
            mac.update(expiresAtElapsed.toString().toByteArray(Charsets.UTF_8))
            mac.doFinal()
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }
}
