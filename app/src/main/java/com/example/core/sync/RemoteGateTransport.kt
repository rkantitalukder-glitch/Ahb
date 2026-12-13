package com.example.core.sync

import android.content.Context
import android.util.Base64
import com.example.BuildConfig
import com.example.core.crypto.RuntimeLeaseVault
import com.example.core.metrics.MetricBucketA
import com.example.core.telemetry.HwIdentityNode
import com.example.core.telemetry.NodePathC
import com.example.guard.integrity.EnvProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateMetadata(
    val updateEnabled: Boolean,
    val version: String,
    val title: String,
    val message: String,
    val telegramChannelUrl: String,
    val forceJoinTelegram: Boolean,
    val updatedAt: String
)

sealed interface GateState {
    val hwid: String

    data class Checking(override val hwid: String) : GateState
    data class Approved(
        override val hwid: String,
        val telegramChannelUrl: String
    ) : GateState

    data class ForceUpdate(
        override val hwid: String,
        val update: UpdateMetadata
    ) : GateState

    data class Locked(
        override val hwid: String,
        val reason: String,
        val telegramChannelUrl: String,
        val isTamper: Boolean = false
    ) : GateState
}

internal object RemoteGateTransport {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private sealed interface UpdateOutcome {
        data class Found(val metadata: UpdateMetadata) : UpdateOutcome
        data object Absent : UpdateOutcome
        data class Failed(val reason: String) : UpdateOutcome
    }

    private sealed interface TextOutcome {
        data class Ok(val text: String) : TextOutcome
        data class Failed(val reason: String) : TextOutcome
    }

    suspend fun verifyLive(context: Context): GateState = withContext(Dispatchers.IO) {
        val hwid = HwIdentityNode.getPermanentHwid(context)
        val defaultTg = NodePathC.resolveTelegramChannelUrl()

        val integrity = EnvProbe.verify(context)
        if (!integrity.ok) {
            RuntimeLeaseVault.revokeLease()
            return@withContext GateState.Locked(
                hwid = hwid,
                reason = integrity.reason ?: "Session security check failed.",
                telegramChannelUrl = defaultTg,
                isTamper = true
            )
        }

        val rawBackend = BuildConfig.LICENSE_BACKEND_URL.trim()
        val backendBase = if (rawBackend.equals("UNSET", ignoreCase = true)) "" else rawBackend.trimEnd('/')
        val resolved = if (backendBase.isNotEmpty()) {
            verifyViaAuthenticatedBackend(
                backendBase = backendBase,
                hwid = hwid,
                certSha256 = integrity.certSha256,
                defaultTg = defaultTg
            )
        } else {
            verifyViaPrimaryEndpoint(hwid = hwid, defaultTg = defaultTg)
        }

        if (resolved is GateState.Approved) {
            RuntimeLeaseVault.grantLease(context, hwid)
        } else {
            RuntimeLeaseVault.revokeLease()
        }
        return@withContext resolved
    }

    private fun verifyViaPrimaryEndpoint(hwid: String, defaultTg: String): GateState {
        when (val upd = fetchUpdateJson(defaultTg)) {
            is UpdateOutcome.Found -> {
                if (upd.metadata.updateEnabled) {
                    return GateState.ForceUpdate(hwid = hwid, update = upd.metadata)
                }
            }
            is UpdateOutcome.Absent -> Unit
            is UpdateOutcome.Failed -> {
                return GateState.Locked(
                    hwid = hwid,
                    reason = upd.reason,
                    telegramChannelUrl = defaultTg
                )
            }
        }

        return when (val keys = fetchUserkeyText()) {
            is TextOutcome.Failed -> GateState.Locked(
                hwid = hwid,
                reason = keys.reason,
                telegramChannelUrl = defaultTg
            )

            is TextOutcome.Ok -> {
                if (isHwidApproved(keys.text, hwid)) {
                    GateState.Approved(
                        hwid = hwid,
                        telegramChannelUrl = defaultTg
                    )
                } else {
                    GateState.Locked(
                        hwid = hwid,
                        reason = "Device not authorized. Send your Device ID to Admin for approval.",
                        telegramChannelUrl = defaultTg
                    )
                }
            }
        }
    }

    private fun verifyViaAuthenticatedBackend(
        backendBase: String,
        hwid: String,
        certSha256: String,
        defaultTg: String
    ): GateState {
        return try {
            val payload = JSONObject().apply {
                put("hwid", hwid)
                put("version", BuildConfig.VERSION_NAME)
                put("certSha256", certSha256)
            }.toString()

            val builder = Request.Builder()
                .url("$backendBase${NodePathC.resolveGateVerifyPath()}")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header(MetricBucketA.cacheHeaderName(), MetricBucketA.cacheHeaderVal())

            val rawToken = BuildConfig.LICENSE_APP_TOKEN.trim()
            val token = if (rawToken.equals("UNSET", ignoreCase = true)) "" else rawToken
            if (token.isNotEmpty()) {
                builder.header(NodePathC.resolveGateClientHeader(), token)
            }

            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty().trim()
                if (!resp.isSuccessful || !raw.startsWith("{")) {
                    return GateState.Locked(
                        hwid = hwid,
                        reason = "Server verification failed (HTTP ${resp.code}).",
                        telegramChannelUrl = defaultTg
                    )
                }

                val json = JSONObject(raw)
                val status = json.optString("status", "")
                val updObj = json.optJSONObject("update")
                val updateEnabled = json.optBoolean("updateEnabled", false) ||
                    (updObj?.optBoolean("updateEnabled", false) == true)

                if (status == "FORCE_UPDATE" || updateEnabled) {
                    val meta = parseUpdateJsonObject(updObj ?: json, defaultTg).copy(updateEnabled = true)
                    return GateState.ForceUpdate(hwid = hwid, update = meta)
                }

                val approved = status == "APPROVED" && json.optBoolean("approved", false)
                if (approved) {
                    GateState.Approved(hwid = hwid, telegramChannelUrl = defaultTg)
                } else {
                    val msg = json.optString("message", "").ifBlank {
                        "Device not authorized. Send your Device ID to Admin."
                    }
                    GateState.Locked(
                        hwid = hwid,
                        reason = msg,
                        telegramChannelUrl = defaultTg
                    )
                }
            }
        } catch (_: Exception) {
            GateState.Locked(
                hwid = hwid,
                reason = "Cannot reach verification server. Check internet connection.",
                telegramChannelUrl = defaultTg
            )
        }
    }

    private fun fetchUpdateJson(defaultTg: String): UpdateOutcome {
        val cacheName = MetricBucketA.cacheHeaderName()
        val cacheVal = MetricBucketA.cacheHeaderVal()
        val acceptVal = MetricBucketA.acceptHeaderVal()

        // 1. GitHub Contents API
        try {
            val apiReq = Request.Builder()
                .url(NodePathC.buildApiUpdateUrl())
                .get()
                .header("Accept", acceptVal)
                .header(cacheName, cacheVal)
                .build()

            client.newCall(apiReq).execute().use { resp ->
                if (resp.code == 200) {
                    val body = resp.body?.string().orEmpty().trim()
                    val decoded = decodeGithubContentsJson(body)
                    if (decoded != null && decoded.trimStart().startsWith("{")) {
                        val meta = parseUpdateJsonObject(JSONObject(decoded), defaultTg)
                        return UpdateOutcome.Found(meta)
                    }
                } else if (resp.code == 404) {
                    // Check raw fallback just in case API returned 404 or private repo gate applies
                    return fetchRawUpdateFallback(defaultTg)
                }
            }
        } catch (_: Exception) {
        }

        // 2. Raw fallback with cache-busting timestamp & Cache-Control: no-cache
        return fetchRawUpdateFallback(defaultTg)
    }

    private fun fetchRawUpdateFallback(defaultTg: String): UpdateOutcome {
        return try {
            val rawReq = Request.Builder()
                .url(NodePathC.buildRawUpdateUrl(System.currentTimeMillis()))
                .get()
                .header(MetricBucketA.cacheHeaderName(), MetricBucketA.cacheHeaderVal())
                .build()

            client.newCall(rawReq).execute().use { resp ->
                when (resp.code) {
                    200 -> {
                        val raw = resp.body?.string().orEmpty().trim()
                        if (raw.startsWith("{")) {
                            UpdateOutcome.Found(parseUpdateJsonObject(JSONObject(raw), defaultTg))
                        } else {
                            UpdateOutcome.Failed("Invalid server payload.")
                        }
                    }
                    404 -> UpdateOutcome.Absent
                    401, 403 -> UpdateOutcome.Failed(
                        "Server authentication required (HTTP ${resp.code})."
                    )
                    else -> UpdateOutcome.Failed("Verification unavailable (HTTP ${resp.code}).")
                }
            }
        } catch (_: Exception) {
            UpdateOutcome.Failed("Offline: Live verification required.")
        }
    }

    private fun fetchUserkeyText(): TextOutcome {
        val cacheName = MetricBucketA.cacheHeaderName()
        val cacheVal = MetricBucketA.cacheHeaderVal()
        val acceptVal = MetricBucketA.acceptHeaderVal()

        try {
            val apiReq = Request.Builder()
                .url(NodePathC.buildApiUserkeyUrl())
                .get()
                .header("Accept", acceptVal)
                .header(cacheName, cacheVal)
                .build()

            client.newCall(apiReq).execute().use { resp ->
                if (resp.code == 200) {
                    val body = resp.body?.string().orEmpty().trim()
                    val decoded = decodeGithubContentsJson(body)
                    if (decoded != null) {
                        return TextOutcome.Ok(decoded)
                    }
                }
            }
        } catch (_: Exception) {
        }

        return try {
            val rawReq = Request.Builder()
                .url(NodePathC.buildRawUserkeyUrl(System.currentTimeMillis()))
                .get()
                .header(cacheName, cacheVal)
                .build()

            client.newCall(rawReq).execute().use { resp ->
                when (resp.code) {
                    200 -> TextOutcome.Ok(resp.body?.string().orEmpty())
                    401, 403, 404 -> TextOutcome.Failed(
                        "Access verification denied (HTTP ${resp.code})."
                    )
                    else -> TextOutcome.Failed("Verification error (HTTP ${resp.code}).")
                }
            }
        } catch (_: Exception) {
            TextOutcome.Failed("Offline: Connect to internet and tap Verify Access.")
        }
    }

    internal fun isHwidApproved(rawText: String, hwid: String): Boolean {
        val target = hwid.trim()
        if (target.isEmpty()) return false
        return rawText
            .lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .any { it.equals(target, ignoreCase = true) }
    }

    internal fun decodeGithubContentsJson(apiBody: String): String? {
        return runCatching {
            val json = JSONObject(apiBody)
            val contentB64 = json.optString("content", "")
                .replace("\n", "")
                .replace("\r", "")
                .trim()
            if (contentB64.isEmpty()) return null
            val bytes = Base64.decode(contentB64, Base64.DEFAULT)
            String(bytes, Charsets.UTF_8)
        }.getOrNull()
    }

    internal fun parseUpdateJsonObject(json: JSONObject, defaultTg: String): UpdateMetadata {
        val url = json.optString("telegramChannelUrl", "").trim().ifBlank { defaultTg }
        return UpdateMetadata(
            updateEnabled = json.optBoolean("updateEnabled", false),
            version = json.optString("version", "2.0").ifBlank { "2.0" },
            title = json.optString("title", "Update Required").ifBlank { "Update Required" },
            message = json.optString(
                "message",
                "A mandatory update has been released. Join our Telegram channel for the latest version."
            ),
            telegramChannelUrl = url,
            forceJoinTelegram = json.optBoolean("forceJoinTelegram", true),
            updatedAt = json.optString("updatedAt", "")
        )
    }
}
