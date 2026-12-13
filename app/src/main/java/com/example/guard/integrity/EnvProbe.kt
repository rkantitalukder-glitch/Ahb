package com.example.guard.integrity

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import com.example.BuildConfig
import com.example.core.crypto.ByteUnpacker
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.util.Locale

internal data class IntegrityStatus(
    val ok: Boolean,
    val certSha256: String,
    val reason: String? = null
)

internal object EnvProbe {
    private val maskCert = intArrayOf(94, 35, 73, 113, 24)
    private val encCert = intArrayOf(
        26, 27, 122, 65, 46, 29, 22, 113, 65, 92, 26, 102, 122, 67, 42, 28,
        17, 120, 65, 45, 103, 96, 120, 72, 47, 111, 102, 122, 48, 40, 109, 16,
        124, 52, 90, 110, 27, 122, 69, 45, 24, 16, 121, 53, 89, 106, 20, 126,
        67, 92, 27, 26, 123, 53, 46, 29, 96, 11, 64, 89, 110, 19, 12, 68
    )

    fun verify(context: Context): IntegrityStatus {
        val certSha = readApkSigningSha256(context)

        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return IntegrityStatus(false, certSha, "Active debugger detected")
        }

        if (!BuildConfig.DEBUG && (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            return IntegrityStatus(false, certSha, "Tampered debuggable release binary")
        }

        if (hasHookingFramework()) {
            return IntegrityStatus(false, certSha, "Instrumentation framework detected")
        }

        if (isFridaPortOpen()) {
            return IntegrityStatus(false, certSha, "Hooking daemon detected")
        }

        if (certSha.isBlank()) {
            return IntegrityStatus(false, certSha, "Missing APK signing certificate")
        }

        val allowedHashes = buildSet {
            add(ByteUnpacker.unpack(encCert, maskCert).uppercase(Locale.US))
            val envPin = BuildConfig.EXPECTED_CERT_SHA256.trim()
            if (envPin.isNotEmpty() && !envPin.equals("UNSET", ignoreCase = true)) {
                envPin.split(',').forEach { part ->
                    val cleaned = part.replace(":", "").trim().uppercase(Locale.US)
                    if (cleaned.isNotEmpty()) add(cleaned)
                }
            }
        }

        if (!allowedHashes.contains(certSha.uppercase(Locale.US))) {
            return IntegrityStatus(false, certSha, "APK signature verification failed")
        }

        return IntegrityStatus(true, certSha, null)
    }

    @Suppress("DEPRECATION")
    fun readApkSigningSha256(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val sigBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }

            if (sigBytes == null) return@runCatching ""
            val digest = MessageDigest.getInstance("SHA-256").digest(sigBytes)
            buildString(digest.size * 2) {
                for (b in digest) {
                    append(String.format(Locale.US, "%02X", b))
                }
            }
        }.getOrDefault("")
    }

    private fun hasHookingFramework(): Boolean {
        val suspectClasses = listOf(
            "de.robv.android.xposed.XposedBridge",
            "de.robv.android.xposed.XposedHelpers",
            "com.saurik.substrate.MS"
        )
        for (cls in suspectClasses) {
            try {
                Class.forName(cls)
                return true
            } catch (_: Throwable) {
            }
        }

        val stackHit = Thread.currentThread().stackTrace.any { frame ->
            val name = frame.className.lowercase(Locale.US)
            "xposed" in name || "lsposed" in name || "edxposed" in name || "frida" in name
        }
        if (stackHit) return true

        val mapsHit = runCatching {
            val maps = File("/proc/self/maps")
            if (!maps.exists()) false
            else maps.useLines { seq ->
                seq.any { line ->
                    val low = line.lowercase(Locale.US)
                    "frida" in low || "xposed" in low || "lsposed" in low || "edxposed" in low || "gadget" in low
                }
            }
        }.getOrDefault(false)

        return mapsHit
    }

    private fun isFridaPortOpen(): Boolean {
        val ports = intArrayOf(27042, 27043)
        for (port in ports) {
            val open = runCatching {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress("127.0.0.1", port), 50)
                    true
                }
            }.getOrDefault(false)
            if (open) return true
        }
        return false
    }
}
