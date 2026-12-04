package com.example.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val settingsRepository = app.settingsRepository
    private val ruleRepository = app.ruleRepository
    private val messageRepository = app.messageRepository

    val isAutomationEnabled: StateFlow<Boolean> = settingsRepository.isAutomationEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isLogMessagesEnabled: StateFlow<Boolean> = settingsRepository.isLogMessagesEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isLogRepliesEnabled: StateFlow<Boolean> = settingsRepository.isLogRepliesEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isAudioTranscriptionEnabled: StateFlow<Boolean> = settingsRepository.isAudioTranscriptionEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val audioTranscriptionLanguage: StateFlow<String> = settingsRepository.audioTranscriptionLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Português (Brasil)")

    val maxRepliesPerHour: StateFlow<Int> = settingsRepository.maxRepliesPerHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 5)

    val limitWindowMinutes: StateFlow<Int> = settingsRepository.limitWindowMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 60)

    val deduplicationSeconds: StateFlow<Int> = settingsRepository.deduplicationSeconds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 30)

    val tuyaSettings: StateFlow<com.example.domain.tuya.TuyaSettings> = settingsRepository.tuyaSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.domain.tuya.TuyaSettings())

    val inactivitySettings: StateFlow<com.example.domain.model.InactivitySettings> = settingsRepository.inactivitySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.domain.model.InactivitySettings())

    val batteryStatus: StateFlow<com.example.automation.BatteryStatusInfo> = app.batteryTuyaManager.currentBatteryStatus

    val currentUser: StateFlow<com.example.domain.auth.AuthUser?> = app.authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    suspend fun syncBackupToCloud(): com.example.data.repository.SyncResult {
        return app.firestoreSyncRepository.backupToCloud()
    }

    suspend fun restoreBackupFromCloud(): com.example.data.repository.SyncResult {
        return app.firestoreSyncRepository.restoreFromCloud()
    }

    fun signOut() {
        viewModelScope.launch {
            app.authRepository.signOut()
        }
    }

    fun saveTuyaSettings(
        enabled: Boolean,
        clientId: String,
        clientSecret: String,
        deviceId: String,
        region: String,
        enableAutoTurnOn: Boolean,
        minBattery: Int,
        enableAutoTurnOff: Boolean,
        maxBattery: Int,
        useBackendProxy: Boolean = false,
        backendUrl: String = "",
        backendAuthToken: String = ""
    ) {
        viewModelScope.launch {
            settingsRepository.updateTuyaSettings(
                enabled = enabled,
                clientId = clientId,
                clientSecret = clientSecret,
                deviceId = deviceId,
                region = region,
                enableAutoTurnOn = enableAutoTurnOn,
                minBattery = minBattery,
                enableAutoTurnOff = enableAutoTurnOff,
                maxBattery = maxBattery,
                useBackendProxy = useBackendProxy,
                backendUrl = backendUrl,
                backendAuthToken = backendAuthToken
            )
        }
    }

    suspend fun testTuyaDevice(): com.example.domain.tuya.TuyaResult<Boolean?> {
        return app.batteryTuyaManager.testConnection()
    }

    suspend fun toggleTuyaDevicePower(turnOn: Boolean): com.example.domain.tuya.TuyaResult<Boolean> {
        return app.batteryTuyaManager.executeManualToggle(turnOn)
    }

    fun saveInactivitySettings(
        enabled: Boolean,
        checkTimeMinutes: Int,
        checkMessage: String,
        closeTimeMinutes: Int,
        closeMessage: String
    ) {
        viewModelScope.launch {
            settingsRepository.updateInactivitySettings(
                enabled = enabled,
                checkTimeMinutes = checkTimeMinutes,
                checkMessage = checkMessage,
                closeTimeMinutes = closeTimeMinutes,
                closeMessage = closeMessage
            )
        }
    }

    fun setAutomationEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutomationEnabled(enabled) }
    }

    fun setLogMessagesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLogMessagesEnabled(enabled) }
    }

    fun setLogRepliesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLogRepliesEnabled(enabled) }
    }

    fun setAudioTranscriptionEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAudioTranscriptionEnabled(enabled) }
    }

    fun setAudioTranscriptionLanguage(language: String) {
        viewModelScope.launch { settingsRepository.setAudioTranscriptionLanguage(language) }
    }

    fun setMaxRepliesPerHour(max: Int) {
        viewModelScope.launch { settingsRepository.setMaxRepliesPerHour(max) }
    }

    fun setLimitWindowMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepository.setLimitWindowMinutes(minutes) }
    }

    fun setDeduplicationSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setDeduplicationSeconds(seconds) }
    }

    suspend fun exportRulesToJson(): String {
        return ruleRepository.exportRulesToJson()
    }

    suspend fun importRulesFromJson(json: String): Result<Int> {
        return ruleRepository.importRulesFromJson(json)
    }

    suspend fun exportBackupToUri(uri: android.net.Uri): Result<Unit> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val json = ruleRepository.exportRulesToJson()
            app.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(json.toByteArray(Charsets.UTF_8))
                outputStream.flush()
            } ?: return@withContext Result.failure(Exception("Não foi possível abrir o arquivo para gravação."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackupFromUri(uri: android.net.Uri): Result<Int> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val content = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext Result.failure(Exception("Não foi possível ler o arquivo selecionado."))
            ruleRepository.importRulesFromJson(content)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createShareBackupIntent(): android.content.Intent = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val json = ruleRepository.exportRulesToJson()
        val backupDir = java.io.File(app.cacheDir, "backups")
        if (!backupDir.exists()) backupDir.mkdirs()
        val backupFile = java.io.File(backupDir, "whatsbot_backup.json")
        backupFile.writeText(json, Charsets.UTF_8)

        val fileUri = androidx.core.content.FileProvider.getUriForFile(
            app,
            "${app.packageName}.fileprovider",
            backupFile
        )

        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(android.content.Intent.EXTRA_STREAM, fileUri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Backup WhatsBot - Regras e Configurações")
            putExtra(android.content.Intent.EXTRA_TEXT, "Arquivo de backup das regras do WhatsBot para Google Drive.")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            messageRepository.clearAllMessages()
            messageRepository.clearAllLogs()
        }
    }
}
