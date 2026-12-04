package com.example.domain.model

data class MatchResult(
    val matched: Boolean,
    val rule: AutomationRule? = null,
    val matchedPattern: String? = null,
    val evaluatedRulesCount: Int = 0,
    val rejectionReasons: Map<String, String> = emptyMap()
)
