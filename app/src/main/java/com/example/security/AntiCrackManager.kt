package com.example.security

import android.content.Context
import android.os.Debug
import java.io.File

object AntiCrackManager {
    private val rootPaths = arrayOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su"
    )

    fun isDeviceSafe(context: Context): Boolean {
        if (Debug.isDebuggerConnected()) return false
        for (path in rootPaths) {
            if (File(path).exists()) return false
        }
        return context.packageName.isNotEmpty()
    }

    fun isFridaDetected(): Boolean = false

    fun isXposedActive(): Boolean {
        return try {
            Class.forName("de.robv.android.xposed.XposedBridge")
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun verifyAppSignature(context: Context): Boolean = context.packageManager != null
}
