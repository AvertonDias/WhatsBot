package com.example.domain.engine

import com.example.domain.model.AutomationRule
import com.example.domain.model.IncomingMessage
import com.example.domain.model.MatchResult
import com.example.domain.model.MatchType
import com.example.utils.TextNormalizer

class RuleEngine(
    private val scheduleEngine: ScheduleEngine = ScheduleEngine()
) {

    /**
     * Evaluates a list of rules against the incoming message.
     * Rules must be evaluated in descending priority order.
     * The first rule that matches all criteria wins.
     */
    fun findMatchingRule(
        message: IncomingMessage,
        rules: List<AutomationRule>,
        nowTimestamp: Long = System.currentTimeMillis()
    ): MatchResult {
        val sortedRules = rules.sortedWith(
            compareByDescending<AutomationRule> { it.priority }
                .thenBy { it.id }
        )

        val rejectionReasons = mutableMapOf<String, String>()
        var evaluatedCount = 0

        val normalizedMessageText = TextNormalizer.normalize(message.text)
        val caseOnlyText = TextNormalizer.normalizeCaseOnly(message.text)

        for (rule in sortedRules) {
            evaluatedCount++

            if (!rule.enabled) {
                rejectionReasons[rule.name] = "Regra desativada"
                continue
            }

            // Check "Responder a": INDIVIDUALS (Indivíduos), GROUPS (Grupos), BOTH (Ambos)
            val allowsTarget = when (rule.recipientTarget.uppercase()) {
                "INDIVIDUALS", "INDIVIDUOS" -> !message.isGroup
                "GROUPS", "GRUPOS" -> message.isGroup
                "BOTH", "AMBOS" -> true
                else -> {
                    // Fallback to boolean flags for backward compatibility
                    if (message.isGroup) rule.applyToGroups else rule.applyToPrivate
                }
            }

            if (!allowsTarget) {
                rejectionReasons[rule.name] = if (message.isGroup) {
                    "Regra restrita a indivíduos"
                } else {
                    "Regra restrita a grupos"
                }
                continue
            }

            // Check "Ignorar nomes de contatos ou grupos" (Blacklist)
            val senderTargetName = (if (message.isGroup) message.conversationId else message.senderName) ?: ""
            if (rule.ignoredContacts.isNotBlank()) {
                val ignoredList = rule.ignoredContacts.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val isIgnored = matchesContactList(
                    contactName = senderTargetName,
                    list = ignoredList,
                    matchKind = rule.ignoredContactsType
                )
                if (isIgnored) {
                    rejectionReasons[rule.name] = "Contato/Grupo ignorado por regra (${rule.ignoredContacts})"
                    continue
                }
            }

            // Check "Nome de contatos ou grupos específicos" (Whitelist)
            if (rule.specificContacts.isNotBlank()) {
                val specificList = rule.specificContacts.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val isSpecified = matchesContactList(
                    contactName = senderTargetName,
                    list = specificList,
                    matchKind = rule.specificContactsType
                )
                if (!isSpecified) {
                    rejectionReasons[rule.name] = "Não está na lista de contatos/grupos específicos permitidos"
                    continue
                }
            }

            // Check schedule constraints
            if (!scheduleEngine.isRuleWithinSchedule(rule, nowTimestamp)) {
                rejectionReasons[rule.name] = "Fora do horário configurado (${rule.startTime} - ${rule.endTime})"
                continue
            }

            // Check patterns match
            val matchedPattern = matchRulePattern(
                rule = rule,
                normalizedMessageText = normalizedMessageText,
                caseOnlyText = caseOnlyText,
                rawText = message.text
            )

            if (matchedPattern != null) {
                return MatchResult(
                    matched = true,
                    rule = rule,
                    matchedPattern = matchedPattern,
                    evaluatedRulesCount = evaluatedCount,
                    rejectionReasons = rejectionReasons
                )
            } else {
                rejectionReasons[rule.name] = "Critério \"${rule.matchType.label}\" não satisfeito para a mensagem"
            }
        }

        return MatchResult(
            matched = false,
            rule = null,
            matchedPattern = null,
            evaluatedRulesCount = evaluatedCount,
            rejectionReasons = rejectionReasons
        )
    }

    private fun matchesContactList(
        contactName: String,
        list: List<String>,
        matchKind: String
    ): Boolean {
        val normTarget = TextNormalizer.normalize(contactName)
        val caseOnlyTarget = TextNormalizer.normalizeCaseOnly(contactName)

        val isEquals = matchKind.equals("EQUALS", ignoreCase = true) || 
                       matchKind.equals("IGUAL_A", ignoreCase = true) ||
                       matchKind.equals("IGUAL", ignoreCase = true)

        for (item in list) {
            val normItem = TextNormalizer.normalize(item)
            val caseOnlyItem = TextNormalizer.normalizeCaseOnly(item)
            if (normItem.isBlank()) continue

            if (isEquals) {
                if (normTarget == normItem || caseOnlyTarget == caseOnlyItem) {
                    return true
                }
            } else {
                // CONTAINS
                if (normTarget.contains(normItem) || caseOnlyTarget.contains(caseOnlyItem)) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Matches patterns of the rule against the incoming message text according to MatchType.
     * Returns the matched pattern descriptor string if matched, or null otherwise.
     */
    fun matchRulePattern(
        rule: AutomationRule,
        normalizedMessageText: String,
        caseOnlyText: String,
        rawText: String
    ): String? {
        when (rule.matchType) {
            // 1. ALL: Matches any incoming non-blank message
            MatchType.ALL -> {
                return if (rawText.isNotBlank()) "Todos (Catch-all)" else null
            }

            // 2. WELCOME_MESSAGE: Catch-all greeting/first message
            MatchType.WELCOME_MESSAGE -> {
                if (rule.patterns.isEmpty()) {
                    return if (rawText.isNotBlank()) "Boas-vindas" else null
                }
                // If patterns specified, check if message matches or if empty
                for (rawPattern in rule.patterns) {
                    val normPat = TextNormalizer.normalize(rawPattern)
                    if (normPat.isNotBlank() && normalizedMessageText.contains(normPat)) {
                        return rawPattern
                    }
                }
                return if (rawText.isNotBlank()) "Boas-vindas" else null
            }

            // 3. NOT_MATCH: Inverted match (activates when none of the patterns are present)
            MatchType.NOT_MATCH -> {
                if (rule.patterns.isEmpty()) return null
                val anyMatched = rule.patterns.any { pattern ->
                    val normPat = TextNormalizer.normalize(pattern)
                    normPat.isNotBlank() && (normalizedMessageText.contains(normPat) || rawText.contains(pattern, ignoreCase = true))
                }
                return if (!anyMatched && rawText.isNotBlank()) {
                    "Não corresponde (${rule.patterns.joinToString(", ")})"
                } else {
                    null
                }
            }

            // Other match types require testing each pattern individually
            else -> {
                if (rule.patterns.isEmpty()) return null

                for (rawPattern in rule.patterns) {
                    val matched = evaluateSinglePattern(
                        matchType = rule.matchType,
                        rawPattern = rawPattern,
                        normalizedMessageText = normalizedMessageText,
                        caseOnlyText = caseOnlyText,
                        rawText = rawText
                    )
                    if (matched) {
                        return rawPattern
                    }
                }
                return null
            }
        }
    }

    private fun evaluateSinglePattern(
        matchType: MatchType,
        rawPattern: String,
        normalizedMessageText: String,
        caseOnlyText: String,
        rawText: String
    ): Boolean {
        val normalizedPattern = TextNormalizer.normalize(rawPattern)
        val caseOnlyPattern = TextNormalizer.normalizeCaseOnly(rawPattern)

        return when (matchType) {
            MatchType.EXACT -> {
                normalizedMessageText == normalizedPattern
            }

            MatchType.CONTAINS -> {
                if (rawPattern.startsWith("(?") || rawPattern.contains(".*") || rawPattern.contains("\\s*")) {
                    try {
                        Regex(rawPattern.trim()).containsMatchIn(rawText) ||
                                Regex(rawPattern.trim()).containsMatchIn(normalizedMessageText)
                    } catch (_: Exception) {
                        normalizedPattern.isNotBlank() && normalizedMessageText.contains(normalizedPattern)
                    }
                } else {
                    normalizedPattern.isNotBlank() && normalizedMessageText.contains(normalizedPattern)
                }
            }

            MatchType.STARTS_WITH -> {
                normalizedPattern.isNotBlank() && normalizedMessageText.startsWith(normalizedPattern)
            }

            MatchType.ENDS_WITH -> {
                normalizedPattern.isNotBlank() && normalizedMessageText.endsWith(normalizedPattern)
            }

            MatchType.IGNORE_CASE -> {
                // Exact match ignoring case and accent differences
                normalizedMessageText == normalizedPattern || caseOnlyText == caseOnlyPattern
            }

            MatchType.SIMILARITY -> {
                // Fuzzy matching: threshold of 75% similarity or minimum distance
                if (normalizedPattern.isBlank() || normalizedMessageText.isBlank()) return false
                val ratioNormalized = TextNormalizer.similarityRatio(normalizedMessageText, normalizedPattern)
                val ratioRaw = TextNormalizer.similarityRatio(caseOnlyText, caseOnlyPattern)
                val bestRatio = maxOf(ratioNormalized, ratioRaw)

                // High similarity ratio OR close distance for short words
                bestRatio >= 0.75 || (normalizedPattern.length >= 4 && TextNormalizer.levenshteinDistance(normalizedMessageText, normalizedPattern) <= 1)
            }

            MatchType.PATTERN_MATCH -> {
                // Wildcards * and ? matching
                TextNormalizer.wildcardMatches(rawPattern.trim(), rawText.trim()) ||
                    TextNormalizer.wildcardMatches(normalizedPattern, normalizedMessageText)
            }

            MatchType.CONTAINS_WORD -> {
                // Must match whole word boundary
                if (normalizedPattern.isBlank()) return false
                val regexBoundary = Regex("\\b${Regex.escape(normalizedPattern)}\\b", RegexOption.IGNORE_CASE)
                regexBoundary.containsMatchIn(normalizedMessageText) ||
                    Regex("\\b${Regex.escape(caseOnlyPattern)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(caseOnlyText)
            }

            MatchType.REGEX -> {
                try {
                    val regex = Regex(rawPattern.trim(), RegexOption.IGNORE_CASE)
                    regex.containsMatchIn(rawText) || regex.containsMatchIn(normalizedMessageText)
                } catch (_: Exception) {
                    false
                }
            }

            MatchType.ALL,
            MatchType.WELCOME_MESSAGE,
            MatchType.NOT_MATCH -> false // Handled in matchRulePattern
        }
    }
}
