package com.example.engine

import android.content.Context
import com.example.core.crypto.RuntimeLeaseVault
import com.example.data.CookieVaultRepository
import com.example.model.AppConfig
import com.example.model.BotEngineState
import com.example.model.CheckerState
import com.example.model.CookieBucket
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.model.ProfileChangerState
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
    private val appContext: Context,
    private val telegram: TelegramClientManager,
    private val vault: CookieVaultRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var botJob: Job? = null
    private var checkerJob: Job? = null
    private var profileJob: Job? = null

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _botState = MutableStateFlow(
        BotEngineState(
            logs = listOf(
                LogEntry(
                    timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
                    level = LogLevel.INFO,
                    message = "Bot configuration saved • Nexus Engine ready"
                )
            )
        )
    )
    val botState: StateFlow<BotEngineState> = _botState.asStateFlow()

    private val _checkerState = MutableStateFlow(
        CheckerState(
            results = listOf(
                LogEntry(
                    timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
                    level = LogLevel.INFO,
                    message = "Live Checker ready • Tap Run to verify Queue"
                )
            )
        )
    )
    val checkerState: StateFlow<CheckerState> = _checkerState.asStateFlow()

    private val _profileChangerState = MutableStateFlow(
        ProfileChangerState(
            logs = listOf(
                LogEntry(
                    timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
                    level = LogLevel.INFO,
                    message = "Enter First Name & Username above • No Bot Push"
                )
            )
        )
    )
    val profileChangerState: StateFlow<ProfileChangerState> = _profileChangerState.asStateFlow()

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

    fun startBot(config: AppConfig): Boolean {
        if (botJob?.isActive == true) return true
        if (!RuntimeLeaseVault.verifyLease(appContext)) {
            addBotLog(LogLevel.ERR, "Access session expired or invalid.")
            return false
        }

        if (telegram.authState.value !is TelegramAuthState.Ready) {
            addBotLog(LogLevel.ERR, "Telegram session not connected. Connect in Telegram tab first.")
            return false
        }

        _botState.update {
            it.copy(
                isRunning = true,
                currentAction = "Starting...",
                currentTask = "—",
                startTimeMs = System.currentTimeMillis(),
                cooldownRemainingSec = 0
            )
        }

        botJob = scope.launch {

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
                    if (!RuntimeLeaseVault.verifyLease(appContext)) {
                        addBotLog(LogLevel.ERR, "Session verification revoked. Engine halted.")
                        break
                    }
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

                                val targetFirstName = taskResult.firstName.ifBlank { info.firstName }
                                val editRes = InstagramApiClient.changeProfile(
                                    sessionId = sid,
                                    info = info,
                                    newUsername = taskResult.username,
                                    newFirstName = targetFirstName,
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
        return true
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
        addBotLog(LogLevel.INFO, "Starting ${config.targetBotUsername} (${preset.label})...")

        // Step 1: Send /start and wait for bot's NEW welcome/menu message
        var anchorId = telegram.getLatestIncomingMessageId(chatId)
        safeSend(chatId, config.startCommand)
        val welcomeMsgs = telegram.waitForNewBotMessages(
            chatId = chatId,
            afterMessageId = anchorId,
            tries = 10,
            delayMs = 1_000L
        )
        if (welcomeMsgs.isEmpty()) {
            addBotLog(LogLevel.WARN, "No response to ${config.startCommand}")
            return null
        }
        anchorId = welcomeMsgs.maxOf { it.id }

        // Step 2: Click Tasks menu button on the active keyboard (matches 🎯 Tasks, 📋 Tasks, or custom)
        val tasksClicked = telegram.clickButtonMatching(chatId, config.tasksMenuButton) ||
            telegram.clickButtonMatching(chatId, "Tasks")
        if (!tasksClicked) {
            addBotLog(LogLevel.WARN, "Tasks button not found on keyboard; sending ${config.tasksMenuButton}")
            safeSend(chatId, config.tasksMenuButton)
        }

        val taskListMsgs = telegram.waitForNewBotMessages(
            chatId = chatId,
            afterMessageId = anchorId,
            tries = 10,
            delayMs = 1_000L
        )
        if (taskListMsgs.isEmpty()) {
            addBotLog(LogLevel.WARN, "Bot did not reply with task menu.")
            return null
        }
        anchorId = taskListMsgs.maxOf { it.id }

        // Step 3: Optional category button (e.g. "🍪 ($0.0350)" in Taksly Bot; skipped in TaskCool Bot)
        val catBtn = preset.categoryButton.trim()
        if (catBtn.isNotEmpty() && !catBtn.equals(preset.taskButton.trim(), ignoreCase = true)) {
            if (telegram.hasButtonMatching(chatId, catBtn)) {
                telegram.clickButtonMatching(chatId, catBtn)
                val subMsgs = telegram.waitForNewBotMessages(
                    chatId = chatId,
                    afterMessageId = anchorId,
                    tries = 10,
                    delayMs = 1_000L
                )
                if (subMsgs.isNotEmpty()) {
                    anchorId = subMsgs.maxOf { it.id }
                }
            } else if (!telegram.hasButtonMatching(chatId, preset.taskButton)) {
                addBotLog(LogLevel.ERR, "Category button '$catBtn' not found on bot menu!")
                return null
            }
        }

        // Step 4: Click the target task/rate button (e.g. "Create Inst (No 2FA) ($0.038)" or "🍪 Create Inst ($0.0300)")
        val taskBtn = preset.taskButton.trim()
        if (taskBtn.isNotEmpty()) {
            val clickedTask = telegram.clickButtonMatching(chatId, taskBtn)
            if (!clickedTask) {
                addBotLog(LogLevel.ERR, "Task button '$taskBtn' not found on bot menu!")
                return null
            }
        }

        // Step 5: Wait for task overview (TaskCool, Taksly, and Inbox Deal including Bengali limit)
        val infoMsgs = telegram.waitForNewBotMessages(
            chatId = chatId,
            afterMessageId = anchorId,
            keywords = listOf(
                "Available this hour",
                "Slots left",
                "Review time",
                "বাকি লিমিট",
                "জমা দিতে চান",
                "Single account",
                "Instagram Cookies",
                "Start"
            ),
            tries = 12,
            delayMs = 1_000L
        )
        if (infoMsgs.isEmpty()) {
            addBotLog(LogLevel.WARN, "Timed out waiting for task overview.")
            return null
        }
        anchorId = infoMsgs.maxOf { it.id }

        val overviewText = normalizeDigits(
            infoMsgs.joinToString("\n") { telegram.extractMessageText(it) }
                .replace("`", "")
                .replace("'", "")
                .replace("\"", "")
        )

        val avail = parseRemainingSlots(overviewText)

        if (avail >= 0) {
            addBotLog(LogLevel.INFO, "Available slots: $avail")
            if (avail == 0) {
                val waitMin = config.hourlyZeroCooldownMinutes
                addBotLog(LogLevel.WARN, "Limit reached (0 slots). Sleeping ${waitMin}m...")
                _botState.update { it.copy(currentAction = "Limit Reached") }
                runCountdown(waitMin * 60)
                return null
            }
        }

        // Step 6: Click Start / Single account button
        _botState.update { it.copy(currentAction = "Requesting Start...") }
        val startClicked = telegram.clickButtonMatching(chatId, config.startTaskButton) ||
            telegram.clickButtonMatching(chatId, "Single account") ||
            telegram.clickButtonMatching(chatId, "Start task") ||
            telegram.clickButtonMatching(chatId, "Start")
        if (!startClicked) {
            addBotLog(LogLevel.ERR, "Start / Single account button not found on bot keyboard!")
            return null
        }

        // Step 7: Wait for task details ("Full name"/"First name"+"Login", OR "@inboxdeal_bot" Username+Password only)
        _botState.update { it.copy(currentAction = "Fetching Task...") }
        val taskMsg = telegram.waitForBotMessage(
            chatId = chatId,
            keywords = listOf("Full name", "First name", "Username", "Login", "ogin", "Submit Cookies"),
            afterMessageId = anchorId,
            tries = 15,
            delayMs = 1_200L
        ) ?: run {
            addBotLog(LogLevel.WARN, "Timed out waiting for task credentials.")
            return null
        }

        val parsedPayload = parseTaskPayload(taskMsg)
        if (parsedPayload == null) {
            addBotLog(LogLevel.WARN, "Could not parse valid Login or Username from bot reply.")
            return null
        }

        val displayLabel = if (parsedPayload.firstName.isNotBlank()) {
            "${parsedPayload.firstName} | @${parsedPayload.username}"
        } else {
            "@${parsedPayload.username}"
        }
        addBotLog(LogLevel.OK, "Task received: $displayLabel")
        _botState.update { it.copy(currentTask = "@${parsedPayload.username}") }
        return parsedPayload
    }

    private suspend fun submitTaskToBot(chatId: Long, cookieOnly: String, config: AppConfig) {
        val preset = config.activePreset
        var latestMsgId = telegram.getLatestIncomingMessageId(chatId)

        // Wait briefly in case "Please send the account" / 2FA prompt arrived right after credentials
        val promptMsgs = telegram.waitForNewBotMessages(
            chatId = chatId,
            afterMessageId = latestMsgId,
            tries = 2,
            delayMs = 700L
        )
        if (promptMsgs.isNotEmpty()) {
            latestMsgId = promptMsgs.maxOf { it.id }
        }
        val promptText = promptMsgs.joinToString("\n") { telegram.extractMessageText(it) }
        val asksForTwoFa = listOf("2FA key", "2fa", "FA key").any {
            promptText.contains(it, ignoreCase = true)
        }

        if ((asksForTwoFa || preset.requiresTwoFa) && config.taskTwoFaKey.isNotBlank()) {
            addBotLog(LogLevel.INFO, "Sending Task 2FA Key...")
            safeSend(chatId, config.taskTwoFaKey)
            delay(1_000L)
            latestMsgId = telegram.getLatestIncomingMessageId(chatId)
        }

        // Handle @inboxdeal_bot two-step flow: click "📤 Submit Cookies" -> wait for "Enter Cookies:"
        if (telegram.hasButtonMatching(chatId, "Submit Cookies")) {
            addBotLog(LogLevel.INFO, "Clicking 'Submit Cookies'...")
            val clickedSubmit = telegram.clickButtonMatching(chatId, "Submit Cookies")
            if (clickedSubmit) {
                val enterCookieMsgs = telegram.waitForNewBotMessages(
                    chatId = chatId,
                    afterMessageId = latestMsgId,
                    keywords = listOf("Enter Cookies", "Send Cookies", "Cookies", "জমা"),
                    tries = 10,
                    delayMs = 900L
                )
                if (enterCookieMsgs.isNotEmpty()) {
                    latestMsgId = enterCookieMsgs.maxOf { it.id }
                }
            }
        }

        val beforeCookieId = maxOf(latestMsgId, telegram.getLatestIncomingMessageId(chatId))
        safeSend(chatId, cookieOnly)

        // Wait for bot reply to cookie submission
        val replyMsgs = telegram.waitForNewBotMessages(
            chatId = chatId,
            afterMessageId = beforeCookieId,
            tries = 10,
            delayMs = 1_000L
        )
        var lastId = replyMsgs.maxOfOrNull { it.id } ?: beforeCookieId
        val replyText = replyMsgs.joinToString(" ") { telegram.extractMessageText(it) }
            .replace("\n", " ")
            .trim()
        if (replyText.isNotBlank()) {
            addBotLog(LogLevel.INFO, "Bot: ${replyText.take(65)}")
        }

        // Click Account registered button if configured or present on the bot's keyboard (e.g. Taksly Bot)
        val confirmBtn = config.confirmRegisteredButton.trim()
        if (confirmBtn.isNotEmpty() && telegram.hasButtonMatching(chatId, confirmBtn)) {
            addBotLog(LogLevel.INFO, "Clicking '$confirmBtn'...")
            val clicked = telegram.clickButtonMatching(chatId, confirmBtn)
            if (clicked) {
                val finalMsgs = telegram.waitForNewBotMessages(
                    chatId = chatId,
                    afterMessageId = lastId,
                    keywords = listOf("Your report has been", "received", "wait", "approved", "submitted"),
                    tries = 12,
                    delayMs = 1_000L
                )
                val finalText = finalMsgs.joinToString(" ") { telegram.extractMessageText(it) }
                    .replace("\n", " ")
                    .trim()
                if (finalText.isNotBlank()) {
                    addBotLog(LogLevel.OK, "Bot: ${finalText.take(65)}")
                }
            }
        }
        addBotLog(LogLevel.OK, "Task registered on ${config.targetBotUsername}!")
    }

    companion object {
        internal fun normalizeDigits(input: String): String {
            val sb = StringBuilder(input.length)
            for (ch in input) {
                when (ch) {
                    in '০'..'৯' -> sb.append(('0'.code + (ch.code - '০'.code)).toChar())
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        internal fun parseRemainingSlots(overviewText: String): Int {
            val normalized = normalizeDigits(
                overviewText
                    .replace("`", "")
                    .replace("'", "")
                    .replace("\"", "")
            )
            return Regex("(?:Available this hour|Slots left|বাকি লিমিট)\\s*:?\\s*(\\d+)", RegexOption.IGNORE_CASE)
                .find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
        }

        internal fun parseTaskPayload(taskMsg: String): BotTaskPayload? {
            val fnMatch = Regex("(?:First\\s*name|Full\\s*name)\\s*:?\\s*(.+)", RegexOption.IGNORE_CASE).find(taskMsg)
            val lgMatch = Regex("(?:Login|ogin|Username)\\s*:?\\s*([A-Za-z0-9._]+)", RegexOption.IGNORE_CASE)
                .find(taskMsg) ?: return null

            var firstName = fnMatch?.groupValues?.getOrNull(1)?.lineSequence()?.firstOrNull()?.trim().orEmpty()
            firstName = firstName.split(Regex("\\s*(?:Login|ogin|Username|Password)", RegexOption.IGNORE_CASE))
                .first().trim()
            val loginUsername = lgMatch.groupValues[1].trim()

            if (firstName.length > 30 || loginUsername.length > 30) {
                return null
            }
            return BotTaskPayload(firstName = firstName, username = loginUsername)
        }
    }

    // ═══════════════════════════════════════════════════════════════════
    //  LIVE COOKIE CHECKER
    // ═══════════════════════════════════════════════════════════════════
    fun startLiveCheck(config: AppConfig) {
        if (checkerJob?.isActive == true) return
        if (!RuntimeLeaseVault.verifyLease(appContext)) {
            _checkerState.value = CheckerState(
                isChecking = false,
                results = listOf(
                    LogEntry(timestamp = nowTs(), level = LogLevel.ERR, message = "Access session expired or invalid.")
                )
            )
            return
        }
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
                if (!isActive || !RuntimeLeaseVault.verifyLease(appContext)) break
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

    fun clearCheckerLogs() {
        _checkerState.update { it.copy(results = emptyList()) }
    }

    // ═══════════════════════════════════════════════════════════════════
    //  STANDALONE NAME & USERNAME CHANGER (NO BOT AUTO-PUSH)
    // ═══════════════════════════════════════════════════════════════════
    private fun addProfileLog(level: LogLevel, message: String) {
        val log = LogEntry(timestamp = nowTs(), level = level, message = message)
        _profileChangerState.update { s ->
            s.copy(logs = (s.logs + log).takeLast(150))
        }
    }

    fun clearProfileChangerLogs() {
        _profileChangerState.update { it.copy(logs = emptyList()) }
    }

    fun startProfileChanger(
        rawFirstNames: String,
        rawUsernames: String,
        config: AppConfig
    ) {
        if (profileJob?.isActive == true) return
        if (!RuntimeLeaseVault.verifyLease(appContext)) {
            addProfileLog(LogLevel.ERR, "Access session expired or invalid.")
            return
        }

        val firstNames = rawFirstNames.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        val usernames = rawUsernames.lineSequence()
            .map { it.trim().removePrefix("@") }
            .filter { it.isNotEmpty() }
            .toList()

        if (firstNames.isEmpty() && usernames.isEmpty()) {
            _profileChangerState.update {
                it.copy(
                    logs = (it.logs + LogEntry(
                        timestamp = nowTs(),
                        level = LogLevel.WARN,
                        message = "Enter at least a First Name or Username first."
                    )).takeLast(150)
                )
            }
            return
        }

        val initialQueue = vault.getQueueCookies()
        if (initialQueue.isEmpty()) {
            _profileChangerState.update {
                it.copy(
                    logs = (it.logs + LogEntry(
                        timestamp = nowTs(),
                        level = LogLevel.WARN,
                        message = "Queue is empty. Paste cookies in Cookies tab."
                    )).takeLast(150)
                )
            }
            return
        }

        val totalTargets = maxOf(firstNames.size, usernames.size)

        profileJob = scope.launch {
            _profileChangerState.update {
                it.copy(
                    isRunning = true,
                    currentAction = "Starting...",
                    totalTargets = totalTargets,
                    processedCount = 0,
                    updatedCount = 0,
                    skippedCount = 0,
                    failedCount = 0
                )
            }
            addProfileLog(
                LogLevel.INFO,
                "Name & Username Changer active • $totalTargets target(s) • No Bot Push"
            )

            try {
                for (i in 0 until totalTargets) {
                    if (!isActive || !RuntimeLeaseVault.verifyLease(appContext)) break

                    val desiredFirst = firstNames.getOrNull(i) ?: firstNames.lastOrNull()
                    val desiredUser = usernames.getOrNull(i) ?: usernames.lastOrNull()

                    if ((desiredFirst?.length ?: 0) > 30 || (desiredUser?.length ?: 0) > 30) {
                        addProfileLog(LogLevel.WARN, "Target #${i + 1} >30 chars — skipped")
                        _profileChangerState.update {
                            it.copy(
                                skippedCount = it.skippedCount + 1,
                                processedCount = it.processedCount + 1
                            )
                        }
                        continue
                    }

                    var cookies = vault.getQueueCookies()
                    if (cookies.isEmpty()) {
                        val promoted = vault.promoteLiveToQueue()
                        if (promoted > 0) {
                            addProfileLog(LogLevel.INFO, "Loaded $promoted live cookies into queue.")
                            cookies = vault.getQueueCookies()
                        }
                    }
                    if (cookies.isEmpty()) {
                        addProfileLog(LogLevel.WARN, "No more cookies in Queue. Stopping.")
                        break
                    }

                    var targetHandled = false
                    for (cookieEntry in cookies) {
                        if (!isActive) break
                        val cookieLine = cookieEntry.rawCookie
                        val sid = InstagramApiClient.extractSessionId(cookieLine)
                        if (sid.length < 10 || !InstagramApiClient.validateSessionId(sid)) {
                            addProfileLog(LogLevel.ERR, "Invalid sessionid (${cookieEntry.userId}) → Dead")
                            vault.moveCookie(cookieLine, CookieBucket.QUEUE, CookieBucket.DEAD, note = "Invalid format")
                            _profileChangerState.update { it.copy(failedCount = it.failedCount + 1) }
                            continue
                        }

                        _profileChangerState.update {
                            it.copy(currentAction = "Checking ${cookieEntry.userId}...")
                        }

                        when (val info = InstagramApiClient.getInfo(sid, cookieLine)) {
                            is IgInfoResult.Failure -> {
                                if (info.isNetworkError) {
                                    addProfileLog(LogLevel.WARN, "Network err (${cookieEntry.userId}): ${info.message.take(28)}")
                                    continue
                                } else {
                                    addProfileLog(LogLevel.ERR, "Login failed (${cookieEntry.userId}) → Login✘")
                                    vault.moveCookie(
                                        cookieLine,
                                        CookieBucket.QUEUE,
                                        CookieBucket.LOGIN_FAILED,
                                        note = info.message
                                    )
                                    _profileChangerState.update { it.copy(failedCount = it.failedCount + 1) }
                                    continue
                                }
                            }

                            is IgInfoResult.Success -> {
                                val finalFirst = desiredFirst ?: info.firstName
                                val finalUser = desiredUser ?: info.username

                                _profileChangerState.update {
                                    it.copy(currentAction = "Updating @${info.username}...")
                                }
                                addProfileLog(
                                    LogLevel.INFO,
                                    "@${info.username} → $finalFirst (@$finalUser)"
                                )

                                when (
                                    val editRes = InstagramApiClient.changeProfile(
                                        sessionId = sid,
                                        info = info,
                                        newUsername = finalUser,
                                        newFirstName = finalFirst,
                                        fullCookie = cookieLine
                                    )
                                ) {
                                    is IgEditResult.Success -> {
                                        addProfileLog(
                                            LogLevel.OK,
                                            "Updated ✔ $finalFirst (@$finalUser)"
                                        )
                                        vault.moveCookie(
                                            rawCookie = cookieLine,
                                            fromBucket = CookieBucket.QUEUE,
                                            toBucket = CookieBucket.USED,
                                            username = finalUser,
                                            note = "Name/User Changed"
                                        )
                                        _profileChangerState.update {
                                            it.copy(
                                                updatedCount = it.updatedCount + 1,
                                                processedCount = it.processedCount + 1
                                            )
                                        }
                                        targetHandled = true
                                    }

                                    is IgEditResult.Failure -> {
                                        val err = editRes.message.lowercase()
                                        when {
                                            "username isn't available" in err -> {
                                                addProfileLog(
                                                    LogLevel.WARN,
                                                    "@$finalUser unavailable — skipping target"
                                                )
                                                _profileChangerState.update {
                                                    it.copy(
                                                        skippedCount = it.skippedCount + 1,
                                                        processedCount = it.processedCount + 1
                                                    )
                                                }
                                                targetHandled = true
                                            }

                                            "14 days" in err -> {
                                                addProfileLog(
                                                    LogLevel.WARN,
                                                    "@${info.username}: 14d limit → Used"
                                                )
                                                vault.moveCookie(
                                                    cookieLine,
                                                    CookieBucket.QUEUE,
                                                    CookieBucket.USED,
                                                    username = info.username,
                                                    note = "14d limit"
                                                )
                                                _profileChangerState.update {
                                                    it.copy(failedCount = it.failedCount + 1)
                                                }
                                            }

                                            else -> {
                                                addProfileLog(
                                                    LogLevel.ERR,
                                                    "Edit failed (@${info.username}): ${err.take(36)}"
                                                )
                                                vault.moveCookie(
                                                    cookieLine,
                                                    CookieBucket.QUEUE,
                                                    CookieBucket.DEAD,
                                                    username = info.username,
                                                    note = editRes.message
                                                )
                                                _profileChangerState.update {
                                                    it.copy(failedCount = it.failedCount + 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (targetHandled) break
                    }

                    if (!targetHandled && isActive) {
                        addProfileLog(LogLevel.ERR, "No working cookie left for target #${i + 1}")
                        _profileChangerState.update {
                            it.copy(processedCount = it.processedCount + 1)
                        }
                    }

                    if (i < totalTargets - 1 && isActive) {
                        delay(config.checkerDelayMs.coerceAtLeast(800L))
                    }
                }

                val doneSnap = _profileChangerState.value
                addProfileLog(
                    LogLevel.OK,
                    "Finished • Updated: ${doneSnap.updatedCount}/$totalTargets (No Bot Push)"
                )
            } catch (_: CancellationException) {
                addProfileLog(LogLevel.WARN, "Profile changer stopped by user.")
            } catch (e: Exception) {
                addProfileLog(LogLevel.ERR, "Error: ${e.message}")
            } finally {
                _profileChangerState.update {
                    it.copy(isRunning = false, currentAction = "Idle")
                }
            }
        }
    }

    fun stopProfileChanger() {
        profileJob?.cancel()
        profileJob = null
        _profileChangerState.update {
            it.copy(isRunning = false, currentAction = "Idle")
        }
    }
}
