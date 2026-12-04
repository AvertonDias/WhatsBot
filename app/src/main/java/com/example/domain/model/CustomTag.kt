package com.example.domain.model

data class CustomTag(
    val id: String = java.util.UUID.randomUUID().toString(),
    val tag: String,
    val message: String
)
