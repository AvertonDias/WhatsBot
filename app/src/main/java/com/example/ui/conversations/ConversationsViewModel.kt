package com.example.ui.conversations

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.data.entity.MessageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ConversationsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val messageRepository = app.messageRepository

    val recentConversations: StateFlow<List<MessageEntity>> = messageRepository.getRecentConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getMessagesForConversation(conversationId: String): Flow<List<MessageEntity>> {
        return messageRepository.getMessagesForConversation(conversationId)
    }
}
