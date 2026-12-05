package com.example.domain.auth

data class AuthUser(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val isEmailVerified: Boolean = false,
    val provider: String = "email" // "email", "google", "guest"
) {
    val initials: String
        get() {
            if (!displayName.isNullOrBlank()) {
                val parts = displayName.trim().split(" ")
                return if (parts.size >= 2) {
                    "${parts[0].firstOrNull()?.uppercaseChar() ?: ""}${parts[1].firstOrNull()?.uppercaseChar() ?: ""}"
                } else {
                    "${displayName.firstOrNull()?.uppercaseChar() ?: "U"}"
                }
            }
            if (!email.isNullOrBlank()) {
                return "${email.first().uppercaseChar()}"
            }
            return "U"
        }
}

sealed class AuthResult {
    data class Success(val user: AuthUser, val message: String? = null) : AuthResult()
    data object Cancelled : AuthResult()
    data class Error(val message: String) : AuthResult()
}
