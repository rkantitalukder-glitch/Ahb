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

    private var client: Client? = null
    private var currentApiId: Int = 0
    private var currentApiHash: String = ""
    private var pendingPhone: String = ""
    private var pendingPassword: String = ""

    private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Disconnected)
    val authState: StateFlow<TelegramAuthState> = _authState.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<TdApi.Message>(extraBufferCapacity = 64)
    val incomingMessages = _incomingMessages.asSharedFlow()

    @Synchronized
    fun connect(
        apiId: Int,
        apiHash: String,
        phoneNumber: String,
        cloudPassword: String = ""
    ) {
        if (apiId <= 0 || apiHash.isBlank()) {
            _authState.value = TelegramAuthState.Error("Valid API ID and API Hash are required.")
            return
        }

        currentApiId = apiId
        currentApiHash = apiHash.trim()
        pendingPhone = phoneNumber.trim()
        pendingPassword = cloudPassword

        if (client != null) {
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
        }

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
            // Trigger verbosity setup cleanly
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
                val tdDir = File(context.filesDir, "tdlib").apply { mkdirs() }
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
                fetchCurrentUser()
            }

            is TdApi.AuthorizationStateClosing -> {
                _authState.value = TelegramAuthState.Initializing
            }

            is TdApi.AuthorizationStateClosed -> {
                client = null
                _authState.value = TelegramAuthState.Disconnected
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
        client?.send(TdApi.LogOut()) {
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

    suspend fun getRecentMessages(chatId: Long, limit: Int = 5): List<TdApi.Message> {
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

    suspend fun clickButtonMatching(chatId: Long, textToMatch: String): Boolean {
        val needle = textToMatch.trim()
        if (needle.isEmpty()) return false
        val messages = getRecentMessages(chatId, limit = 6)

        for (msg in messages) {
            val markup = msg.replyMarkup ?: continue
            when (markup) {
                is TdApi.ReplyMarkupInlineKeyboard -> {
                    for (row in markup.rows) {
                        for (btn in row) {
                            if (btn.text.contains(needle, ignoreCase = true)) {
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
                            if (btn.text.contains(needle, ignoreCase = true)) {
                                sendTextMessage(chatId, btn.text)
                                return true
                            }
                        }
                    }
                }
            }
        }
        return false
    }

    suspend fun waitForBotMessage(
        chatId: Long,
        keywords: List<String>,
        tries: Int = 8,
        delayMs: Long = 1500L
    ): String? {
        repeat(tries) {
            val msgs = getRecentMessages(chatId, limit = 4)
            for (m in msgs) {
                val rawText = extractMessageText(m)
                if (rawText.isNotBlank()) {
                    val cleaned = rawText
                        .replace("`", "")
                        .replace("'", "")
                        .replace("\"", "")
                    if (keywords.any { kw -> cleaned.contains(kw, ignoreCase = true) }) {
                        return cleaned
                    }
                }
            }
            delay(delayMs)
        }
        return null
    }

    private fun extractMessageText(message: TdApi.Message): String {
        return when (val content = message.content) {
            is TdApi.MessageText -> content.text?.text.orEmpty()
            is TdApi.MessagePhoto -> content.caption?.text.orEmpty()
            is TdApi.MessageDocument -> content.caption?.text.orEmpty()
            else -> ""
        }
    }
}

class TelegramRpcException(val code: Int, override val message: String) : Exception("[$code] $message")
