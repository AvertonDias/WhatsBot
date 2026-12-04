package com.example.domain.spreadsheet

data class MemberRecord(
    val lastName: String,
    val firstName: String,
    val pin: String,
    val phone: String,
    val congregacaoId: String = "ABC123",
    val pinCongregacao: String = "789456"
) {
    val fullName: String get() = "$firstName $lastName".trim()
}
