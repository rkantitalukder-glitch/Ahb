package com.example.telegram

import android.content.Context
import android.os.Build
import com.example.model.TelegramAuthState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File

class TelegramClientManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionsRootDir = File(context.filesDir, "tdlib_sessions").apply { mkdirs() }

    private data class ConnectParams(
        val apiId: Int,
        val apiHash: String,
        val phone: String,
        val password: String,
        val sessionName: String
    )

    private var client: Client? = null
    private var currentApiId: Int = 0
    private var currentApiHash: String = ""
    private var pendingPhone: String = ""
    private var pendingPassword: String = ""
    private var currentSessionName: String = "default_session"
    private var pendingSwitch: ConnectParams? = null

    private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Disconnected)
    val authState: StateFlow<TelegramAuthState> = _authState.asStateFlow()

    private val _savedSessions = MutableStateFlow<List<String>>(emptyList())
    val savedSessions: StateFlow<List<String>> = _savedSessions.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<TdApi.Message>(extraBufferCapacity = 64)
    val incomingMessages = _incomingMessages.asSharedFlow()

    init {
        refreshSavedSessions()
    }

    fun sanitizeSessionName(raw: String): String {
        return raw.trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifEmpty { "default_session" }
    }

    fun hasLocalSession(sessionName: String): Boolean {
        val safe = sanitizeSessionName(sessionName)
        val dir = File(sessionsRootDir, safe)
        return dir.exists() && File(dir, "td.binlog").exists()
    }

    fun refreshSavedSessions() {
        val list = sessionsRootDir.listFiles()
            ?.filter { it.isDirectory && File(it, "td.binlog").exists() }
            ?.map { it.name }
            ?.sorted()
            .orEmpty()
        _savedSessions.value = list
    }

    fun deleteSavedSession(sessionName: String) {
        val safe = sanitizeSessionName(sessionName)
        if (client != null && currentSessionName == safe) {
            logout()
        }
        File(sessionsRootDir, safe).deleteRecursively()
        refreshSavedSessions()
    }

    @Synchronized
    fun connect(
        apiId: Int,
        apiHash: String,
        phoneNumber: String,
        cloudPassword: String = "",
        sessionName: String = "default_session"
    ) {
        if (apiId <= 0 || apiHash.isBlank()) {
            _authState.value = TelegramAuthState.Error("Valid API ID and API Hash are required.")
            return
        }

        val safeSession = sanitizeSessionName(sessionName)

        if (client != null) {
            val isSameSession = currentSessionName == safeSession && currentApiId == apiId
            if (isSameSession) {
                pendingPhone = phoneNumber.trim()
                pendingPassword = cloudPassword
                val current = _authState.value
                if (current is TelegramAuthState.Ready) return
                if (current is TelegramAuthState.WaitPhoneNumber && pendingPhone.isNotBlank()) {
                    submitPhoneNumber(pendingPhone)
                    return
                }
                if (current is TelegramAuthState.WaitPassword && pendingPassword.isNotBlank()) {
                    submitPassword(pendingPassword)
                    return
                }
                return
            } else {
                // Switching to a different SESSION_NAME -> close current client and re-open cleanly
                pendingSwitch = ConnectParams(apiId, apiHash.trim(), phoneNumber.trim(), cloudPassword, safeSession)
                _authState.value = TelegramAuthState.Initializing
                client?.send(TdApi.Close(), null)
                return
            }
        }

        currentApiId = apiId
        currentApiHash = apiHash.trim()
        pendingPhone = phoneNumber.trim()
        pendingPassword = cloudPassword
        currentSessionName = safeSession
        pendingSwitch = null

        _authState.value = TelegramAuthState.Initializing

        try {
            client = Client.create(
                { obj -> handleUpdate(obj) },
                { e ->
                    _authState.value = TelegramAuthState.Error(e?.message ?: "TDLib update error")
                },
                { e ->
                    _authState.value = TelegramAuthState.Error(e?.message ?: "TDLib runtime error")
                }
            )
            client?.send(TdApi.SetLogVerbosityLevel(1), null)
        } catch (t: Throwable) {
            client = null
            _authState.value = TelegramAuthState.Error(
                t.message ?: "Failed to initialize TDLib native engine"
            )
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> handleAuthUpdate(obj.authorizationState)
            is TdApi.UpdateNewMessage -> {
                scope.launch {
                    _incomingMessages.emit(obj.message)
                }
            }
        }
    }

    private fun handleAuthUpdate(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                val tdDir = File(sessionsRootDir, currentSessionName).apply { mkdirs() }
                val filesDir = File(tdDir, "files").apply { mkdirs() }
                val params = TdApi.SetTdlibParameters().apply {
                    useTestDc = false
                    databaseDirectory = tdDir.absolutePath
                    filesDirectory = filesDir.absolutePath
                    databaseEncryptionKey = ByteArray(0)
                    useFileDatabase = true
                    useChatInfoDatabase = true
                    useMessageDatabase = true
                    useSecretChats = false
                    apiId = currentApiId
                    apiHash = currentApiHash
                    systemLanguageCode = "en"
                    deviceModel = Build.MODEL ?: "Android"
                    systemVersion = Build.VERSION.RELEASE ?: "14"
                    applicationVersion = "3.1"
                }
                client?.send(params) { res ->
                    if (res is TdApi.Error) {
                        _authState.value = TelegramAuthState.Error("TDLib params error: ${res.message}")
                    }
                }
            }

            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _authState.value = TelegramAuthState.WaitPhoneNumber
                if (pendingPhone.isNotBlank()) {
                    submitPhoneNumber(pendingPhone)
                }
            }

            is TdApi.AuthorizationStateWaitCode -> {
                _authState.value = TelegramAuthState.WaitCode(pendingPhone)
            }

            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TelegramAuthState.WaitPassword(state.passwordHint ?: "")
                if (pendingPassword.isNotBlank()) {
                    submitPassword(pendingPassword)
                }
            }

            is TdApi.AuthorizationStateReady -> {
                refreshSavedSessions()
                fetchCurrentUser()
            }

            is TdApi.AuthorizationStateClosing -> {
                _authState.value = TelegramAuthState.Initializing
            }

            is TdApi.AuthorizationStateClosed -> {
                client = null
                refreshSavedSessions()
                val next = pendingSwitch
                if (next != null) {
                    pendingSwitch = null
                    connect(next.apiId, next.apiHash, next.phone, next.password, next.sessionName)
                } else {
                    _authState.value = TelegramAuthState.Disconnected
                }
            }
        }
    }

    fun submitPhoneNumber(phone: String) {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return
        pendingPhone = cleaned
        val req = TdApi.SetAuthenticationPhoneNumber().apply {
            phoneNumber = cleaned
        }
        client?.send(req) { res ->
            if (res is TdApi.Error) {
                _authState.value = TelegramAuthState.Error("Phone error: ${res.message}")
            }
        }
    }

    fun submitVerificationCode(code: String) {
        val cleaned = code.trim()
        if (cleaned.isEmpty()) return
        val req = TdApi.CheckAuthenticationCode().apply {
            this.code = cleaned
        }
        client?.send(req) { res ->
            if (res is TdApi.Error) {
                _authState.value = TelegramAuthState.Error("Code error: ${res.message}")
            }
        }
    }

    fun submitPassword(password: String) {
        if (password.isEmpty()) return
        pendingPassword = password
        val req = TdApi.CheckAuthenticationPassword().apply {
            this.password = password
        }
        client?.send(req) { res ->
            if (res is TdApi.Error) {
                _authState.value = TelegramAuthState.Error("2FA Password error: ${res.message}")
            }
        }
    }

    fun logout() {
        val activeSession = currentSessionName
        client?.send(TdApi.LogOut()) {
            File(sessionsRootDir, activeSession).deleteRecursively()
            refreshSavedSessions()
            _authState.value = TelegramAuthState.Disconnected
        }
    }

    fun disconnectLocal() {
        client?.send(TdApi.Close()) {
            client = null
            _authState.value = TelegramAuthState.Disconnected
        }
    }

    private fun fetchCurrentUser() {
        client?.send(TdApi.GetMe()) { res ->
            if (res is TdApi.User) {
                val fullName = listOf(res.firstName, res.lastName)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Telegram User" }
                val uname = res.usernames?.editableUsername?.takeIf { it.isNotBlank() }
                _authState.value = TelegramAuthState.Ready(
                    displayName = fullName,
                    username = uname,
                    phoneNumber = res.phoneNumber.takeIf { it.isNotBlank() }
                )
            } else {
                _authState.value = TelegramAuthState.Ready(
                    displayName = "Connected",
                    username = null,
                    phoneNumber = pendingPhone.takeIf { it.isNotBlank() }
                )
            }
        }
    }

    suspend fun <T : TdApi.Object> sendRequest(
        function: TdApi.Function<T>,
        timeoutMs: Long = 15_000L
    ): Result<T> {
        val activeClient = client
            ?: return Result.failure(IllegalStateException("Telegram client is not connected"))

        val deferred = CompletableDeferred<Result<T>>()
        activeClient.send(function) { result ->
            when (result) {
                is TdApi.Error -> {
                    deferred.complete(
                        Result.failure(TelegramRpcException(result.code, result.message))
                    )
                }
                else -> {
                    @Suppress("UNCHECKED_CAST")
                    deferred.complete(Result.success(result as T))
                }
            }
        }

        return withTimeoutOrNull(timeoutMs) { deferred.await() }
            ?: Result.failure(IllegalStateException("Telegram request timed out"))
    }

    suspend fun resolveBotChatId(botUsername: String): Result<Long> {
        val clean = botUsername.trim().removePrefix("@")
        val search = TdApi.SearchPublicChat().apply { username = clean }
        val res = sendRequest(search)
        return res.map { chat ->
            // Open chat so TDLib delivers updates promptly
            sendRequest(TdApi.OpenChat().apply { chatId = chat.id })
            chat.id
        }
    }

    suspend fun sendTextMessage(chatId: Long, text: String): Result<TdApi.Message> {
        val content = TdApi.InputMessageText().apply {
            this.text = TdApi.FormattedText().apply {
                this.text = text
            }
        }
        val req = TdApi.SendMessage().apply {
            this.chatId = chatId
            this.inputMessageContent = content
        }
        return sendRequest(req)
    }

    suspend fun getRecentMessages(chatId: Long, limit: Int = 8): List<TdApi.Message> {
        val req = TdApi.GetChatHistory().apply {
            this.chatId = chatId
            this.fromMessageId = 0L
            this.offset = 0
            this.limit = limit
            this.onlyLocal = false
        }
        val res = sendRequest(req)
        return res.getOrNull()?.messages?.toList().orEmpty()
    }

    suspend fun getLatestIncomingMessageId(chatId: Long): Long {
        val msgs = getRecentMessages(chatId, limit = 5)
        return msgs.filter { !it.isOutgoing }.maxOfOrNull { it.id } ?: 0L
    }

    private suspend fun getActiveReplyMarkupMessage(chatId: Long): TdApi.Message? {
        val chatRes = sendRequest(TdApi.GetChat().apply { this.chatId = chatId })
        val replyMsgId = chatRes.getOrNull()?.replyMarkupMessageId ?: 0L
        if (replyMsgId == 0L) return null
        return sendRequest(TdApi.GetMessage().apply {
            this.chatId = chatId
            this.messageId = replyMsgId
        }).getOrNull()
    }

    suspend fun hasButtonMatching(chatId: Long, textToMatch: String): Boolean {
        val needle = textToMatch.trim()
        if (needle.isEmpty()) return false
        val candidates = buildList {
            getActiveReplyMarkupMessage(chatId)?.let { add(it) }
            addAll(getRecentMessages(chatId, limit = 6))
        }
        for (msg in candidates) {
            when (val markup = msg.replyMarkup) {
                is TdApi.ReplyMarkupInlineKeyboard -> {
                    if (markup.rows.any { row -> row.any { it.text.contains(needle, ignoreCase = true) } }) {
                        return true
                    }
                }
                is TdApi.ReplyMarkupShowKeyboard -> {
                    if (markup.rows.any { row -> row.any { it.text.contains(needle, ignoreCase = true) } }) {
                        return true
                    }
                }
            }
        }
        return false
    }

    suspend fun clickButtonMatching(
        chatId: Long,
        textToMatch: String,
        minMessageId: Long = 0L
    ): Boolean {
        val needle = textToMatch.trim()
        if (needle.isEmpty()) return false

        val recent = getRecentMessages(chatId, limit = 8)
            .filter { !it.isOutgoing && it.id >= minMessageId }
        val activeMarkupMsg = getActiveReplyMarkupMessage(chatId)
            ?.takeIf { it.id >= minMessageId }

        val candidates = buildList {
            if (activeMarkupMsg != null) add(activeMarkupMsg)
            addAll(recent)
        }

        // Prefer exact match first, then substring match
        for (exactOnly in listOf(true, false)) {
            for (msg in candidates) {
                val markup = msg.replyMarkup ?: continue
                when (markup) {
                    is TdApi.ReplyMarkupInlineKeyboard -> {
                        for (row in markup.rows) {
                            for (btn in row) {
                                val matched = if (exactOnly) btn.text.equals(needle, ignoreCase = true)
                                else btn.text.contains(needle, ignoreCase = true)
                                if (matched) {
                                    val type = btn.type
                                    if (type is TdApi.InlineKeyboardButtonTypeCallback) {
                                        val payload = TdApi.CallbackQueryPayloadData().apply {
                                            data = type.data
                                        }
                                        val cb = TdApi.GetCallbackQueryAnswer().apply {
                                            this.chatId = chatId
                                            this.messageId = msg.id
                                            this.payload = payload
                                        }
                                        sendRequest(cb)
                                        return true
                                    }
                                }
                            }
                        }
                    }

                    is TdApi.ReplyMarkupShowKeyboard -> {
                        for (row in markup.rows) {
                            for (btn in row) {
                                val matched = if (exactOnly) btn.text.equals(needle, ignoreCase = true)
                                else btn.text.contains(needle, ignoreCase = true)
                                if (matched) {
                                    sendTextMessage(chatId, btn.text)
                                    return true
                                }
                            }
                        }
                    }
                }
            }
        }
        return false
    }

    suspend fun waitForNewBotMessages(
        chatId: Long,
        afterMessageId: Long,
        keywords: List<String> = emptyList(),
        tries: Int = 10,
        delayMs: Long = 1200L
    ): List<TdApi.Message> {
        repeat(tries) {
            val msgs = getRecentMessages(chatId, limit = 8)
                .filter { !it.isOutgoing && it.id > afterMessageId }
                .sortedBy { it.id }

            if (msgs.isNotEmpty()) {
                if (keywords.isEmpty()) return msgs
                val combined = msgs.joinToString("\n") { extractMessageText(it) }
                    .replace("`", "")
                    .replace("'", "")
                    .replace("\"", "")
                if (keywords.any { kw -> combined.contains(kw, ignoreCase = true) }) {
                    return msgs
                }
            }
            delay(delayMs)
        }
        return emptyList()
    }

    suspend fun waitForBotMessage(
        chatId: Long,
        keywords: List<String>,
        afterMessageId: Long = 0L,
        tries: Int = 8,
        delayMs: Long = 1500L
    ): String? {
        repeat(tries) {
            val msgs = getRecentMessages(chatId, limit = 6)
                .filter { !it.isOutgoing && it.id > afterMessageId }
                .sortedBy { it.id }
            val combined = msgs.joinToString("\n") { extractMessageText(it) }
                .replace("`", "")
                .replace("'", "")
                .replace("\"", "")
            if (combined.isNotBlank() && keywords.any { kw -> combined.contains(kw, ignoreCase = true) }) {
                return combined
            }
            delay(delayMs)
        }
        return null
    }

    fun extractMessageText(message: TdApi.Message): String {
        return when (val content = message.content) {
            is TdApi.MessageText -> content.text?.text.orEmpty()
            is TdApi.MessagePhoto -> content.caption?.text.orEmpty()
            is TdApi.MessageDocument -> content.caption?.text.orEmpty()
            else -> ""
        }
    }
}

class TelegramRpcException(val code: Int, override val message: String) : Exception("[$code] $message")
