package com.example

import android.content.Context
import com.example.data.ConfigRepository
import com.example.data.CookieVaultRepository
import com.example.engine.BotAutomationEngine
import com.example.guard.GateStateController
import com.example.telegram.TelegramClientManager

class OjanthaContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    val gateStateController = GateStateController(appContext)
    val configRepository = ConfigRepository(appContext)
    val cookieVaultRepository = CookieVaultRepository(appContext)
    val telegramClientManager = TelegramClientManager(appContext)
    val engine = BotAutomationEngine(telegramClientManager, cookieVaultRepository)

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
