package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.OjanthaContainer
import com.example.core.sync.GateState
import com.example.model.AppConfig
import com.example.model.AppTab
import com.example.model.BotEngineState
import com.example.model.CheckerState
import com.example.model.CookieBucket
import com.example.model.CookieEntry
import com.example.model.EngineMode
import com.example.model.ProfileChangerState
import com.example.model.TaskRatePreset
import com.example.model.TelegramAuthState
import com.example.service.BotAutomationService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class OjanthaViewModel(application: Application) : AndroidViewModel(application) {

    private val container = OjanthaContainer.get(application)
    private val gateController = container.gateStateController
    private val configRepo = container.configRepository
    private val vaultRepo = container.cookieVaultRepository
    private val telegram = container.telegramClientManager
    private val engine = container.engine

    val gateState: StateFlow<GateState> = gateController.gateState

    val config: StateFlow<AppConfig> = configRepo.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppConfig()
    )

    val cookieEntries: StateFlow<List<CookieEntry>> = vaultRepo.entries
    val botState: StateFlow<BotEngineState> = engine.botState
    val checkerState: StateFlow<CheckerState> = engine.checkerState
    val profileChangerState: StateFlow<ProfileChangerState> = engine.profileChangerState
    val telegramAuthState: StateFlow<TelegramAuthState> = telegram.authState
    val savedSessions: StateFlow<List<String>> = telegram.savedSessions

    private val _selectedTab = MutableStateFlow(AppTab.DASHBOARD)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedEngineMode = MutableStateFlow(EngineMode.BOT_PUSH)
    val selectedEngineMode: StateFlow<EngineMode> = _selectedEngineMode.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    private var autoConnectTriggered = false

    init {
        viewModelScope.launch {
            verifyAndSyncGate(showChecking = true)
            while (isActive) {
                delay(45_000L)
                verifyAndSyncGate(showChecking = false)
            }
        }
    }

    fun refreshSecurityGate(showChecking: Boolean = true) {
        viewModelScope.launch {
            verifyAndSyncGate(showChecking = showChecking)
        }
    }

    private suspend fun verifyAndSyncGate(showChecking: Boolean): GateState {
        val resolved = gateController.verifyNow(showCheckingState = showChecking)
        if (resolved !is GateState.Approved) {
            haltAllEngines()
        } else if (!autoConnectTriggered) {
            autoConnectTriggered = true
            autoConnectSavedTelegram()
        }
        return resolved
    }

    private suspend fun autoConnectSavedTelegram() {
        val cfg = configRepo.configFlow.first()
        val parsedId = cfg.apiId.trim().toIntOrNull()
        if (
            parsedId != null &&
            parsedId > 0 &&
            cfg.apiHash.isNotBlank() &&
            telegram.hasLocalSession(cfg.sessionName)
        ) {
            telegram.connect(
                apiId = parsedId,
                apiHash = cfg.apiHash,
                phoneNumber = cfg.phoneNumber,
                cloudPassword = cfg.telegramPassword,
                sessionName = cfg.sessionName
            )
        }
    }

    private fun haltAllEngines() {
        if (botState.value.isRunning) {
            BotAutomationService.stop(getApplication())
            engine.stopBot()
        }
        if (checkerState.value.isChecking) {
            engine.stopLiveCheck()
        }
        if (profileChangerState.value.isRunning) {
            engine.stopProfileChanger()
        }
    }

    private inline fun withApprovedGate(crossinline block: suspend () -> Unit) {
        viewModelScope.launch {
            if (!gateController.isCurrentlyApproved()) {
                verifyAndSyncGate(showChecking = true)
                return@launch
            }
            val live = verifyAndSyncGate(showChecking = false)
            if (live is GateState.Approved) {
                block()
            } else {
                emitToast("Access verification required")
            }
        }
    }

    fun selectTab(tab: AppTab) {
        if (!gateController.isCurrentlyApproved()) return
        _selectedTab.value = tab
    }

    fun selectEngineMode(mode: EngineMode) {
        if (!gateController.isCurrentlyApproved()) return
        _selectedEngineMode.value = mode
    }

    fun toggleBotEngine() {
        val currentState = botState.value
        if (currentState.isRunning) {
            BotAutomationService.stop(getApplication())
            engine.stopBot()
            emitToast("Bot engine stopped")
        } else {
            withApprovedGate {
                val cfg = config.value
                if (telegramAuthState.value !is TelegramAuthState.Ready) {
                    emitToast("Connect Telegram in the Telegram tab first")
                    _selectedTab.value = AppTab.TELEGRAM
                    return@withApprovedGate
                }
                if (cfg.targetBotUsername.isBlank()) {
                    emitToast("Enter Target Bot Username in Bot Studio")
                    _selectedTab.value = AppTab.BOT_STUDIO
                    return@withApprovedGate
                }
                runCatching {
                    BotAutomationService.start(getApplication())
                }.onFailure {
                    engine.startBot(cfg)
                }
                emitToast("Engine started targeting ${cfg.targetBotUsername}")
            }
        }
    }

    fun clearBotLogs() = engine.clearBotLogs()

    fun selectPreset(presetId: String) {
        withApprovedGate {
            configRepo.selectPreset(presetId)
            val name = config.value.ratePresets.firstOrNull { it.id == presetId }?.label ?: "Preset"
            emitToast("Active rate: $name")
        }
    }

    fun saveBotSettings(
        targetBotUsername: String,
        startCommand: String,
        tasksMenuButton: String,
        startTaskButton: String,
        confirmRegisteredButton: String,
        taskTwoFaKey: String,
        batchLimit: Int,
        batchCooldownMinutes: Int,
        hourlyZeroCooldownMinutes: Int,
        checkerDelayMs: Long
    ) {
        withApprovedGate {
            configRepo.saveBotSettings(
                targetBotUsername = targetBotUsername,
                startCommand = startCommand,
                tasksMenuButton = tasksMenuButton,
                startTaskButton = startTaskButton,
                confirmRegisteredButton = confirmRegisteredButton,
                taskTwoFaKey = taskTwoFaKey,
                batchLimit = batchLimit,
                batchCooldownMinutes = batchCooldownMinutes,
                hourlyZeroCooldownMinutes = hourlyZeroCooldownMinutes,
                checkerDelayMs = checkerDelayMs
            )
            emitToast("Bot configuration saved")
        }
    }

    fun upsertPreset(preset: TaskRatePreset) {
        withApprovedGate {
            configRepo.upsertPreset(preset, selectAfterSave = true)
            emitToast("Rate preset saved & activated")
        }
    }

    fun deletePreset(presetId: String) {
        withApprovedGate {
            configRepo.deletePreset(presetId)
            emitToast("Preset removed")
        }
    }

    fun resetPresetsToDefault() {
        withApprovedGate {
            configRepo.resetPresetsToDefault()
            emitToast("Default presets restored")
        }
    }

    fun saveAndConnectTelegram(
        apiId: String,
        apiHash: String,
        phoneNumber: String,
        cloudPassword: String,
        sessionName: String
    ) {
        val parsedId = apiId.trim().toIntOrNull()
        if (parsedId == null || parsedId <= 0 || apiHash.trim().isEmpty()) {
            emitToast("Enter valid Telegram API ID & API Hash")
            return
        }
        val safeSession = sessionName.trim().ifEmpty { "default_session" }
        val hasSavedSession = telegram.hasLocalSession(safeSession)
        if (!hasSavedSession && phoneNumber.trim().isEmpty()) {
            emitToast("Enter phone number for first-time login (or choose a saved session)")
            return
        }
        withApprovedGate {
            configRepo.saveTelegramCredentials(apiId, apiHash, phoneNumber, cloudPassword, safeSession)
            telegram.connect(parsedId, apiHash.trim(), phoneNumber.trim(), cloudPassword, safeSession)
        }
    }

    fun switchToSavedSession(sessionName: String) {
        val cfg = config.value
        val parsedId = cfg.apiId.trim().toIntOrNull()
        if (parsedId == null || parsedId <= 0 || cfg.apiHash.isBlank()) {
            emitToast("Enter API ID & API Hash first, then tap session")
            return
        }
        withApprovedGate {
            configRepo.saveSessionName(sessionName)
            telegram.connect(parsedId, cfg.apiHash, cfg.phoneNumber, cfg.telegramPassword, sessionName)
            emitToast("Resuming session: $sessionName")
        }
    }

    fun deleteSavedSession(sessionName: String) {
        telegram.deleteSavedSession(sessionName)
        emitToast("Deleted saved session: $sessionName")
    }

    fun submitTelegramCode(code: String) {
        if (code.isBlank()) {
            emitToast("Enter the Telegram verification code")
            return
        }
        withApprovedGate {
            telegram.submitVerificationCode(code)
        }
    }

    fun submitTelegramPassword(password: String) {
        if (password.isBlank()) {
            emitToast("Enter your Telegram 2FA cloud password")
            return
        }
        withApprovedGate {
            telegram.submitPassword(password)
        }
    }

    fun logoutTelegram() {
        if (botState.value.isRunning) {
            BotAutomationService.stop(getApplication())
            engine.stopBot()
        }
        telegram.logout()
        emitToast("Logged out from Telegram session")
    }

    // ── Cookie Vault & Live Checker ──────────────────────────────────
    fun importCookiesFromText(rawText: String) {
        withApprovedGate {
            val count = vaultRepo.importFromText(rawText)
            emitToast(
                if (count > 0) "Added $count new cookies to queue"
                else "No new valid sessionid cookies found"
            )
        }
    }

    fun importCookiesFromUri(uri: Uri) {
        withApprovedGate {
            val resolver = getApplication<Application>().contentResolver
            val count = vaultRepo.importFromUri(resolver, uri)
            emitToast(
                if (count > 0) "Imported $count cookies from file"
                else "No new cookies found in selected file"
            )
        }
    }

    fun exportBucketToUri(uri: Uri, bucket: CookieBucket) {
        withApprovedGate {
            val resolver = getApplication<Application>().contentResolver
            val count = vaultRepo.exportBucketToUri(resolver, uri, bucket)
            emitToast("Exported $count ${bucket.displayName} cookies")
        }
    }

    fun backupQueue() {
        withApprovedGate {
            val name = vaultRepo.backupQueue()
            emitToast(if (name != null) "Backup saved: $name" else "Queue is empty")
        }
    }

    fun promoteLiveToQueue() {
        withApprovedGate {
            val moved = vaultRepo.promoteLiveToQueue()
            emitToast("Moved $moved live cookies to queue")
        }
    }

    fun clearBucket(bucket: CookieBucket) {
        withApprovedGate {
            vaultRepo.clearBucket(bucket)
            emitToast("Cleared ${bucket.displayName} list")
        }
    }

    fun deleteCookieEntry(entry: CookieEntry) {
        withApprovedGate {
            vaultRepo.deleteEntry(entry)
        }
    }

    fun startLiveChecker() {
        withApprovedGate {
            engine.startLiveCheck(config.value)
        }
    }

    fun stopLiveChecker() {
        engine.stopLiveCheck()
    }

    fun clearCheckerLogs() {
        engine.clearCheckerLogs()
    }

    fun startProfileChanger(rawFirstNames: String, rawUsernames: String) {
        if (rawFirstNames.isBlank() && rawUsernames.isBlank()) {
            emitToast("Enter First Name or Username first")
            return
        }
        withApprovedGate {
            if (vaultRepo.getQueueCookies().isEmpty()) {
                emitToast("Queue is empty — paste cookies first")
                _selectedTab.value = AppTab.COOKIES
                return@withApprovedGate
            }
            engine.startProfileChanger(rawFirstNames, rawUsernames, config.value)
            emitToast("Updating Name & Username (No Bot Push)")
        }
    }

    fun stopProfileChanger() {
        engine.stopProfileChanger()
        emitToast("Profile changer stopped")
    }

    fun clearProfileChangerLogs() {
        engine.clearProfileChangerLogs()
    }

    fun showToast(msg: String) = emitToast(msg)

    private fun emitToast(msg: String) {
        _toastMessage.tryEmit(msg)
    }
}
