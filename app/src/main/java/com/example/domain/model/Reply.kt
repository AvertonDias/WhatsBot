package com.example.domain.model

data class Reply(
    val text: String,
    val delayMs: Long,
    val followUpText: String? = null,
    val followUpDelayMs: Long = 2000L
)
