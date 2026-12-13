package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppConfig
import com.example.model.TaskRatePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.configDataStore: DataStore<Preferences> by preferencesDataStore(name = "ojantha_config")

class ConfigRepository(private val context: Context) {

    private object Keys {
        val API_ID = stringPreferencesKey("api_id")
        val API_HASH = stringPreferencesKey("api_hash")
        val PHONE_NUMBER = stringPreferencesKey("phone_number")
        val TELEGRAM_PASSWORD = stringPreferencesKey("telegram_password")
        val SESSION_NAME = stringPreferencesKey("session_name")
        val TARGET_BOT_USERNAME = stringPreferencesKey("target_bot_username")
        val START_COMMAND = stringPreferencesKey("start_command")
        val TASKS_MENU_BUTTON = stringPreferencesKey("tasks_menu_button")
        val START_TASK_BUTTON = stringPreferencesKey("start_task_button")
        val CONFIRM_REGISTERED_BUTTON = stringPreferencesKey("confirm_registered_button")
        val TASK_TWO_FA_KEY = stringPreferencesKey("task_two_fa_key")
        val SELECTED_PRESET_ID = stringPreferencesKey("selected_preset_id")
        val RATE_PRESETS_JSON = stringPreferencesKey("rate_presets_json")
        val BATCH_LIMIT = intPreferencesKey("batch_limit")
        val BATCH_COOLDOWN_MIN = intPreferencesKey("batch_cooldown_min")
        val HOURLY_ZERO_COOLDOWN_MIN = intPreferencesKey("hourly_zero_cooldown_min")
        val CHECKER_DELAY_MS = longPreferencesKey("checker_delay_ms")
    }

    val configFlow: Flow<AppConfig> = context.configDataStore.data.map { prefs ->
        val presetsJson = prefs[Keys.RATE_PRESETS_JSON]
        val presets = if (presetsJson.isNullOrBlank()) {
            AppConfig.defaultRatePresets()
        } else {
            val migrated = decodePresets(presetsJson).map { preset ->
                when (preset.id) {
                    AppConfig.DEFAULT_PRESET_NO_2FA_ID if preset.categoryButton == "Insta" ->
                        preset.copy(categoryButton = "")
                    AppConfig.DEFAULT_PRESET_COOKIE_035_ID if preset.categoryButton == "Insta" ->
                        preset.copy(categoryButton = "", requiresTwoFa = false)
                    AppConfig.DEFAULT_PRESET_CREATE_030_ID if preset.categoryButton == "Insta" ->
                        preset.copy(categoryButton = "🍪 ($0.0350)", requiresTwoFa = false)
                    else -> preset
                }
            }.ifEmpty { AppConfig.defaultRatePresets() }

            if (migrated.none { it.id == AppConfig.DEFAULT_PRESET_INBOXDEAL_IG_ID }) {
                val inboxPreset = AppConfig.defaultRatePresets()
                    .first { it.id == AppConfig.DEFAULT_PRESET_INBOXDEAL_IG_ID }
                migrated + inboxPreset
            } else {
                migrated
            }
        }
        AppConfig(
            apiId = prefs[Keys.API_ID] ?: "",
            apiHash = prefs[Keys.API_HASH] ?: "",
            phoneNumber = prefs[Keys.PHONE_NUMBER] ?: "",
            telegramPassword = prefs[Keys.TELEGRAM_PASSWORD] ?: "",
            sessionName = prefs[Keys.SESSION_NAME] ?: "default_session",
            targetBotUsername = prefs[Keys.TARGET_BOT_USERNAME] ?: "@taskazk_bot",
            startCommand = prefs[Keys.START_COMMAND] ?: "/start",
            tasksMenuButton = prefs[Keys.TASKS_MENU_BUTTON] ?: "Tasks",
            startTaskButton = prefs[Keys.START_TASK_BUTTON] ?: "Start",
            confirmRegisteredButton = prefs[Keys.CONFIRM_REGISTERED_BUTTON] ?: "Account registered",
            taskTwoFaKey = prefs[Keys.TASK_TWO_FA_KEY] ?: "",
            selectedPresetId = prefs[Keys.SELECTED_PRESET_ID] ?: AppConfig.DEFAULT_PRESET_NO_2FA_ID,
            ratePresets = presets,
            batchLimit = prefs[Keys.BATCH_LIMIT] ?: 20,
            batchCooldownMinutes = prefs[Keys.BATCH_COOLDOWN_MIN] ?: 5,
            hourlyZeroCooldownMinutes = prefs[Keys.HOURLY_ZERO_COOLDOWN_MIN] ?: 10,
            checkerDelayMs = prefs[Keys.CHECKER_DELAY_MS] ?: 1200L
        )
    }

    suspend fun saveTelegramCredentials(
        apiId: String,
        apiHash: String,
        phoneNumber: String,
        telegramPassword: String,
        sessionName: String
    ) {
        val safeSession = sessionName.trim().ifEmpty { "default_session" }
        context.configDataStore.edit { prefs ->
            prefs[Keys.API_ID] = apiId.trim()
            prefs[Keys.API_HASH] = apiHash.trim()
            prefs[Keys.PHONE_NUMBER] = phoneNumber.trim()
            prefs[Keys.TELEGRAM_PASSWORD] = telegramPassword
            prefs[Keys.SESSION_NAME] = safeSession
        }
    }

    suspend fun saveSessionName(sessionName: String) {
        val safeSession = sessionName.trim().ifEmpty { "default_session" }
        context.configDataStore.edit { prefs ->
            prefs[Keys.SESSION_NAME] = safeSession
        }
    }

    suspend fun saveBotSettings(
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
        val normalizedBot = targetBotUsername.trim().let {
            if (it.isNotEmpty() && !it.startsWith("@")) "@$it" else it
        }
        context.configDataStore.edit { prefs ->
            prefs[Keys.TARGET_BOT_USERNAME] = normalizedBot.ifEmpty { "@taskazk_bot" }
            prefs[Keys.START_COMMAND] = startCommand.trim().ifEmpty { "/start" }
            prefs[Keys.TASKS_MENU_BUTTON] = tasksMenuButton.trim().ifEmpty { "Tasks" }
            prefs[Keys.START_TASK_BUTTON] = startTaskButton.trim().ifEmpty { "Start" }
            prefs[Keys.CONFIRM_REGISTERED_BUTTON] = confirmRegisteredButton.trim()
            prefs[Keys.TASK_TWO_FA_KEY] = taskTwoFaKey.trim()
            prefs[Keys.BATCH_LIMIT] = batchLimit.coerceIn(1, 500)
            prefs[Keys.BATCH_COOLDOWN_MIN] = batchCooldownMinutes.coerceIn(1, 120)
            prefs[Keys.HOURLY_ZERO_COOLDOWN_MIN] = hourlyZeroCooldownMinutes.coerceIn(1, 120)
            prefs[Keys.CHECKER_DELAY_MS] = checkerDelayMs.coerceIn(300L, 10000L)
        }
    }

    suspend fun selectPreset(presetId: String) {
        context.configDataStore.edit { prefs ->
            prefs[Keys.SELECTED_PRESET_ID] = presetId
        }
    }

    suspend fun upsertPreset(preset: TaskRatePreset, selectAfterSave: Boolean = true) {
        context.configDataStore.edit { prefs ->
            val current = prefs[Keys.RATE_PRESETS_JSON]?.let { decodePresets(it) }
                ?.ifEmpty { AppConfig.defaultRatePresets() }
                ?: AppConfig.defaultRatePresets()
            val updated = current.toMutableList()
            val idx = updated.indexOfFirst { it.id == preset.id }
            if (idx >= 0) {
                updated[idx] = preset
            } else {
                updated.add(preset)
            }
            prefs[Keys.RATE_PRESETS_JSON] = encodePresets(updated)
            if (selectAfterSave) {
                prefs[Keys.SELECTED_PRESET_ID] = preset.id
            }
        }
    }

    suspend fun deletePreset(presetId: String) {
        context.configDataStore.edit { prefs ->
            val current = prefs[Keys.RATE_PRESETS_JSON]?.let { decodePresets(it) }
                ?.ifEmpty { AppConfig.defaultRatePresets() }
                ?: AppConfig.defaultRatePresets()
            if (current.size <= 1) return@edit
            val updated = current.filterNot { it.id == presetId }
            prefs[Keys.RATE_PRESETS_JSON] = encodePresets(updated)
            if (prefs[Keys.SELECTED_PRESET_ID] == presetId) {
                prefs[Keys.SELECTED_PRESET_ID] = updated.first().id
            }
        }
    }

    suspend fun resetPresetsToDefault() {
        context.configDataStore.edit { prefs ->
            val defaults = AppConfig.defaultRatePresets()
            prefs[Keys.RATE_PRESETS_JSON] = encodePresets(defaults)
            prefs[Keys.SELECTED_PRESET_ID] = defaults.first().id
        }
    }

    private fun encodePresets(list: List<TaskRatePreset>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("label", item.label)
                put("categoryButton", item.categoryButton)
                put("taskButton", item.taskButton)
                put("rateUsd", item.rateUsd)
                put("requiresTwoFa", item.requiresTwoFa)
            })
        }
        return arr.toString()
    }

    private fun decodePresets(json: String): List<TaskRatePreset> {
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        TaskRatePreset(
                            id = obj.optString("id"),
                            label = obj.optString("label"),
                            categoryButton = obj.optString("categoryButton"),
                            taskButton = obj.optString("taskButton"),
                            rateUsd = obj.optDouble("rateUsd", 0.0),
                            requiresTwoFa = obj.optBoolean("requiresTwoFa", true)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
