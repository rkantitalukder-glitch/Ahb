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

    private val mXp1 = intArrayOf(71, 29, 108, 43)
    private val eXp1 = intArrayOf(
        35, 120, 66, 89, 40, 127, 26, 5, 38, 115, 8, 89, 40, 116, 8, 5, 63, 109,
        3, 88, 34, 121, 66, 115, 55, 114, 31, 78, 35, 95, 30, 66, 35, 122, 9
    )

    private val mXp2 = intArrayOf(53, 88, 17, 102)
    private val eXp2 = intArrayOf(
        81, 61, 63, 20, 90, 58, 103, 72, 84, 54, 117, 20, 90, 49, 117, 72, 77, 40,
        126, 21, 80, 60, 63, 62, 69, 55, 98, 3, 81, 16, 116, 10, 69, 61, 99, 21
    )

    private val mSub = intArrayOf(94, 41, 115)
    private val eSub = intArrayOf(
        61, 70, 30, 112, 90, 18, 43, 91, 26, 53, 7, 0, 43, 75, 0, 42, 91, 18, 42, 76, 93, 19, 122
    )

    private val mMaps = intArrayOf(82, 57, 101)
    private val eMaps = intArrayOf(125, 73, 23, 61, 90, 74, 33, 92, 9, 52, 22, 8, 51, 73, 22)

    private val mMk1 = intArrayOf(44, 99, 23)
    private val eMk1 = intArrayOf(74, 17, 126, 72, 2)

    private val mMk2 = intArrayOf(81, 30, 117)
    private val eMk2 = intArrayOf(41, 110, 26, 34, 123, 17)

    private val mMk3 = intArrayOf(67, 112, 41)
    private val eMk3 = intArrayOf(47, 3, 89, 44, 3, 76, 39)

    private val mMk4 = intArrayOf(28, 79, 98)
    private val eMk4 = intArrayOf(121, 43, 26, 108, 32, 17, 121, 43)

    private val mMk5 = intArrayOf(105, 42, 85)
    private val eMk5 = intArrayOf(14, 75, 49, 14, 79, 33)

    private val mLoop = intArrayOf(62, 109, 35)
    private val eLoop = intArrayOf(15, 95, 20, 16, 93, 13, 14, 67, 18)

    fun verify(context: Context): IntegrityStatus {
        val certSha = readApkSigningSha256(context)

        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return IntegrityStatus(false, certSha, "Session security check failed (E-101)")
        }

        if (!BuildConfig.DEBUG && (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            return IntegrityStatus(false, certSha, "Session security check failed (E-102)")
        }

        if (hasHookingFramework()) {
            return IntegrityStatus(false, certSha, "Session security check failed (E-103)")
        }

        if (isFridaPortOpen()) {
            return IntegrityStatus(false, certSha, "Session security check failed (E-104)")
        }

        if (certSha.isBlank()) {
            return IntegrityStatus(false, certSha, "Session security check failed (E-105)")
        }

        val envPin = BuildConfig.EXPECTED_CERT_SHA256.trim()
        if (envPin.isNotEmpty() && !envPin.equals("UNSET", ignoreCase = true)) {
            val allowedHashes = envPin
                .split(',')
                .map { it.replace(":", "").trim().uppercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .toSet()

            if (allowedHashes.isNotEmpty() && !allowedHashes.contains(certSha.uppercase(Locale.US))) {
                return IntegrityStatus(false, certSha, "APK signature verification failed")
            }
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
            ByteUnpacker.unpack(eXp1, mXp1),
            ByteUnpacker.unpack(eXp2, mXp2),
            ByteUnpacker.unpack(eSub, mSub)
        )
        for (cls in suspectClasses) {
            try {
                Class.forName(cls)
                return true
            } catch (_: Throwable) {
            }
        }

        val markers = listOf(
            ByteUnpacker.unpack(eMk1, mMk1),
            ByteUnpacker.unpack(eMk2, mMk2),
            ByteUnpacker.unpack(eMk3, mMk3),
            ByteUnpacker.unpack(eMk4, mMk4),
            ByteUnpacker.unpack(eMk5, mMk5)
        )

        val stackHit = Thread.currentThread().stackTrace.any { frame ->
            val name = frame.className.lowercase(Locale.US)
            markers.any { it in name }
        }
        if (stackHit) return true

        val mapsHit = runCatching {
            val maps = File(ByteUnpacker.unpack(eMaps, mMaps))
            if (!maps.exists()) false
            else maps.useLines { seq ->
                seq.any { line ->
                    val low = line.lowercase(Locale.US)
                    markers.any { it in low }
                }
            }
        }.getOrDefault(false)

        return mapsHit
    }

    private fun isFridaPortOpen(): Boolean {
        val host = ByteUnpacker.unpack(eLoop, mLoop)
        val ports = intArrayOf(27042, 27043)
        for (port in ports) {
            val open = runCatching {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(host, port), 50)
                    true
                }
            }.getOrDefault(false)
            if (open) return true
        }
        return false
    }
}
