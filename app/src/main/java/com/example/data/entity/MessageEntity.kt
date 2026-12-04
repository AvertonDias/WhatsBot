package com.example.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["conversationId"]),
        Index(value = ["timestamp"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val externalId: String? = null,
    val conversationId: String,
    val senderName: String?,
    val senderPhone: String?,
    val text: String,
    val direction: String, // "INCOMING" or "OUTGOING"
    val timestamp: Long = System.currentTimeMillis(),
    val processed: Boolean = false,
    val ruleId: Long? = null,
    val isGroup: Boolean = false
)
