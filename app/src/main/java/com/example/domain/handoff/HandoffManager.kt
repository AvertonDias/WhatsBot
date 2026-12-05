package com.example.domain.handoff

import com.example.data.repository.SettingsRepository
import com.example.domain.ai.AiAssistantSettings
import com.example.utils.TextNormalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Gerencia as conversas em atendimento humano (pausadas para o bot) em memória e no DataStore.
 */
class HandoffManager(
    private val settingsRepository: SettingsRepository? = null
) {
    private val sessionsByKey = ConcurrentHashMap<String, HandoffSession>()
    private val _activeHandoffs = MutableStateFlow<List<HandoffSession>>(emptyList())
    val activeHandoffs: StateFlow<List<HandoffSession>> = _activeHandoffs.asStateFlow()

    private fun normalizeKey(contactIdentifier: String): String {
        return contactIdentifier.trim().lowercase()
    }

    private fun refreshStateFlow() {
        _activeHandoffs.value = sessionsByKey.values
            .sortedByDescending { it.lastMessageAtMs }
            .toList()
    }

    /**
     * Carrega as transferências persistidas ao abrir o app.
     */
    suspend fun loadPersistedSessions(
        autoResumeHours: Int = 24,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val repo = settingsRepository ?: return
        val persisted = try {
            repo.getActiveHandoffsSync()
        } catch (_: Exception) {
            emptyList()
        }
        sessionsByKey.clear()
        val expirationMs = autoResumeHours.coerceAtLeast(1) * 3_600_000L
        for (session in persisted) {
            if (nowMs - session.startedAtMs < expirationMs) {
                sessionsByKey[normalizeKey(session.contactIdentifier)] = session
            } else {
                try {
                    repo.removeHandoffSession(session.contactIdentifier)
                } catch (_: Exception) {}
            }
        }
        refreshStateFlow()
    }

    /**
     * Verifica se a mensagem contém pedido explícito para falar com humano ou com o responsável configurado.
     */
    fun matchesExplicitHumanRequest(
        messageText: String,
        settings: AiAssistantSettings
    ): Boolean {
        val normalizedMsg = TextNormalizer.normalize(messageText)
        if (normalizedMsg.isBlank()) return false

        val resolvedOwner = settings.ownerName.trim().ifBlank { AiAssistantSettings.DEFAULT_OWNER_NAME }
        val normalizedOwner = TextNormalizer.normalize(resolvedOwner)

        val candidates = buildList {
            settings.handoffHumanKeywords.forEach { rawKw ->
                val withOwner = rawKw
                    .replace(Regex("#Nome_Responsavel\\b", RegexOption.IGNORE_CASE), resolvedOwner)
                    .replace(Regex("\\{nome_responsavel\\}", RegexOption.IGNORE_CASE), resolvedOwner)
                val normalizedKw = TextNormalizer.normalize(withOwner)
                if (normalizedKw.isNotBlank()) add(normalizedKw)
            }
            // Variações dinâmicas caso o nome do responsável seja personalizado
            if (normalizedOwner.isNotBlank()) {
                add("falar com o $normalizedOwner")
                add("falar com a $normalizedOwner")
                add("falar com $normalizedOwner")
                add("chama o $normalizedOwner")
                add("chamar o $normalizedOwner")
                add("cade o $normalizedOwner")
            }
        }.distinct()

        return candidates.any { phrase ->
            containsPhrase(normalizedMsg, phrase)
        }
    }

    private fun containsPhrase(normalizedText: String, normalizedPhrase: String): Boolean {
        if (normalizedPhrase.isBlank()) return false
        if (normalizedText == normalizedPhrase) return true
        // Verifica limites de palavra para evitar falsos positivos dentro de palavras maiores
        val pattern = Regex("(^|\\s)${Regex.escape(normalizedPhrase)}(\\s|$)")
        return pattern.containsMatchIn(normalizedText) || normalizedText.contains(normalizedPhrase)
    }

    suspend fun startHandoff(
        contactIdentifier: String,
        displayName: String,
        conversationKey: String,
        reason: HandoffReason,
        messageText: String,
        nowMs: Long = System.currentTimeMillis()
    ): HandoffSession {
        val cleanSnippet = messageText.trim().replace(Regex("\\s+"), " ").take(120)
        val session = HandoffSession(
            contactIdentifier = contactIdentifier,
            displayName = displayName.ifBlank { contactIdentifier },
            conversationKey = conversationKey.ifBlank { contactIdentifier },
            startedAtMs = nowMs,
            lastMessageAtMs = nowMs,
            reason = reason,
            lastMessageSnippet = cleanSnippet
        )
        sessionsByKey[normalizeKey(contactIdentifier)] = session
        refreshStateFlow()
        try {
            settingsRepository?.saveHandoffSession(session)
        } catch (_: Exception) {}
        return session
    }

    suspend fun isHandoffActive(
        contactIdentifier: String,
        autoResumeHours: Int,
        nowMs: Long = System.currentTimeMillis(),
        onExpired: (suspend (HandoffSession) -> Unit)? = null
    ): Boolean {
        val key = normalizeKey(contactIdentifier)
        val session = sessionsByKey[key] ?: return false
        val expirationMs = autoResumeHours.coerceAtLeast(1) * 3_600_000L
        if (nowMs - session.startedAtMs >= expirationMs) {
            sessionsByKey.remove(key)
            refreshStateFlow()
            try {
                settingsRepository?.removeHandoffSession(session.contactIdentifier)
            } catch (_: Exception) {}
            onExpired?.invoke(session)
            return false
        }
        return true
    }

    suspend fun recordPausedMessage(
        contactIdentifier: String,
        messageText: String,
        nowMs: Long = System.currentTimeMillis()
    ): HandoffSession? {
        val key = normalizeKey(contactIdentifier)
        val existing = sessionsByKey[key] ?: return null
        val updated = existing.copy(
            lastMessageAtMs = nowMs,
            lastMessageSnippet = messageText.trim().replace(Regex("\\s+"), " ").take(120)
        )
        sessionsByKey[key] = updated
        refreshStateFlow()
        try {
            settingsRepository?.saveHandoffSession(updated)
        } catch (_: Exception) {}
        return updated
    }

    suspend fun resumeBot(contactIdentifier: String): HandoffSession? {
        val key = normalizeKey(contactIdentifier)
        val removed = sessionsByKey.remove(key)
            ?: sessionsByKey.values.firstOrNull {
                normalizeKey(it.conversationKey) == key || normalizeKey(it.displayName) == key
            }?.also { found ->
                sessionsByKey.remove(normalizeKey(found.contactIdentifier))
            }
        refreshStateFlow()
        if (removed != null) {
            try {
                settingsRepository?.removeHandoffSession(removed.contactIdentifier)
            } catch (_: Exception) {}
        }
        return removed
    }

    suspend fun purgeExpired(
        autoResumeHours: Int,
        nowMs: Long = System.currentTimeMillis(),
        onExpired: (suspend (HandoffSession) -> Unit)? = null
    ): List<HandoffSession> {
        val expirationMs = autoResumeHours.coerceAtLeast(1) * 3_600_000L
        val expiredList = sessionsByKey.values.filter { nowMs - it.startedAtMs >= expirationMs }
        if (expiredList.isEmpty()) return emptyList()
        for (session in expiredList) {
            sessionsByKey.remove(normalizeKey(session.contactIdentifier))
            try {
                settingsRepository?.removeHandoffSession(session.contactIdentifier)
            } catch (_: Exception) {}
            onExpired?.invoke(session)
        }
        refreshStateFlow()
        return expiredList
    }

    fun getActiveSessionFor(contactOrConversation: String): HandoffSession? {
        val key = normalizeKey(contactOrConversation)
        return sessionsByKey[key] ?: sessionsByKey.values.firstOrNull {
            normalizeKey(it.conversationKey) == key || normalizeKey(it.displayName) == key
        }
    }
}
