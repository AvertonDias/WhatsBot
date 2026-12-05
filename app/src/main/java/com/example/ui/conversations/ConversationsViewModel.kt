package com.example.ui.conversations

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.automation.HandoffNotifier
import com.example.data.entity.MessageEntity
import com.example.domain.ai.AiUiState
import com.example.domain.handoff.HandoffSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ConversationsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val messageRepository = app.messageRepository
    private val settingsRepository = app.settingsRepository
    private val ruleRepository = app.ruleRepository

    val recentConversations: StateFlow<List<MessageEntity>> = messageRepository.getRecentConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeHandoffs: StateFlow<List<HandoffSession>> = app.handoffManager.activeHandoffs

    private val _aiSuggestionState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiSuggestionState: StateFlow<AiUiState> = _aiSuggestionState.asStateFlow()
    private var aiSuggestionJob: Job? = null

    init {
        purgeExpiredHandoffs()
    }

    fun purgeExpiredHandoffs() {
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

    fun resumeBot(contactIdentifier: String) {
        viewModelScope.launch {
            app.messageEngine.resumeHandoff(contactIdentifier)
        }
    }

    fun getMessagesForConversation(conversationId: String): Flow<List<MessageEntity>> {
        return messageRepository.getMessagesForConversation(conversationId)
    }

    fun suggestReplyWithAi(
        contactName: String,
        messages: List<MessageEntity>,
        extraInstruction: String = ""
    ) {
        aiSuggestionJob?.cancel()
        aiSuggestionJob = viewModelScope.launch {
            val settings = settingsRepository.getAiAssistantSettingsSync()
            val rules = ruleRepository.getEnabledRulesSync()
            app.aiReplyService.streamConversationSuggestion(
                contactName = contactName,
                messages = messages,
                extraInstruction = extraInstruction,
                settings = settings,
                activeRules = rules
            ).collect { state ->
                _aiSuggestionState.value = state
            }
        }
    }

    fun clearAiSuggestion() {
        aiSuggestionJob?.cancel()
        _aiSuggestionState.value = AiUiState.Idle
    }
}
