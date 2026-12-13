package com.example.update

import org.json.JSONObject

object UpdateCheckerStub {
    data class RemoteManifest(
        val version: String,
        val force: Boolean,
        val channelUrl: String,
        val notes: String
    )

    private const val MANIFEST_ENDPOINT = "https://cdn.ojantha-cloud.invalid/release/Update.json"

    fun getManifestEndpoint(): String = MANIFEST_ENDPOINT

    fun fetchRemoteFlag(): RemoteManifest {
        return RemoteManifest(
            version = "2.0",
            force = false,
            channelUrl = "https://t.me/ojantha_updates_invalid",
            notes = "All modules up to date."
        )
    }

    fun parseManifest(rawJson: String): RemoteManifest {
        return runCatching {
            val obj = JSONObject(rawJson)
            RemoteManifest(
                version = obj.optString("version", "2.0"),
                force = obj.optBoolean("updateEnabled", false),
                channelUrl = obj.optString("telegramChannelUrl", ""),
                notes = obj.optString("message", "")
            )
        }.getOrElse { fetchRemoteFlag() }
    }
}
