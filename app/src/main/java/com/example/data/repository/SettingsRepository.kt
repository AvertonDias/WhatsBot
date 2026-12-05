package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.utils.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "whatsbot_settings")

class SettingsRepository(private val context: Context) {

    private object PreferencesKeys {
        val AUTOMATION_ENABLED = booleanPreferencesKey("automation_enabled")
        val LOG_MESSAGES = booleanPreferencesKey("log_messages")
        val LOG_REPLIES = booleanPreferencesKey("log_replies")
        val MAX_REPLIES_PER_HOUR = intPreferencesKey("max_replies_per_hour")
        val LIMIT_WINDOW_MINUTES = intPreferencesKey("limit_window_minutes")
        val DEDUPLICATION_SECONDS = intPreferencesKey("deduplication_seconds")
        val CONTACT_FILTER_MODE = stringPreferencesKey("contact_filter_mode")
        val SHOW_STATUS_NOTIFICATION = booleanPreferencesKey("show_status_notification")
        val FIRST_RUN_COMPLETED = booleanPreferencesKey("first_run_completed")
        val AUDIO_TRANSCRIPTION_ENABLED = booleanPreferencesKey("audio_transcription_enabled")
        val AUDIO_TRANSCRIPTION_LANGUAGE = stringPreferencesKey("audio_transcription_language")
        val SPREADSHEET_URL = stringPreferencesKey("spreadsheet_url")
        val TUYA_ENABLED = booleanPreferencesKey("tuya_enabled")
        val TUYA_USE_BACKEND_PROXY = booleanPreferencesKey("tuya_use_backend_proxy")
        val TUYA_BACKEND_URL = stringPreferencesKey("tuya_backend_url")
        val TUYA_BACKEND_AUTH_TOKEN = stringPreferencesKey("tuya_backend_auth_token")
        val TUYA_CLIENT_ID = stringPreferencesKey("tuya_client_id")
        val TUYA_CLIENT_SECRET = stringPreferencesKey("tuya_client_secret")
        val TUYA_DEVICE_ID = stringPreferencesKey("tuya_device_id")
        val TUYA_REGION = stringPreferencesKey("tuya_region")
        val TUYA_ENABLE_AUTO_TURN_ON = booleanPreferencesKey("tuya_enable_auto_turn_on")
        val TUYA_MIN_BATTERY = intPreferencesKey("tuya_min_battery")
        val TUYA_ENABLE_AUTO_TURN_OFF = booleanPreferencesKey("tuya_enable_auto_turn_off")
        val TUYA_MAX_BATTERY = intPreferencesKey("tuya_max_battery")
        val TUYA_LAST_ACTION = stringPreferencesKey("tuya_last_action")
        val TUYA_LAST_ACTION_TIME = androidx.datastore.preferences.core.longPreferencesKey("tuya_last_action_time")
        val TUYA_LAST_ERROR = stringPreferencesKey("tuya_last_error")
        val INACTIVITY_ENABLED = booleanPreferencesKey("inactivity_enabled")
        val INACTIVITY_CHECK_TIME = intPreferencesKey("inactivity_check_time")
        val INACTIVITY_CHECK_MSG = stringPreferencesKey("inactivity_check_msg")
        val INACTIVITY_CLOSE_TIME = intPreferencesKey("inactivity_close_time")
        val INACTIVITY_CLOSE_MSG = stringPreferencesKey("inactivity_close_msg")
        val CONNECTION_MODE = stringPreferencesKey("connection_mode")
        val MULTI_DEVICE_PHONE_NUMBER = stringPreferencesKey("multi_device_phone_number")
        val MULTI_DEVICE_AUTO_CONNECT = booleanPreferencesKey("multi_device_auto_connect")
        val MULTI_DEVICE_FULL_SCREEN = booleanPreferencesKey("multi_device_full_screen")
        val EVOLUTION_API_URL = stringPreferencesKey("evolution_api_url")
        val EVOLUTION_API_KEY = stringPreferencesKey("evolution_api_key")
        val EVOLUTION_INSTANCE_NAME = stringPreferencesKey("evolution_instance_name")
        val EVOLUTION_AUTO_CONNECT = booleanPreferencesKey("evolution_auto_connect")
        val AI_TRIGGERS_ENABLED = booleanPreferencesKey("ai_triggers_enabled")
        val AI_ENHANCE_TEXT_RULES = booleanPreferencesKey("ai_enhance_text_rules")
        val AI_AUTO_REPLY_ON_NO_MATCH = booleanPreferencesKey("ai_unmatched_fallback_enabled")
        val AI_INCLUDE_RULES_CONTEXT = booleanPreferencesKey("ai_include_rules_context")
        val AI_REPLY_IN_GROUPS = booleanPreferencesKey("ai_reply_in_groups")
        val AI_TONE = stringPreferencesKey("ai_tone")
        val AI_SYSTEM_PROMPT = stringPreferencesKey("ai_system_prompt")
        val AI_ADD_SIGNATURE = booleanPreferencesKey("ai_add_signature")
        val AI_KNOWLEDGE_SPREADSHEET_URLS = stringPreferencesKey("ai_knowledge_spreadsheet_urls")
        val AI_ASSISTANT_NAME = stringPreferencesKey("ai_assistant_name")
        val AI_OWNER_NAME = stringPreferencesKey("ai_owner_name")
        val AI_GREETING_ENABLED = booleanPreferencesKey("ai_greeting_enabled")
        val AI_GREETING_TEMPLATE = stringPreferencesKey("ai_greeting_template")
        val AI_GREET_ONLY_FIRST_CONTACT = booleanPreferencesKey("ai_greet_only_first_contact")
        val AI_GREETING_INACTIVITY_HOURS = intPreferencesKey("ai_greeting_inactivity_hours")
        val AI_HANDOFF_ENABLED = booleanPreferencesKey("ai_handoff_enabled")
        val AI_HANDOFF_MESSAGE = stringPreferencesKey("ai_handoff_message")
        val AI_HANDOFF_HUMAN_KEYWORDS = stringPreferencesKey("ai_handoff_human_keywords")
        val AI_HANDOFF_AUTO_RESUME_HOURS = intPreferencesKey("ai_handoff_auto_resume_hours")
        val AI_HANDOFF_NOTIFY_ON_TRANSFER = booleanPreferencesKey("ai_handoff_notify_on_transfer")
        val HANDOFF_ACTIVE_SESSIONS = stringPreferencesKey("handoff_active_sessions_json")
        val GREETING_TIMESTAMPS = stringPreferencesKey("greeting_timestamps_json")
    }

    suspend fun getTuyaSettingsSync(): com.example.domain.tuya.TuyaSettings {
        var result = com.example.domain.tuya.TuyaSettings()
        try {
            tuyaSettings.collect {
                result = it
                throw kotlinx.coroutines.CancellationException()
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
            // Expected after reading current snapshot
        } catch (_: Exception) {
            // Fallback
        }
        return result
    }

    val tuyaSettings: Flow<com.example.domain.tuya.TuyaSettings> = context.dataStore.data.map {
        com.example.domain.tuya.TuyaSettings(
            enabled = it[PreferencesKeys.TUYA_ENABLED] ?: false,
            useBackendProxy = it[PreferencesKeys.TUYA_USE_BACKEND_PROXY] ?: false,
            backendUrl = it[PreferencesKeys.TUYA_BACKEND_URL] ?: "",
            backendAuthToken = it[PreferencesKeys.TUYA_BACKEND_AUTH_TOKEN] ?: "",
            clientId = it[PreferencesKeys.TUYA_CLIENT_ID] ?: "",
            clientSecret = it[PreferencesKeys.TUYA_CLIENT_SECRET] ?: "",
            deviceId = it[PreferencesKeys.TUYA_DEVICE_ID] ?: "",
            region = it[PreferencesKeys.TUYA_REGION] ?: "us",
            enableAutoTurnOn = it[PreferencesKeys.TUYA_ENABLE_AUTO_TURN_ON] ?: true,
            minBatteryLevel = it[PreferencesKeys.TUYA_MIN_BATTERY] ?: 20,
            enableAutoTurnOff = it[PreferencesKeys.TUYA_ENABLE_AUTO_TURN_OFF] ?: true,
            maxBatteryLevel = it[PreferencesKeys.TUYA_MAX_BATTERY] ?: 85,
            lastAction = it[PreferencesKeys.TUYA_LAST_ACTION],
            lastActionTimestamp = it[PreferencesKeys.TUYA_LAST_ACTION_TIME] ?: 0L,
            lastError = it[PreferencesKeys.TUYA_LAST_ERROR]
        )
    }

    val inactivitySettings: Flow<com.example.domain.model.InactivitySettings> = context.dataStore.data.map {
        com.example.domain.model.InactivitySettings(
            enabled = it[PreferencesKeys.INACTIVITY_ENABLED] ?: true,
            checkTimeMinutes = it[PreferencesKeys.INACTIVITY_CHECK_TIME] ?: 2,
            checkMessage = it[PreferencesKeys.INACTIVITY_CHECK_MSG] ?: com.example.domain.model.InactivitySettings.DEFAULT_CHECK_MESSAGE,
            closeTimeMinutes = it[PreferencesKeys.INACTIVITY_CLOSE_TIME] ?: 3,
            closeMessage = it[PreferencesKeys.INACTIVITY_CLOSE_MSG] ?: com.example.domain.model.InactivitySettings.DEFAULT_CLOSE_MESSAGE
        )
    }

    suspend fun getInactivitySettingsSync(): com.example.domain.model.InactivitySettings {
        var result = com.example.domain.model.InactivitySettings()
        try {
            inactivitySettings.collect {
                result = it
                throw kotlinx.coroutines.CancellationException()
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
        } catch (_: Exception) {
        }
        return result
    }

    val spreadsheetUrl: Flow<String> = context.dataStore.data.map {
        it[PreferencesKeys.SPREADSHEET_URL]?.takeIf { url -> url.isNotBlank() }
            ?: com.example.domain.spreadsheet.SpreadsheetLookupService.DEFAULT_SPREADSHEET_URL
    }

    val isAutomationEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.AUTOMATION_ENABLED] ?: true
    }

    val isAudioTranscriptionEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.AUDIO_TRANSCRIPTION_ENABLED] ?: true
    }

    val audioTranscriptionLanguage: Flow<String> = context.dataStore.data.map {
        it[PreferencesKeys.AUDIO_TRANSCRIPTION_LANGUAGE] ?: "Português (Brasil)"
    }

    val isLogMessagesEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.LOG_MESSAGES] ?: true
    }

    val isLogRepliesEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.LOG_REPLIES] ?: true
    }

    val maxRepliesPerHour: Flow<Int> = context.dataStore.data.map {
        it[PreferencesKeys.MAX_REPLIES_PER_HOUR] ?: Constants.DEFAULT_MAX_REPLIES_PER_HOUR
    }

    val limitWindowMinutes: Flow<Int> = context.dataStore.data.map {
        it[PreferencesKeys.LIMIT_WINDOW_MINUTES] ?: 60
    }

    val deduplicationSeconds: Flow<Int> = context.dataStore.data.map {
        it[PreferencesKeys.DEDUPLICATION_SECONDS] ?: Constants.DEFAULT_DEDUPLICATION_WINDOW_SECONDS
    }

    val contactFilterMode: Flow<String> = context.dataStore.data.map {
        it[PreferencesKeys.CONTACT_FILTER_MODE] ?: "ALL"
    }

    val isShowStatusNotification: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.SHOW_STATUS_NOTIFICATION] ?: true
    }

    val isFirstRunCompleted: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.FIRST_RUN_COMPLETED] ?: false
    }

    suspend fun setAutomationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AUTOMATION_ENABLED] = enabled }
    }

    suspend fun setLogMessages(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.LOG_MESSAGES] = enabled }
    }

    suspend fun setLogMessagesEnabled(enabled: Boolean) {
        setLogMessages(enabled)
    }

    suspend fun setLogReplies(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.LOG_REPLIES] = enabled }
    }

    suspend fun setLogRepliesEnabled(enabled: Boolean) {
        setLogReplies(enabled)
    }

    suspend fun setMaxRepliesPerHour(max: Int) {
        context.dataStore.edit { it[PreferencesKeys.MAX_REPLIES_PER_HOUR] = max }
    }

    suspend fun setLimitWindowMinutes(minutes: Int) {
        context.dataStore.edit { it[PreferencesKeys.LIMIT_WINDOW_MINUTES] = minutes }
    }

    suspend fun setDeduplicationSeconds(seconds: Int) {
        context.dataStore.edit { it[PreferencesKeys.DEDUPLICATION_SECONDS] = seconds }
    }

    suspend fun setContactFilterMode(mode: String) {
        context.dataStore.edit { it[PreferencesKeys.CONTACT_FILTER_MODE] = mode }
    }

    suspend fun setShowStatusNotification(show: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.SHOW_STATUS_NOTIFICATION] = show }
    }

    suspend fun setFirstRunCompleted(completed: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.FIRST_RUN_COMPLETED] = completed }
    }

    suspend fun setAudioTranscriptionEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AUDIO_TRANSCRIPTION_ENABLED] = enabled }
    }

    suspend fun setAudioTranscriptionLanguage(language: String) {
        context.dataStore.edit { it[PreferencesKeys.AUDIO_TRANSCRIPTION_LANGUAGE] = language }
    }

    suspend fun setSpreadsheetUrl(url: String) {
        context.dataStore.edit { it[PreferencesKeys.SPREADSHEET_URL] = url }
    }

    suspend fun updateTuyaSettings(
        enabled: Boolean,
        clientId: String,
        clientSecret: String,
        deviceId: String,
        region: String,
        enableAutoTurnOn: Boolean = true,
        minBattery: Int = 20,
        enableAutoTurnOff: Boolean = true,
        maxBattery: Int = 85,
        useBackendProxy: Boolean = false,
        backendUrl: String = "",
        backendAuthToken: String = ""
    ) {
        context.dataStore.edit {
            it[PreferencesKeys.TUYA_ENABLED] = enabled
            it[PreferencesKeys.TUYA_USE_BACKEND_PROXY] = useBackendProxy
            it[PreferencesKeys.TUYA_BACKEND_URL] = backendUrl.trim()
            it[PreferencesKeys.TUYA_BACKEND_AUTH_TOKEN] = backendAuthToken.trim()
            it[PreferencesKeys.TUYA_CLIENT_ID] = clientId.trim()
            it[PreferencesKeys.TUYA_CLIENT_SECRET] = clientSecret.trim()
            it[PreferencesKeys.TUYA_DEVICE_ID] = deviceId.trim()
            it[PreferencesKeys.TUYA_REGION] = region.trim()
            it[PreferencesKeys.TUYA_ENABLE_AUTO_TURN_ON] = enableAutoTurnOn
            it[PreferencesKeys.TUYA_MIN_BATTERY] = minBattery.coerceIn(5, 95)
            it[PreferencesKeys.TUYA_ENABLE_AUTO_TURN_OFF] = enableAutoTurnOff
            it[PreferencesKeys.TUYA_MAX_BATTERY] = maxBattery.coerceIn(10, 100)
        }
    }

    suspend fun setTuyaEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.TUYA_ENABLED] = enabled }
    }

    suspend fun recordTuyaAction(action: String, error: String? = null) {
        context.dataStore.edit {
            it[PreferencesKeys.TUYA_LAST_ACTION] = action
            it[PreferencesKeys.TUYA_LAST_ACTION_TIME] = System.currentTimeMillis()
            if (error != null) {
                it[PreferencesKeys.TUYA_LAST_ERROR] = error
            } else {
                it.remove(PreferencesKeys.TUYA_LAST_ERROR)
            }
        }
    }

    suspend fun updateInactivitySettings(
        enabled: Boolean,
        checkTimeMinutes: Int,
        checkMessage: String,
        closeTimeMinutes: Int,
        closeMessage: String
    ) {
        context.dataStore.edit {
            it[PreferencesKeys.INACTIVITY_ENABLED] = enabled
            it[PreferencesKeys.INACTIVITY_CHECK_TIME] = checkTimeMinutes.coerceIn(1, 120)
            it[PreferencesKeys.INACTIVITY_CHECK_MSG] = checkMessage.trim()
            it[PreferencesKeys.INACTIVITY_CLOSE_TIME] = closeTimeMinutes.coerceIn(1, 120)
            it[PreferencesKeys.INACTIVITY_CLOSE_MSG] = closeMessage.trim()
        }
    }

    suspend fun setInactivityEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.INACTIVITY_ENABLED] = enabled }
    }

    val connectionMode: Flow<com.example.domain.model.ConnectionMode> = context.dataStore.data.map {
        val name = it[PreferencesKeys.CONNECTION_MODE] ?: com.example.domain.model.ConnectionMode.NOTIFICATION.name
        try {
            com.example.domain.model.ConnectionMode.valueOf(name)
        } catch (_: Exception) {
            com.example.domain.model.ConnectionMode.NOTIFICATION
        }
    }

    suspend fun setConnectionMode(mode: com.example.domain.model.ConnectionMode) {
        context.dataStore.edit { it[PreferencesKeys.CONNECTION_MODE] = mode.name }
    }

    val multiDevicePhoneNumber: Flow<String> = context.dataStore.data.map {
        it[PreferencesKeys.MULTI_DEVICE_PHONE_NUMBER] ?: ""
    }

    suspend fun setMultiDevicePhoneNumber(phone: String) {
        context.dataStore.edit { it[PreferencesKeys.MULTI_DEVICE_PHONE_NUMBER] = phone.trim() }
    }

    val multiDeviceAutoConnect: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.MULTI_DEVICE_AUTO_CONNECT] ?: true
    }

    suspend fun setMultiDeviceAutoConnect(autoConnect: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.MULTI_DEVICE_AUTO_CONNECT] = autoConnect }
    }

    val multiDeviceFullScreen: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.MULTI_DEVICE_FULL_SCREEN] ?: false
    }

    suspend fun setMultiDeviceFullScreen(fullScreen: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.MULTI_DEVICE_FULL_SCREEN] = fullScreen }
    }

    val evolutionApiUrl: Flow<String> = context.dataStore.data.map {
        it[PreferencesKeys.EVOLUTION_API_URL] ?: "http://10.0.2.2:8080"
    }

    suspend fun setEvolutionApiUrl(url: String) {
        context.dataStore.edit { it[PreferencesKeys.EVOLUTION_API_URL] = url.trim() }
    }

    val evolutionApiKey: Flow<String> = context.dataStore.data.map {
        it[PreferencesKeys.EVOLUTION_API_KEY] ?: ""
    }

    suspend fun setEvolutionApiKey(apiKey: String) {
        context.dataStore.edit { it[PreferencesKeys.EVOLUTION_API_KEY] = apiKey.trim() }
    }

    val evolutionInstanceName: Flow<String> = context.dataStore.data.map {
        it[PreferencesKeys.EVOLUTION_INSTANCE_NAME] ?: "WhatsBot"
    }

    suspend fun setEvolutionInstanceName(instanceName: String) {
        context.dataStore.edit { it[PreferencesKeys.EVOLUTION_INSTANCE_NAME] = instanceName.trim() }
    }

    val evolutionAutoConnect: Flow<Boolean> = context.dataStore.data.map {
        it[PreferencesKeys.EVOLUTION_AUTO_CONNECT] ?: true
    }

    suspend fun setEvolutionAutoConnect(autoConnect: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.EVOLUTION_AUTO_CONNECT] = autoConnect }
    }

    private fun decodeSpreadsheetUrls(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length())
                .map { arr.optString(it, "").trim() }
                .filter { it.isNotBlank() }
                .distinct()
        } catch (_: Exception) {
            raw.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
        }
    }

    private fun encodeSpreadsheetUrls(urls: List<String>): String {
        val arr = org.json.JSONArray()
        urls.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String?, fallback: List<String> = emptyList()): List<String> {
        if (raw == null) return fallback
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length())
                .map { arr.optString(it, "").trim() }
                .filter { it.isNotBlank() }
                .distinct()
        } catch (_: Exception) {
            raw.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
        }
    }

    private fun encodeStringList(items: List<String>): String {
        val arr = org.json.JSONArray()
        items.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    val aiAssistantSettings: Flow<com.example.domain.ai.AiAssistantSettings> = context.dataStore.data.map { prefs ->
        val toneName = prefs[PreferencesKeys.AI_TONE] ?: com.example.domain.ai.AiTone.FRIENDLY.name
        val tone = try {
            com.example.domain.ai.AiTone.valueOf(toneName)
        } catch (_: Exception) {
            com.example.domain.ai.AiTone.FRIENDLY
        }
        com.example.domain.ai.AiAssistantSettings(
            aiTriggersEnabled = prefs[PreferencesKeys.AI_TRIGGERS_ENABLED] ?: true,
            enhanceTextRulesWithAi = prefs[PreferencesKeys.AI_ENHANCE_TEXT_RULES] ?: false,
            autoReplyOnNoMatch = prefs[PreferencesKeys.AI_AUTO_REPLY_ON_NO_MATCH] ?: false,
            includeRulesContext = prefs[PreferencesKeys.AI_INCLUDE_RULES_CONTEXT] ?: true,
            replyInGroups = prefs[PreferencesKeys.AI_REPLY_IN_GROUPS] ?: false,
            tone = tone,
            systemPrompt = prefs[PreferencesKeys.AI_SYSTEM_PROMPT]
                ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_SYSTEM_PROMPT,
            addAiSignature = prefs[PreferencesKeys.AI_ADD_SIGNATURE] ?: false,
            knowledgeSpreadsheetUrls = decodeSpreadsheetUrls(prefs[PreferencesKeys.AI_KNOWLEDGE_SPREADSHEET_URLS]),
            assistantName = prefs[PreferencesKeys.AI_ASSISTANT_NAME]?.takeIf { it.isNotBlank() }
                ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_ASSISTANT_NAME,
            ownerName = prefs[PreferencesKeys.AI_OWNER_NAME]?.takeIf { it.isNotBlank() }
                ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_OWNER_NAME,
            greetingEnabled = prefs[PreferencesKeys.AI_GREETING_ENABLED] ?: true,
            greetingTemplate = prefs[PreferencesKeys.AI_GREETING_TEMPLATE]?.takeIf { it.isNotBlank() }
                ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_GREETING_TEMPLATE,
            greetOnlyOnFirstContact = prefs[PreferencesKeys.AI_GREET_ONLY_FIRST_CONTACT] ?: true,
            greetingInactivityHours = (prefs[PreferencesKeys.AI_GREETING_INACTIVITY_HOURS] ?: 24).coerceIn(1, 720),
            handoffEnabled = prefs[PreferencesKeys.AI_HANDOFF_ENABLED] ?: true,
            handoffMessage = prefs[PreferencesKeys.AI_HANDOFF_MESSAGE]?.takeIf { it.isNotBlank() }
                ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE,
            handoffHumanKeywords = decodeStringList(
                prefs[PreferencesKeys.AI_HANDOFF_HUMAN_KEYWORDS],
                com.example.domain.ai.AiAssistantSettings.DEFAULT_HANDOFF_KEYWORDS
            ),
            handoffAutoResumeHours = (prefs[PreferencesKeys.AI_HANDOFF_AUTO_RESUME_HOURS] ?: 24).coerceIn(1, 720),
            handoffNotifyOnTransfer = prefs[PreferencesKeys.AI_HANDOFF_NOTIFY_ON_TRANSFER] ?: true
        )
    }

    suspend fun getAiAssistantSettingsSync(): com.example.domain.ai.AiAssistantSettings {
        return try {
            aiAssistantSettings.first()
        } catch (_: Exception) {
            com.example.domain.ai.AiAssistantSettings()
        }
    }

    suspend fun setAiTriggersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AI_TRIGGERS_ENABLED] = enabled }
    }

    suspend fun setAiAutoReplyOnNoMatch(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AI_AUTO_REPLY_ON_NO_MATCH] = enabled }
    }

    suspend fun setAiKnowledgeSpreadsheetUrls(urls: List<String>) {
        context.dataStore.edit {
            it[PreferencesKeys.AI_KNOWLEDGE_SPREADSHEET_URLS] = encodeSpreadsheetUrls(urls)
        }
    }

    suspend fun updateAiAssistantSettings(settings: com.example.domain.ai.AiAssistantSettings) {
        context.dataStore.edit {
            it[PreferencesKeys.AI_TRIGGERS_ENABLED] = settings.aiTriggersEnabled
            it[PreferencesKeys.AI_ENHANCE_TEXT_RULES] = settings.enhanceTextRulesWithAi
            it[PreferencesKeys.AI_AUTO_REPLY_ON_NO_MATCH] = settings.autoReplyOnNoMatch
            it[PreferencesKeys.AI_INCLUDE_RULES_CONTEXT] = settings.includeRulesContext
            it[PreferencesKeys.AI_REPLY_IN_GROUPS] = settings.replyInGroups
            it[PreferencesKeys.AI_TONE] = settings.tone.name
            it[PreferencesKeys.AI_SYSTEM_PROMPT] = settings.systemPrompt.trim()
            it[PreferencesKeys.AI_ADD_SIGNATURE] = settings.addAiSignature
            it[PreferencesKeys.AI_KNOWLEDGE_SPREADSHEET_URLS] = encodeSpreadsheetUrls(settings.knowledgeSpreadsheetUrls)
            it[PreferencesKeys.AI_ASSISTANT_NAME] = settings.assistantName.trim()
                .ifBlank { com.example.domain.ai.AiAssistantSettings.DEFAULT_ASSISTANT_NAME }
            it[PreferencesKeys.AI_OWNER_NAME] = settings.ownerName.trim()
                .ifBlank { com.example.domain.ai.AiAssistantSettings.DEFAULT_OWNER_NAME }
            it[PreferencesKeys.AI_GREETING_ENABLED] = settings.greetingEnabled
            it[PreferencesKeys.AI_GREETING_TEMPLATE] = settings.greetingTemplate.trim()
                .ifBlank { com.example.domain.ai.AiAssistantSettings.DEFAULT_GREETING_TEMPLATE }
            it[PreferencesKeys.AI_GREET_ONLY_FIRST_CONTACT] = settings.greetOnlyOnFirstContact
            it[PreferencesKeys.AI_GREETING_INACTIVITY_HOURS] = settings.greetingInactivityHours.coerceIn(1, 720)
            it[PreferencesKeys.AI_HANDOFF_ENABLED] = settings.handoffEnabled
            it[PreferencesKeys.AI_HANDOFF_MESSAGE] = settings.handoffMessage.trim()
                .ifBlank { com.example.domain.ai.AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE }
            it[PreferencesKeys.AI_HANDOFF_HUMAN_KEYWORDS] = encodeStringList(settings.handoffHumanKeywords)
            it[PreferencesKeys.AI_HANDOFF_AUTO_RESUME_HOURS] = settings.handoffAutoResumeHours.coerceIn(1, 720)
            it[PreferencesKeys.AI_HANDOFF_NOTIFY_ON_TRANSFER] = settings.handoffNotifyOnTransfer
        }
    }

    private fun decodeHandoffSessions(raw: String?): List<com.example.domain.handoff.HandoffSession> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val contact = obj.optString("contactIdentifier", "").trim()
                if (contact.isBlank()) return@mapNotNull null
                com.example.domain.handoff.HandoffSession(
                    contactIdentifier = contact,
                    displayName = obj.optString("displayName", contact),
                    conversationKey = obj.optString("conversationKey", contact),
                    startedAtMs = obj.optLong("startedAtMs", 0L),
                    lastMessageAtMs = obj.optLong("lastMessageAtMs", 0L),
                    reason = com.example.domain.handoff.HandoffReason.fromString(obj.optString("reason")),
                    lastMessageSnippet = obj.optString("lastMessageSnippet", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeHandoffSessions(sessions: List<com.example.domain.handoff.HandoffSession>): String {
        val arr = org.json.JSONArray()
        sessions.forEach { s ->
            arr.put(
                org.json.JSONObject().apply {
                    put("contactIdentifier", s.contactIdentifier)
                    put("displayName", s.displayName)
                    put("conversationKey", s.conversationKey)
                    put("startedAtMs", s.startedAtMs)
                    put("lastMessageAtMs", s.lastMessageAtMs)
                    put("reason", s.reason.name)
                    put("lastMessageSnippet", s.lastMessageSnippet)
                }
            )
        }
        return arr.toString()
    }

    suspend fun getActiveHandoffsSync(): List<com.example.domain.handoff.HandoffSession> {
        return try {
            val prefs = context.dataStore.data.first()
            decodeHandoffSessions(prefs[PreferencesKeys.HANDOFF_ACTIVE_SESSIONS])
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveHandoffSession(session: com.example.domain.handoff.HandoffSession) {
        context.dataStore.edit { prefs ->
            val current = decodeHandoffSessions(prefs[PreferencesKeys.HANDOFF_ACTIVE_SESSIONS]).toMutableList()
            current.removeAll { it.contactIdentifier.equals(session.contactIdentifier, ignoreCase = true) }
            current.add(0, session)
            prefs[PreferencesKeys.HANDOFF_ACTIVE_SESSIONS] = encodeHandoffSessions(current.take(200))
        }
    }

    suspend fun removeHandoffSession(contactIdentifier: String) {
        context.dataStore.edit { prefs ->
            val current = decodeHandoffSessions(prefs[PreferencesKeys.HANDOFF_ACTIVE_SESSIONS])
            val filtered = current.filterNot { it.contactIdentifier.equals(contactIdentifier, ignoreCase = true) }
            prefs[PreferencesKeys.HANDOFF_ACTIVE_SESSIONS] = encodeHandoffSessions(filtered)
        }
    }

    suspend fun getGreetingTimestampsSync(): Map<String, Long> {
        return try {
            val raw = context.dataStore.data.first()[PreferencesKeys.GREETING_TIMESTAMPS] ?: return emptyMap()
            val obj = org.json.JSONObject(raw)
            val result = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optLong(k, 0L)
                if (k.isNotBlank() && v > 0L) result[k] = v
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun saveGreetingTimestamp(contactKey: String, timestampMs: Long) {
        context.dataStore.edit { prefs ->
            val current = try {
                val raw = prefs[PreferencesKeys.GREETING_TIMESTAMPS]
                if (raw.isNullOrBlank()) mutableMapOf()
                else {
                    val obj = org.json.JSONObject(raw)
                    val map = mutableMapOf<String, Long>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        map[k] = obj.optLong(k, 0L)
                    }
                    map
                }
            } catch (_: Exception) {
                mutableMapOf()
            }
            current[contactKey.trim().lowercase()] = timestampMs
            // Mantém no máximo os 300 contatos mais recentes para evitar crescimento indefinido
            val trimmed = if (current.size > 300) {
                current.entries.sortedByDescending { it.value }.take(300).associate { it.key to it.value }
            } else {
                current
            }
            val out = org.json.JSONObject()
            trimmed.forEach { (k, v) -> out.put(k, v) }
            prefs[PreferencesKeys.GREETING_TIMESTAMPS] = out.toString()
        }
    }

    suspend fun resetToDefaults() {
        context.dataStore.edit {
            it[PreferencesKeys.AUTOMATION_ENABLED] = true
            it[PreferencesKeys.AUDIO_TRANSCRIPTION_ENABLED] = true
            it[PreferencesKeys.AUDIO_TRANSCRIPTION_LANGUAGE] = "Português (Brasil)"
            it[PreferencesKeys.LOG_MESSAGES] = true
            it[PreferencesKeys.LOG_REPLIES] = true
            it[PreferencesKeys.MAX_REPLIES_PER_HOUR] = Constants.DEFAULT_MAX_REPLIES_PER_HOUR
            it[PreferencesKeys.LIMIT_WINDOW_MINUTES] = 60
            it[PreferencesKeys.DEDUPLICATION_SECONDS] = Constants.DEFAULT_DEDUPLICATION_WINDOW_SECONDS
            it[PreferencesKeys.CONTACT_FILTER_MODE] = "ALL"
            it[PreferencesKeys.SHOW_STATUS_NOTIFICATION] = true
        }
    }
}
