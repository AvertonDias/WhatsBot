package com.example.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "automation_logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["action"])
    ]
)
data class AutomationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: String? = null,
    val ruleId: Long? = null,
    val action: String,
    val status: String,
    val details: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val error: String? = null
)
