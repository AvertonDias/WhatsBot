package com.example.domain.model

data class IncomingMessage(
    val id: String,
    val packageName: String,
    val senderName: String?,
    val senderPhone: String? = null,
    val conversationId: String?,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isGroup: Boolean = false,
    val rawNotificationKey: String? = null,
    val isVoiceNote: Boolean = false,
    val transcribedFromAudio: Boolean = false,
    val originalAudioLabel: String? = null
)
