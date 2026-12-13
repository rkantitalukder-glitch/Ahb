package com.example.network

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface IgInfoResult {
    data class Success(
        val username: String,
        val firstName: String = "",
        val email: String,
        val phoneNumber: String
    ) : IgInfoResult

    data class Failure(
        val message: String,
        val isNetworkError: Boolean = false
    ) : IgInfoResult
}

sealed interface IgEditResult {
    data class Success(val message: String = "Profile updated") : IgEditResult
    data class Failure(val message: String) : IgEditResult
}

object InstagramApiClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val sessionRegex = Regex("sessionid=([^;\\s]+)")
    private val csrfRegex = Regex("csrftoken=([^;]+)")

    fun extractSessionId(raw: String): String {
        val match = sessionRegex.find(raw.trim())
        return match?.groupValues?.getOrNull(1)?.trim() ?: raw.trim()
    }

    fun extractUserId(sessionId: String): String {
        return sessionId.replace("%3A", ":").split(":").firstOrNull().orEmpty()
    }

    fun toBearer(sessionId: String): String {
        val uid = extractUserId(sessionId)
        val payload = JSONObject().apply {
            put("ds_user_id", uid)
            put("sessionid", sessionId)
        }.toString()
        val encoded = Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "Bearer IGT:2:$encoded"
    }

    fun validateSessionId(sessionId: String): Boolean {
        val parts = sessionId.replace("%3A", ":").split(":")
        return parts.size >= 3 && parts[0].isNotEmpty() && parts[0].all { it.isDigit() }
    }

    suspend fun getInfo(sessionId: String, fullCookie: String): IgInfoResult =
        withContext(Dispatchers.IO) {
            val bearer = toBearer(sessionId)
            val request = Request.Builder()
                .url("https://www.instagram.com/api/v1/accounts/edit/web_form_data/")
                .get()
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .header("Accept", "*/*")
                .header("authorization", bearer)
                .header("x-ig-app-id", "936619743392459")
                .header("Origin", "https://www.instagram.com")
                .header("Cookie", fullCookie)
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty().trim()
                    if (!body.startsWith("{")) {
                        return@withContext IgInfoResult.Failure("Dead (non-JSON)")
                    }
                    val json = JSONObject(body)
                    val formData = json.optJSONObject("form_data")
                        ?: return@withContext IgInfoResult.Failure("login failed")

                    IgInfoResult.Success(
                        username = formData.optString("username", ""),
                        firstName = formData.optString("first_name", ""),
                        email = formData.optString("email", ""),
                        phoneNumber = formData.optString("phone_number", "")
                    )
                }
            } catch (e: Exception) {
                IgInfoResult.Failure(
                    message = e.message ?: "Timeout/Net",
                    isNetworkError = true
                )
            }
        }

    suspend fun changeProfile(
        sessionId: String,
        info: IgInfoResult.Success,
        newUsername: String,
        newFirstName: String,
        fullCookie: String
    ): IgEditResult = withContext(Dispatchers.IO) {
        val uid = extractUserId(sessionId)
        val csrfToken = csrfRegex.find(fullCookie)?.groupValues?.getOrNull(1) ?: "missing"

        val formBody = FormBody.Builder()
            .add("_csrftoken", csrfToken)
            .add("_uid", uid)
            .add("_uuid", "6f8e51dd-6663-4d93-a5a2-9d9e23126837")
            .add("device_id", "android-ec0d029217328701")
            .add("email", info.email.trim())
            .add("phone_number", info.phoneNumber.trim())
            .add("username", newUsername)
            .add("first_name", newFirstName)
            .add("biography", "")
            .add("external_url", "")
            .add("chaining_enabled", "on")
            .build()

        val request = Request.Builder()
            .url("https://www.instagram.com/api/v1/web/accounts/edit/")
            .post(formBody)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            .header("X-CSRFToken", csrfToken)
            .header("X-IG-App-ID", "936619743392459")
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("Cookie", fullCookie)
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty().trim()
                if (!body.startsWith("{")) {
                    return@withContext IgEditResult.Failure("Server non-JSON")
                }
                val json = JSONObject(body)
                if (
                    json.optString("status") == "ok" ||
                    json.optString("message") == "feedback_required" ||
                    json.has("user")
                ) {
                    IgEditResult.Success("Profile updated")
                } else {
                    IgEditResult.Failure(json.optString("message", "Unknown error"))
                }
            }
        } catch (e: Exception) {
            IgEditResult.Failure(e.message ?: "Network error")
        }
    }
}
