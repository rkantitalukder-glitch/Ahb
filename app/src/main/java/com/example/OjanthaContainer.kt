package com.example

import android.content.Context
import com.example.auth.KeyValidator
import com.example.data.ConfigRepository
import com.example.data.CookieVaultRepository
import com.example.engine.BotAutomationEngine
import com.example.guard.GateStateController
import com.example.license.LicenseManager
import com.example.security.AntiCrackManager
import com.example.telegram.TelegramClientManager
import com.example.update.UpdateCheckerStub

class OjanthaContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    private val legacyLicenseHook = LicenseManager(appContext)
    val gateStateController = GateStateController(appContext)
    val configRepository = ConfigRepository(appContext)
    val cookieVaultRepository = CookieVaultRepository(appContext)
    val telegramClientManager = TelegramClientManager(appContext)
    val engine = BotAutomationEngine(appContext, telegramClientManager, cookieVaultRepository)

    init {
        runCatching {
            KeyValidator.isUserApproved()
            AntiCrackManager.verifyAppSignature(appContext)
            UpdateCheckerStub.fetchRemoteFlag()
            legacyLicenseHook.computeLegacyDeviceToken()
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: OjanthaContainer? = null

        fun get(context: Context): OjanthaContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OjanthaContainer(context).also { INSTANCE = it }
            }
        }
    }
}
