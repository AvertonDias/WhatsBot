package com.example.utils

import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object TextNormalizer {

    /**
     * Normalizes a text string:
     * - Trims whitespace
     * - Collapses internal consecutive whitespace to single space
     * - Converts to lowercase
     * - Removes diacritics / accents (e.g. "Olá" -> "ola", "Preço" -> "preco")
     */
    fun normalize(text: String?): String {
        if (text.isNullOrBlank()) return ""
        
        val trimmed = text.trim().replace(Regex("\\s+"), " ")
        val lower = trimmed.lowercase(Locale.getDefault())
        
        // Strip accents
        val nfd = Normalizer.normalize(lower, Normalizer.Form.NFD)
        val withoutAccents = nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

        // Remove punctuation marks to facilitate natural conversation matching
        return withoutAccents.replace(Regex("[\\p{Punct}]"), " ").trim().replace(Regex("\\s+"), " ")
    }

    /**
     * Converts to lowercase and normalizes spaces while preserving characters.
     */
    fun normalizeCaseOnly(text: String?): String {
        if (text.isNullOrBlank()) return ""
        return text.trim().lowercase(Locale.getDefault()).replace(Regex("\\s+"), " ")
    }

    /**
     * Cleans up text while keeping original casing and accents intact (for UI logs).
     */
    fun cleanRawText(text: String?): String {
        if (text.isNullOrBlank()) return ""
        return text.trim().replace(Regex("\\s+"), " ")
    }

    /**
     * Calculates Levenshtein Distance between two strings.
     */
    fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[s1.length][s2.length]
    }

    /**
     * Calculates similarity ratio from 0.0 to 1.0 (1.0 = identical).
     */
    fun similarityRatio(s1: String, s2: String): Double {
        val maxLen = max(s1.length, s2.length)
        if (maxLen == 0) return 1.0
        val dist = levenshteinDistance(s1, s2)
        return (maxLen - dist).toDouble() / maxLen.toDouble()
    }

    /**
     * Checks if a wildcard glob pattern (using * and ?) matches the text.
     */
    fun wildcardMatches(pattern: String, text: String): Boolean {
        val regexString = buildString {
            append("^")
            for (ch in pattern) {
                when (ch) {
                    '*' -> append(".*")
                    '?' -> append(".")
                    else -> append(Regex.escape(ch.toString()))
                }
            }
            append("$")
        }
        return try {
            Regex(regexString, RegexOption.IGNORE_CASE).matches(text)
        } catch (_: Exception) {
            false
        }
    }
}
