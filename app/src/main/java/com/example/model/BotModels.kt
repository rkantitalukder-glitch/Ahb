package com.example.model

import java.util.UUID

enum class AppTab {
    DASHBOARD,
    COOKIES,
    BOT_STUDIO,
    TELEGRAM
}

enum class EngineMode(val label: String) {
    BOT_PUSH("Bot Push"),
    LIVE_CHECK("Live Check"),
    PROFILE_CHANGER("Name & User")
}

data class TaskRatePreset(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val categoryButton: String,
    val taskButton: String,
    val rateUsd: Double,
    val requiresTwoFa: Boolean = true
)

data class AppConfig(
    val apiId: String = "",
    val apiHash: String = "",
    val phoneNumber: String = "",
    val telegramPassword: String = "",
    val sessionName: String = "default_session",
    val targetBotUsername: String = "@taskazk_bot",
    val startCommand: String = "/start",
    val tasksMenuButton: String = "Tasks",
    val startTaskButton: String = "Start",
    val confirmRegisteredButton: String = "Account registered",
    val taskTwoFaKey: String = "",
    val selectedPresetId: String = DEFAULT_PRESET_NO_2FA_ID,
    val ratePresets: List<TaskRatePreset> = defaultRatePresets(),
    val batchLimit: Int = 20,
    val batchCooldownMinutes: Int = 5,
    val hourlyZeroCooldownMinutes: Int = 10,
    val checkerDelayMs: Long = 1200L
) {
    val activePreset: TaskRatePreset
        get() = ratePresets.firstOrNull { it.id == selectedPresetId }
            ?: ratePresets.firstOrNull()
            ?: defaultRatePresets().first()

    companion object {
        const val DEFAULT_PRESET_NO_2FA_ID = "preset_no_2fa_038"
        const val DEFAULT_PRESET_WITH_2FA_048_ID = "preset_with_2fa_048"
        const val DEFAULT_PRESET_COOKIE_035_ID = "preset_cookie_0350"
        const val DEFAULT_PRESET_CREATE_030_ID = "preset_create_0300"
        const val DEFAULT_PRESET_2FA_035_ID = "preset_2fa_0350"
        const val DEFAULT_PRESET_INBOXDEAL_IG_ID = "preset_inboxdeal_ig"

        fun defaultRatePresets(): List<TaskRatePreset> = listOf(
            TaskRatePreset(
                id = DEFAULT_PRESET_NO_2FA_ID,
                label = "Create Inst (No 2FA) ($0.038)",
                categoryButton = "",
                taskButton = "Create Inst (No 2FA) ($0.038)",
                rateUsd = 0.038,
                requiresTwoFa = false
            ),
            TaskRatePreset(
                id = DEFAULT_PRESET_WITH_2FA_048_ID,
                label = "Create Inst with 2FA ($0.048)",
                categoryButton = "",
                taskButton = "Create Inst with 2FA ($0.048)",
                rateUsd = 0.048,
                requiresTwoFa = true
            ),
            TaskRatePreset(
                id = DEFAULT_PRESET_COOKIE_035_ID,
                label = "🍪 ($0.0350)",
                categoryButton = "",
                taskButton = "🍪 ($0.0350)",
                rateUsd = 0.0350,
                requiresTwoFa = false
            ),
            TaskRatePreset(
                id = DEFAULT_PRESET_CREATE_030_ID,
                label = "🍪 Create Inst ($0.0300)",
                categoryButton = "🍪 ($0.0350)",
                taskButton = "🍪 Create Inst ($0.0300)",
                rateUsd = 0.0300,
                requiresTwoFa = false
            ),
            TaskRatePreset(
                id = DEFAULT_PRESET_2FA_035_ID,
                label = "Create Inst (2FA) ($0.0350)",
                categoryButton = "",
                taskButton = "Create Inst (2FA) ($0.0350)",
                rateUsd = 0.0350,
                requiresTwoFa = true
            ),
            TaskRatePreset(
                id = DEFAULT_PRESET_INBOXDEAL_IG_ID,
                label = "🍪 Instagram Cookies (৳5)",
                categoryButton = "",
                taskButton = "🍪 Instagram Cookies",
                rateUsd = 0.0420,
                requiresTwoFa = false
            )
        )
    }
}

enum class CookieBucket(val displayName: String, val fileName: String) {
    QUEUE("Queue", "cookies.txt"),
    LIVE("Live", "live_cookies.txt"),
    USED("Used", "used.txt"),
    LOGIN_FAILED("Login✘", "login_failed.txt"),
    DEAD("Dead", "dead_cookies.txt")
}

data class CookieEntry(
    val id: String = UUID.randomUUID().toString(),
    val rawCookie: String,
    val userId: String,
    val username: String? = null,
    val bucket: CookieBucket = CookieBucket.QUEUE,
    val note: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class LogLevel {
    OK,
    ERR,
    INFO,
    WARN
}

data class LogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

data class BotEngineState(
    val isRunning: Boolean = false,
    val currentAction: String = "Idle",
    val currentTask: String = "—",
    val okCount: Int = 0,
    val failCount: Int = 0,
    val loginFailCount: Int = 0,
    val startTimeMs: Long = 0L,
    val cooldownRemainingSec: Int = 0,
    val logs: List<LogEntry> = emptyList()
) {
    val totalProcessed: Int get() = okCount + failCount + loginFailCount
    val winRatePercent: Int
        get() = if (totalProcessed == 0) 0 else ((okCount.toFloat() / totalProcessed) * 100f).toInt()
}

data class CheckerState(
    val isChecking: Boolean = false,
    val total: Int = 0,
    val checked: Int = 0,
    val liveCount: Int = 0,
    val deadCount: Int = 0,
    val errorCount: Int = 0,
    val results: List<LogEntry> = emptyList()
)

data class ProfileChangerState(
    val isRunning: Boolean = false,
    val currentAction: String = "Idle",
    val totalTargets: Int = 0,
    val processedCount: Int = 0,
    val updatedCount: Int = 0,
    val skippedCount: Int = 0,
    val failedCount: Int = 0,
    val logs: List<LogEntry> = emptyList()
)

sealed interface TelegramAuthState {
    data object Disconnected : TelegramAuthState
    data object Initializing : TelegramAuthState
    data object WaitPhoneNumber : TelegramAuthState
    data class WaitCode(val phoneHint: String = "") : TelegramAuthState
    data class WaitPassword(val passwordHint: String = "") : TelegramAuthState
    data class Ready(
        val displayName: String,
        val username: String?,
        val phoneNumber: String?
    ) : TelegramAuthState
    data class Error(val message: String) : TelegramAuthState
}
