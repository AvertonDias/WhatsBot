package com.example.domain.model

sealed class SendResult {
    data object Success : SendResult()
    data class Error(val reason: String) : SendResult()
}
