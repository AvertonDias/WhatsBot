package com.example.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.automation.HandoffNotifier
import com.example.automation.NotificationListener
import com.example.domain.handoff.HandoffSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val ruleRepository = app.ruleRepository
    private val messageRepository = app.messageRepository
    private val settingsRepository = app.settingsRepository

    val isAutomationEnabled: StateFlow<Boolean> = settingsRepository.isAutomationEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val activeRulesCount: StateFlow<Int> = ruleRepository.getActiveRulesCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayIncomingCount: StateFlow<Int> = messageRepository.getTodayIncomingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayOutgoingCount: StateFlow<Int> = messageRepository.getTodayOutgoingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayNoMatchCount: StateFlow<Int> = messageRepository.getTodayNoMatchCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val isServiceConnected: StateFlow<Boolean> = app.isServiceConnected

    val activeHandoffs: StateFlow<List<HandoffSession>> = app.handoffManager.activeHandoffs

    val currentUser: StateFlow<com.example.domain.auth.AuthUser?> = app.authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val aiAssistantSettings: StateFlow<com.example.domain.ai.AiAssistantSettings> =
        settingsRepository.aiAssistantSettings
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.domain.ai.AiAssistantSettings())

    private val _isPermissionGranted = MutableStateFlow(false)
    val isPermissionGranted = _isPermissionGranted.asStateFlow()

    init {
        refreshPermissionState()
        refreshHandoffs()
    }

    fun refreshPermissionState() {
        _isPermissionGranted.value = NotificationListener.isNotificationAccessGranted(getApplication())
    }

    fun refreshHandoffs() {
        viewModelScope.launch {
            val aiSettings = settingsRepository.getAiAssistantSettingsSync()
            app.handoffManager.purgeExpired(
                autoResumeHours = aiSettings.handoffAutoResumeHours,
                onExpired = { expired ->
                    HandoffNotifier.cancelNotification(app, expired.contactIdentifier)
                    messageRepository.logAction(
                        action = "HANDOFF_ENDED",
                        status = "EXPIRADO",
                        details = "Atendimento humano expirado automaticamente após ${aiSettings.handoffAutoResumeHours}h para ${expired.displayName}."
                    )
                }
            )
        }
    }

    fun toggleAutomation(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutomationEnabled(enabled)
        }
    }

    fun toggleAiAssistant(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAiTriggersEnabled(enabled)
        }
    }
}
