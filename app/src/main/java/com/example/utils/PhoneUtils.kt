package com.example.utils

object PhoneUtils {
    /**
     * Extracts digits and returns clean phone if valid, or null if it's not a real phone.
     */
    fun cleanPhoneNumber(phone: String?): String? {
        if (phone.isNullOrBlank()) return null
        val digits = phone.filter { it.isDigit() || it == '+' }
        return if (digits.length >= 8) digits else null
    }
}
