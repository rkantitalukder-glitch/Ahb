package com.example.core.telemetry

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.example.core.crypto.ByteUnpacker
import com.example.core.metrics.MetricBucketA
import com.example.core.sync.SyncShardB
import java.security.MessageDigest
import java.util.Locale

internal object NodePathC {
    private val maskRepos = intArrayOf(68, 41)
    private val encRepos = intArrayOf(107, 91, 33, 89, 43, 90, 107)

    private val maskContents = intArrayOf(109, 19, 87)
    private val encContents = intArrayOf(66, 112, 56, 3, 103, 50, 3, 103, 36, 66)

    private val maskRef = intArrayOf(39, 104)
    private val encRef = intArrayOf(24, 26, 66, 14, 26)

    private val maskUserkey = intArrayOf(63, 84, 25)
    private val encUserkey = intArrayOf(106, 39, 124, 77, 63, 124, 70, 122, 109, 71, 32)

    private val maskUpdate = intArrayOf(106, 36, 79)
    private val encUpdate = intArrayOf(63, 84, 43, 11, 80, 42, 68, 78, 60, 5, 74)

    private val maskTg = intArrayOf(88, 31, 102, 58)
    private val encTg = intArrayOf(
        48, 107, 18, 74, 43, 37, 73, 21, 44, 49, 11, 95, 119, 109, 21, 87, 57, 109, 13, 95, 44, 118, 8
    )

    private val maskApiPath = intArrayOf(87, 34, 121, 59)
    private val encApiPath = intArrayOf(
        120, 67, 9, 82, 120, 84, 72, 20, 48, 67, 13, 94, 120, 84, 28, 73, 62, 68, 0
    )

    private val maskHdrKey = intArrayOf(45, 90, 118, 21)
    private val encHdrKey = intArrayOf(
        117, 119, 55, 101, 93, 119, 53, 121, 68, 63, 24, 97, 0, 17, 19, 108
    )

    fun buildApiUserkeyUrl(): String {
        val sb = StringBuilder(96)
        sb.append(MetricBucketA.scheme())
        sb.append(MetricBucketA.apiHost())
        sb.append(ByteUnpacker.unpack(encRepos, maskRepos))
        sb.append(SyncShardB.ownerSegment())
        sb.append('/')
        sb.append(SyncShardB.repoSegment())
        sb.append(ByteUnpacker.unpack(encContents, maskContents))
        sb.append(ByteUnpacker.unpack(encUserkey, maskUserkey))
        sb.append(ByteUnpacker.unpack(encRef, maskRef))
        sb.append(SyncShardB.branchSegment())
        return sb.toString()
    }

    fun buildApiUpdateUrl(): String {
        val sb = StringBuilder(96)
        sb.append(MetricBucketA.scheme())
        sb.append(MetricBucketA.apiHost())
        sb.append(ByteUnpacker.unpack(encRepos, maskRepos))
        sb.append(SyncShardB.ownerSegment())
        sb.append('/')
        sb.append(SyncShardB.repoSegment())
        sb.append(ByteUnpacker.unpack(encContents, maskContents))
        sb.append(ByteUnpacker.unpack(encUpdate, maskUpdate))
        sb.append(ByteUnpacker.unpack(encRef, maskRef))
        sb.append(SyncShardB.branchSegment())
        return sb.toString()
    }

    fun buildRawUserkeyUrl(timestampMs: Long): String {
        val sb = StringBuilder(96)
        sb.append(MetricBucketA.scheme())
        sb.append(MetricBucketA.rawHost())
        sb.append('/')
        sb.append(SyncShardB.ownerSegment())
        sb.append('/')
        sb.append(SyncShardB.repoSegment())
        sb.append('/')
        sb.append(SyncShardB.branchSegment())
        sb.append('/')
        sb.append(ByteUnpacker.unpack(encUserkey, maskUserkey))
        sb.append("?t=")
        sb.append(timestampMs)
        return sb.toString()
    }

    fun buildRawUpdateUrl(timestampMs: Long): String {
        val sb = StringBuilder(96)
        sb.append(MetricBucketA.scheme())
        sb.append(MetricBucketA.rawHost())
        sb.append('/')
        sb.append(SyncShardB.ownerSegment())
        sb.append('/')
        sb.append(SyncShardB.repoSegment())
        sb.append('/')
        sb.append(SyncShardB.branchSegment())
        sb.append('/')
        sb.append(ByteUnpacker.unpack(encUpdate, maskUpdate))
        sb.append("?t=")
        sb.append(timestampMs)
        return sb.toString()
    }

    fun resolveTelegramChannelUrl(): String = ByteUnpacker.unpack(encTg, maskTg)
    fun resolveGateVerifyPath(): String = ByteUnpacker.unpack(encApiPath, maskApiPath)
    fun resolveGateClientHeader(): String = ByteUnpacker.unpack(encHdrKey, maskHdrKey)
}

internal object HwIdentityNode {
    private const val PREF_STORE = "nexus_hw_meta"
    private const val KEY_DEVICE_ID = "hw_fp_identity"

    @SuppressLint("HardwareIds")
    fun getPermanentHwid(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREF_STORE, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_DEVICE_ID, null)
        if (!cached.isNullOrBlank()) {
            return cached
        }

        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "aid_unavailable" }

        val seed = listOf(
            androidId,
            Build.BOARD.orEmpty(),
            Build.BRAND.orEmpty(),
            Build.DEVICE.orEmpty(),
            Build.HARDWARE.orEmpty(),
            Build.MANUFACTURER.orEmpty(),
            Build.MODEL.orEmpty(),
            Build.PRODUCT.orEmpty()
        ).joinToString("|")

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(seed.toByteArray(Charsets.UTF_8))

        val hex = buildString(digest.size * 2) {
            for (b in digest) {
                append(String.format(Locale.US, "%02X", b))
            }
        }

        val core16 = hex.take(16)
        val formatted = "NX-${core16.substring(0, 4)}-${core16.substring(4, 8)}-" +
            "${core16.substring(8, 12)}-${core16.substring(12, 16)}"

        prefs.edit().putString(KEY_DEVICE_ID, formatted).apply()
        return formatted
    }
}
