package com.example.engine

import com.example.data.CookieVaultRepository
import com.example.model.AppConfig
import com.example.model.BotEngineState
import com.example.model.CheckerState
import com.example.model.CookieBucket
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.model.TelegramAuthState
import com.example.network.IgEditResult
import com.example.network.IgInfoResult
import com.example.network.InstagramApiClient
import com.example.telegram.TelegramClientManager
import com.example.telegram.TelegramRpcException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BotTaskPayload(
    val firstName: String,
    val username: String
)

class BotAutomationEngine(
    private val telegram: TelegramClientManager,
    private val vault: CookieVaultRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var botJob: Job? = null
    private var checkerJob: Job? = null

    private val _botState = MutableStateFlow(BotEngineState())
    val botState: StateFlow<BotEngineState> = _botState.asStateFlow()

    private val _checkerState = MutableStateFlow(CheckerState())
    val checkerState: StateFlow<CheckerState> = _checkerState.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private fun nowTs(): String = timeFormat.format(Date())

    private fun addBotLog(level: LogLevel, message: String) {
        val entry = LogEntry(timestamp = nowTs(), level = level, message = message)
        _botState.update { state ->
            val updated = (state.logs + entry).takeLast(120)
            state.copy(logs = updated)
        }
    }

    fun clearBotLogs() {
        _botState.update { it.copy(logs = emptyList()) }
    }

    fun startBot(config: AppConfig) {
        if (botJob?.isActive == true) return

        if (telegram.authState.value !is TelegramAuthState.Ready) {
            addBotLog(LogLevel.ERR, "Telegram session not connected. Connect in Telegram tab first.")
            return
        }

        botJob = scope.launch {
            _botState.update {
                it.copy(
                    isRunning = true,
                    currentAction = "Starting...",
                    currentTask = "—",
                    startTimeMs = System.currentTimeMillis(),
                    cooldownRemainingSec = 0
                )
            }

            try {
                val backupName = vault.backupQueue()
                if (backupName != null) {
                    addBotLog(LogLevel.INFO, "Queue backup saved: $backupName")
                }

                val preset = config.activePreset
                addBotLog(
                    LogLevel.INFO,
                    "Engine active • Bot: ${config.targetBotUsername} • Preset: ${preset.label}"
                )

                val chatRes = telegram.resolveBotChatId(config.targetBotUsername)
                val chatId = chatRes.getOrElse { err ->
                    addBotLog(LogLevel.ERR, "Bot not found (${config.targetBotUsername}): ${err.message}")
                    _botState.update { it.copy(isRunning = false, currentAction = "Idle") }
                    return@launch
                }

                addBotLog(LogLevel.OK, "Resolved ${config.targetBotUsername} (ID: $chatId)")

                while (isActive) {
                    val stateSnap = _botState.value
                    if (stateSnap.okCount >= config.batchLimit) {
                        val cooldownSec = config.batchCooldownMinutes * 60
                        addBotLog(
                            LogLevel.WARN,
                            "${config.batchLimit} tasks done. Cooldown ${config.batchCooldownMinutes}m..."
                        )
                        _botState.update {
                            it.copy(
                                currentAction = "Cooldown (${config.batchLimit} Tasks)",
                                cooldownRemainingSec = cooldownSec
                            )
                        }
                        runCountdown(cooldownSec)
                        _botState.update { it.copy(okCount = 0, cooldownRemainingSec = 0) }
                        addBotLog(LogLevel.OK, "Cooldown complete. Resuming tasks!")
                    }

                    var cookies = vault.getQueueCookies()
                    if (cookies.isEmpty()) {
                        val promoted = vault.promoteLiveToQueue()
                        if (promoted > 0) {
                            addBotLog(LogLevel.INFO, "Loaded $promoted live cookies into queue.")
                            cookies = vault.getQueueCookies()
                        }
                    }
                    if (cookies.isEmpty()) {
                        addBotLog(LogLevel.WARN, "No cookies in queue. Waiting 30s...")
                        _botState.update { it.copy(currentAction = "Waiting for Cookies") }
                        delay(30_000L)
                        continue
                    }

                    val taskResult = getNewTaskFromBot(chatId, config)
                    if (taskResult == null) {
                        delay(3_000L)
                        continue
                    }

                    var taskSuccess = false
                    for (cookieEntry in cookies) {
                        if (!isActive) break
                        val cookieLine = cookieEntry.rawCookie
                        addBotLog(LogLevel.INFO, "Trying cookie (${cookieEntry.userId}) for @${taskResult.username}...")
                        _botState.update { it.copy(currentAction = "Processing") }

                        val sid = InstagramApiClient.extractSessionId(cookieLine)
                        if (!InstagramApiClient.validateSessionId(sid)) {
                            addBotLog(LogLevel.ERR, "Invalid sessionid format → dead")
                            vault.moveCookie(cookieLine, CookieBucket.QUEUE, CookieBucket.DEAD)
                            _botState.update { it.copy(failCount = it.failCount + 1) }
                            continue
                        }

                        when (val info = InstagramApiClient.getInfo(sid, cookieLine)) {
                            is IgInfoResult.Failure -> {
                                addBotLog(
                                    LogLevel.ERR,
                                    "Login failed → login_failed (${info.message.take(28)})"
                                )
                                vault.moveCookie(
                                    cookieLine,
                                    CookieBucket.QUEUE,
                                    CookieBucket.LOGIN_FAILED,
                                    note = info.message
                                )
                                _botState.update { it.copy(loginFailCount = it.loginFailCount + 1) }
                                continue
                            }

                            is IgInfoResult.Success -> {
                                addBotLog(LogLevel.OK, "Logged in: @${info.username}")
                                _botState.update { it.copy(currentAction = "Changing Profile...") }

                                val editRes = InstagramApiClient.changeProfile(
                                    sessionId = sid,
                                    info = info,
                                    newUsername = taskResult.username,
                                    newFirstName = taskResult.firstName,
                                    fullCookie = cookieLine
                                )

                                when (editRes) {
                                    is IgEditResult.Failure -> {
                                        val err = editRes.message.lowercase()
                                        when {
                                            "username isn't available" in err -> {
                                                addBotLog(LogLevel.WARN, "Username taken! Requesting next task...")
                                                break
                                            }
                                            "14 days" in err -> {
                                                addBotLog(LogLevel.WARN, "14-day name limit reached → used")
                                                vault.moveCookie(
                                                    cookieLine,
                                                    CookieBucket.QUEUE,
                                                    CookieBucket.USED,
                                                    username = info.username,
                                                    note = "14d limit"
                                                )
                                                _botState.update { it.copy(failCount = it.failCount + 1) }
                                                continue
                                            }
                                            else -> {
                                                addBotLog(LogLevel.ERR, "Edit failed: ${err.take(40)}")
                                                vault.moveCookie(
                                                    cookieLine,
                                                    CookieBucket.QUEUE,
                                                    CookieBucket.DEAD,
                                                    username = info.username,
                                                    note = editRes.message
                                                )
                                                _botState.update { it.copy(failCount = it.failCount + 1) }
                                                continue
                                            }
                                        }
                                    }

                                    is IgEditResult.Success -> {
                                        addBotLog(LogLevel.OK, "Profile changed → @${taskResult.username}")
                                        _botState.update { it.copy(currentAction = "Submitting...") }
                                        submitTaskToBot(chatId, cookieLine, config)
                                        vault.moveCookie(
                                            cookieLine,
                                            CookieBucket.QUEUE,
                                            CookieBucket.USED,
                                            username = taskResult.username,
                                            note = "Registered"
                                        )
                                        _botState.update {
                                            it.copy(
                                                okCount = it.okCount + 1,
                                                currentAction = "Idle"
                                            )
                                        }
                                        taskSuccess = true
                                        break
                                    }
                                }
                            }
                        }
                    }

                    if (!taskSuccess && isActive) {
                        addBotLog(LogLevel.ERR, "No cookie succeeded for task. Retrying in 5s...")
                        delay(5_000L)
                    }
                }
            } catch (_: CancellationException) {
                addBotLog(LogLevel.WARN, "Bot engine stopped by user.")
            } catch (e: Exception) {
                addBotLog(LogLevel.ERR, "Fatal error: ${e.message}")
            } finally {
                _botState.update {
                    it.copy(
                        isRunning = false,
                        currentAction = "Idle",
                        cooldownRemainingSec = 0
                    )
                }
            }
        }
    }

    fun stopBot() {
        botJob?.cancel()
        botJob = null
        _botState.update {
            it.copy(isRunning = false, currentAction = "Idle", cooldownRemainingSec = 0)
        }
    }

    private suspend fun runCountdown(totalSeconds: Int) {
        for (sec in totalSeconds downTo 1) {
            _botState.update { it.copy(cooldownRemainingSec = sec) }
            if (sec % 60 == 0) {
                addBotLog(LogLevel.INFO, "Cooldown... ${sec / 60}m remaining")
            }
            delay(1_000L)
        }
    }

    private suspend fun safeSend(chatId: Long, text: String) {
        val res = telegram.sendTextMessage(chatId, text)
        val err = res.exceptionOrNull()
        if (err is TelegramRpcException && err.code == 429) {
            val waitSec = Regex("(\\d+)").find(err.message)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 15
            addBotLog(LogLevel.WARN, "FloodWait! Sleeping ${waitSec}s")
            delay(waitSec * 1000L)
            telegram.sendTextMessage(chatId, text)
        }
        delay(2_000L)
    }

    private suspend fun getNewTaskFromBot(chatId: Long, config: AppConfig): BotTaskPayload? {
        val preset = config.activePreset
        _botState.update { it.copy(currentAction = "Searching Task...") }
        addBotLog(LogLevel.INFO, "Navigating ${config.targetBotUsername} (${preset.label})...")

        safeSend(chatId, config.startCommand)
        delay(1_000L)
        safeSend(chatId, config.tasksMenuButton)

        if (preset.categoryButton.isNotBlank()) {
            if (!telegram.clickButtonMatching(chatId, preset.categoryButton)) {
                safeSend(chatId, preset.categoryButton)
            } else {
                delay(2_000L)
            }
        }

        if (preset.taskButton.isNotBlank() &&
            !preset.taskButton.equals(preset.categoryButton, ignoreCase = true)
        ) {
            if (!telegram.clickButtonMatching(chatId, preset.taskButton)) {
                safeSend(chatId, preset.taskButton)
            } else {
                delay(2_500L)
            }
        }

        val availMsg = telegram.waitForBotMessage(
            chatId = chatId,
            keywords = listOf("Available this hour"),
            tries = 10,
            delayMs = 1_500L
        ) ?: return null

        val avail = Regex("Available this hour:\\s*(\\d+)", RegexOption.IGNORE_CASE)
            .find(availMsg)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
        addBotLog(LogLevel.INFO, "Available this hour: $avail")

        if (avail == 0) {
            val waitMin = config.hourlyZeroCooldownMinutes
            addBotLog(LogLevel.WARN, "Hourly limit reached. Sleeping ${waitMin}m...")
            _botState.update { it.copy(currentAction = "Limit Reached") }
            runCountdown(waitMin * 60)
            return null
        }

        _botState.update { it.copy(currentAction = "Requesting Start...") }
        if (!telegram.clickButtonMatching(chatId, config.startTaskButton)) {
            safeSend(chatId, config.startTaskButton)
            telegram.clickButtonMatching(chatId, config.startTaskButton)
        }

        _botState.update { it.copy(currentAction = "Fetching Task...") }
        val taskMsg = telegram.waitForBotMessage(
            chatId = chatId,
            keywords = listOf("First name", "ogin", "Login"),
            tries = 15,
            delayMs = 1_500L
        ) ?: return null

        val fnMatch = Regex("First\\s*name\\s*:?\\s*(.+)", RegexOption.IGNORE_CASE).find(taskMsg)
        val lgMatch = Regex("(?:Login|ogin|Username)\\s*:?\\s*([A-Za-z0-9._]+)", RegexOption.IGNORE_CASE)
            .find(taskMsg)

        if (fnMatch == null || lgMatch == null) {
            addBotLog(LogLevel.WARN, "Could not parse task fields from bot reply.")
            return null
        }

        var firstName = fnMatch.groupValues[1].lineSequence().first().trim()
        firstName = firstName.split(Regex("\\s*(?:Login|ogin)", RegexOption.IGNORE_CASE))
            .first().trim()
        val loginUsername = lgMatch.groupValues[1].trim()

        if (firstName.length > 30 || loginUsername.length > 30) {
            addBotLog(LogLevel.WARN, "Invalid task (>30 chars)")
            return null
        }

        addBotLog(LogLevel.OK, "Task received: $firstName | @$loginUsername")
        _botState.update { it.copy(currentTask = "@$loginUsername") }
        return BotTaskPayload(firstName = firstName, username = loginUsername)
    }

    private suspend fun submitTaskToBot(chatId: Long, cookieOnly: String, config: AppConfig) {
        val preset = config.activePreset
        val faMsg = telegram.waitForBotMessage(
            chatId = chatId,
            keywords = listOf("2FA key", "2fa", "FA key"),
            tries = 3,
            delayMs = 1_000L
        )
        if ((faMsg != null || preset.requiresTwoFa) && config.taskTwoFaKey.isNotBlank()) {
            addBotLog(LogLevel.INFO, "Sending Task 2FA Key...")
            safeSend(chatId, config.taskTwoFaKey)
            delay(1_000L)
        }

        safeSend(chatId, cookieOnly)
        delay(1_000L)

        if (!telegram.clickButtonMatching(chatId, config.confirmRegisteredButton)) {
            safeSend(chatId, config.confirmRegisteredButton)
            telegram.clickButtonMatching(chatId, config.confirmRegisteredButton)
        }
        addBotLog(LogLevel.OK, "Task registered on ${config.targetBotUsername}!")
    }

    // ═══════════════════════════════════════════════════════════════════
    //  LIVE COOKIE CHECKER
    // ═══════════════════════════════════════════════════════════════════
    fun startLiveCheck(config: AppConfig) {
        if (checkerJob?.isActive == true) return
        val queue = vault.getQueueCookies()
        if (queue.isEmpty()) {
            _checkerState.value = CheckerState(
                isChecking = false,
                results = listOf(
                    LogEntry(timestamp = nowTs(), level = LogLevel.WARN, message = "Queue is empty.")
                )
            )
            return
        }

        checkerJob = scope.launch {
            _checkerState.value = CheckerState(
                isChecking = true,
                total = queue.size,
                checked = 0,
                liveCount = 0,
                deadCount = 0,
                errorCount = 0,
                results = emptyList()
            )

            for (entry in queue) {
                if (!isActive) break
                val sid = InstagramApiClient.extractSessionId(entry.rawCookie)
                if (sid.length < 10 || !InstagramApiClient.validateSessionId(sid)) {
                    vault.moveCookie(entry.rawCookie, CookieBucket.QUEUE, CookieBucket.DEAD, note = "Invalid format")
                    appendCheckResult(LogLevel.ERR, "DEAD • Invalid format (${entry.userId})", isDead = true)
                } else {
                    when (val res = InstagramApiClient.getInfo(sid, entry.rawCookie)) {
                        is IgInfoResult.Success -> {
                            vault.recordLiveCookie(
                                rawCookie = entry.rawCookie,
                                username = res.username
                            )
                            appendCheckResult(LogLevel.OK, "LIVE • @${res.username}", isLive = true)
                        }

                        is IgInfoResult.Failure -> {
                            if (res.isNetworkError) {
                                appendCheckResult(LogLevel.WARN, "ERR • ${res.message} (${entry.userId})", isErr = true)
                            } else {
                                vault.moveCookie(
                                    entry.rawCookie,
                                    CookieBucket.QUEUE,
                                    CookieBucket.DEAD,
                                    note = res.message
                                )
                                appendCheckResult(LogLevel.ERR, "DEAD • ${res.message} (${entry.userId})", isDead = true)
                            }
                        }
                    }
                }
                delay(config.checkerDelayMs)
            }

            _checkerState.update { it.copy(isChecking = false) }
        }
    }

    fun stopLiveCheck() {
        checkerJob?.cancel()
        checkerJob = null
        _checkerState.update { it.copy(isChecking = false) }
    }

    private fun appendCheckResult(
        level: LogLevel,
        message: String,
        isLive: Boolean = false,
        isDead: Boolean = false,
        isErr: Boolean = false
    ) {
        val log = LogEntry(timestamp = nowTs(), level = level, message = message)
        _checkerState.update { s ->
            s.copy(
                checked = s.checked + 1,
                liveCount = s.liveCount + if (isLive) 1 else 0,
                deadCount = s.deadCount + if (isDead) 1 else 0,
                errorCount = s.errorCount + if (isErr) 1 else 0,
                results = (s.results + log).takeLast(150)
            )
        }
    }
}
