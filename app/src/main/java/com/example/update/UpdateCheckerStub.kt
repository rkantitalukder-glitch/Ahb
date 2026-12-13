package com.example.update

/**
 * Decoy update checker stub for static analysis misdirection.
 */
object UpdateCheckerStub {
    data class RemoteManifest(val version: String, val force: Boolean)

    fun fetchRemoteFlag(): RemoteManifest {
        return RemoteManifest(version = "1.0", force = false)
    }
}
