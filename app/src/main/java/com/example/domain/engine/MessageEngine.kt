package com.example.domain.engine

import com.example.automation.HandoffNotifier
import com.example.automation.ReplyScheduler
import com.example.data.entity.MessageEntity
import com.example.data.repository.ContactRepository
import com.example.data.repository.MessageRepository
import com.example.data.repository.RuleRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.ai.AiAssistantSettings
import com.example.domain.ai.AiReplyService
import com.example.domain.audio.AudioTranscriptionService
import com.example.domain.audio.WhatsAppVoiceNoteResolver
import com.example.domain.flow.CodeFlowManager
import com.example.domain.handoff.HandoffManager
import com.example.domain.handoff.HandoffReason
import com.example.domain.menu.MenuSessionManager
import com.example.domain.model.AutomationRule
import com.example.domain.model.IncomingMessage
import com.example.domain.model.MatchResult
import com.example.domain.model.MenuDefinition
import com.example.domain.model.Reply
import com.example.domain.model.SendResult
import com.example.utils.VariableResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

data class SimulationResult(
    val matchResult: MatchResult,
    val generatedReply: Reply?,
    val wouldSend: Boolean,
    val note: String,
    val isAudioTranscribed: Boolean = false,
    val transcribedText: String? = null,
    val isAiGenerated: Boolean = false,
    val aiError: String? = null
)

class MessageEngine(
    private val ruleRepository: RuleRepository,
    private val messageRepository: MessageRepository,
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository,
    private val antiLoopEngine: AntiLoopEngine,
    private val ruleEngine: RuleEngine,
    private val responseEngine: ResponseEngine,
    private val replyScheduler: ReplyScheduler,
    private val audioTranscriptionService: AudioTranscriptionService? = null,
    val menuSessionManager: MenuSessionManager = MenuSessionManager(),
    val codeFlowManager: CodeFlowManager = CodeFlowManager(),
    private val context: android.content.Context? = null,
    private val aiReplyService: AiReplyService? = null,
    private val voiceNoteResolver: WhatsAppVoiceNoteResolver = WhatsAppVoiceNoteResolver(),
    val handoffManager: HandoffManager = HandoffManager(settingsRepository)
) {

    private data class PendingSpreadsheetChoice(
        val rule: AutomationRule,
        val originalMessage: IncomingMessage,
        val candidates: List<com.example.domain.spreadsheet.SpreadsheetLookupResult>,
        val timestamp: Long
    )

    private val inactivityScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val inactivityJobs = ConcurrentHashMap<String, Job>()
    private val lastIncomingMessages = ConcurrentHashMap<String, IncomingMessage>()
    private val pendingSpreadsheetChoices = ConcurrentHashMap<String, PendingSpreadsheetChoice>()
    private val inMemoryHistory = ConcurrentHashMap<String, ArrayDeque<MessageEntity>>()
    private val lastGreetingTimestamps = ConcurrentHashMap<String, Long>()
    @Volatile
    private var greetingTimestampsLoaded = false

    companion object {
        private const val MAX_IN_MEMORY_HISTORY_PER_CONVERSATION = 20
        private const val MAX_IN_MEMORY_CONVERSATIONS = 200
        private const val RECENT_HISTORY_WINDOW = 12
    }

    private fun resolveConvKey(message: IncomingMessage): String {
        return message.conversationId ?: message.senderName ?: "unknown"
    }

    internal fun recordInMemoryMessage(convKey: String, entity: MessageEntity) {
        if (inMemoryHistory.size >= MAX_IN_MEMORY_CONVERSATIONS && !inMemoryHistory.containsKey(convKey)) {
            val oldestKey = inMemoryHistory.entries
                .minByOrNull { (_, queue) -> synchronized(queue) { queue.lastOrNull()?.timestamp ?: 0L } }
                ?.key
            if (oldestKey != null) {
                inMemoryHistory.remove(oldestKey)
            }
        }
        val queue = inMemoryHistory.getOrPut(convKey) { ArrayDeque() }
        synchronized(queue) {
            val isDup = queue.any {
                it.direction == entity.direction &&
                    it.text.trim() == entity.text.trim() &&
                    kotlin.math.abs(it.timestamp - entity.timestamp) <= 2000L
            }
            if (!isDup) {
                queue.addLast(entity)
                while (queue.size > MAX_IN_MEMORY_HISTORY_PER_CONVERSATION) {
                    queue.removeFirst()
                }
            }
        }
    }

    internal fun getInMemoryHistorySnapshot(convKey: String): List<MessageEntity> {
        val queue = inMemoryHistory[convKey] ?: return emptyList()
        return synchronized(queue) { queue.toList() }
    }

    internal suspend fun buildRecentHistory(
        convKey: String,
        currentMessage: IncomingMessage? = null
    ): List<MessageEntity> {
        val dbMessages = try {
            messageRepository.getMessagesForConversation(convKey).first()
        } catch (_: Exception) {
            emptyList()
        }
        val memMessages = getInMemoryHistorySnapshot(convKey)

        val combined = LinkedHashMap<String, MessageEntity>()
        (dbMessages + memMessages).forEach { msg ->
            if (currentMessage != null && msg.direction == "INCOMING") {
                val isCurrent = (!msg.externalId.isNullOrBlank() && msg.externalId == currentMessage.id) ||
                    (msg.text.trim() == currentMessage.text.trim() &&
                        kotlin.math.abs(msg.timestamp - currentMessage.timestamp) <= 2000L)
                if (isCurrent) return@forEach
            }
            val dedupKey = "${msg.direction}|${msg.text.trim()}|${msg.timestamp / 3000L}"
            combined[dedupKey] = msg
        }

        return combined.values
            .sortedBy { it.timestamp }
            .takeLast(RECENT_HISTORY_WINDOW)
    }

    private suspend fun loadRelevantOldMessages(
        convKey: String,
        message: IncomingMessage,
        recentHistory: List<MessageEntity>,
        shouldLogMessages: Boolean
    ): List<MessageEntity> {
        if (!shouldLogMessages) return emptyList()
        val keywords = MessageRepository.extractSearchKeywords(message.text)
        if (keywords.isEmpty()) return emptyList()

        val excludeSet = buildSet {
            recentHistory.forEach { add("${it.timestamp}|${it.direction}|${it.text}") }
            add("${message.timestamp}|INCOMING|${message.text}")
        }

        return try {
            messageRepository.searchMessages(
                conversationKey = convKey,
                keywords = keywords,
                limit = 10,
                excludeTimestampsAndTexts = excludeSet
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun ensureGreetingTimestampsLoaded() {
        if (greetingTimestampsLoaded) return
        greetingTimestampsLoaded = true
        try {
            val saved = settingsRepository.getGreetingTimestampsSync()
            saved.forEach { (k, v) -> lastGreetingTimestamps.putIfAbsent(k, v) }
        } catch (_: Exception) {}
    }

    internal suspend fun shouldGreetContact(
        convKey: String,
        message: IncomingMessage,
        settings: AiAssistantSettings,
        priorHistory: List<MessageEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (message.isGroup || !settings.greetingEnabled) return false
        ensureGreetingTimestampsLoaded()

        val normalizedKey = convKey.trim().lowercase()
        val inactivityMs = settings.greetingInactivityHours.coerceAtLeast(1) * 3_600_000L
        val lastHistoryTs = priorHistory.maxOfOrNull { it.timestamp }
        val isFirstOrInactive = (lastHistoryTs == null) || (nowMs - lastHistoryTs >= inactivityMs)
        val lastGreetedTs = lastGreetingTimestamps[normalizedKey]
        val wasGreetedRecently = lastGreetedTs != null && (nowMs - lastGreetedTs < inactivityMs)

        return if (settings.greetOnlyOnFirstContact) {
            isFirstOrInactive && !wasGreetedRecently
        } else {
            priorHistory.isEmpty() || (isFirstOrInactive && !wasGreetedRecently)
        }
    }

    internal suspend fun recordGreetingSent(
        convKey: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val normalizedKey = convKey.trim().lowercase()
        lastGreetingTimestamps[normalizedKey] = nowMs
        try {
            settingsRepository.saveGreetingTimestamp(normalizedKey, nowMs)
        } catch (_: Exception) {}
    }

    internal suspend fun applyGreetingIfNeeded(
        aiText: String,
        convKey: String,
        message: IncomingMessage,
        settings: AiAssistantSettings,
        shouldGreet: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (!shouldGreet) return aiText
        val readableFirstName = try {
            aiReplyService?.resolveReadableFirstName(message, settings)
        } catch (_: Exception) {
            null
        }
        val greeting = VariableResolver.formatGreeting(
            template = settings.greetingTemplate,
            message = message,
            assistantName = settings.assistantName,
            ownerName = settings.ownerName,
            resolvedFirstName = readableFirstName,
            nowTimestamp = nowMs,
            context = context
        )
        if (greeting.isBlank()) return aiText
        recordGreetingSent(convKey, nowMs)
        return "$greeting\n\n$aiText"
    }

    private suspend fun initiateHandoff(
        message: IncomingMessage,
        contactIdentifier: String,
        convKey: String,
        reason: HandoffReason,
        aiSettings: AiAssistantSettings
    ) {
        val resolvedHandoffText = VariableResolver.resolve(
            template = aiSettings.handoffMessage.ifBlank { AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE },
            message = message,
            nowTimestamp = System.currentTimeMillis(),
            context = context,
            assistantName = aiSettings.assistantName,
            ownerName = aiSettings.ownerName
        )

        val displayName = message.senderName?.trim()?.takeIf { it.isNotBlank() } ?: contactIdentifier
        val session = handoffManager.startHandoff(
            contactIdentifier = contactIdentifier,
            displayName = displayName,
            conversationKey = convKey,
            reason = reason,
            messageText = message.text,
            nowMs = message.timestamp
        )

        messageRepository.logAction(
            action = "HANDOFF_STARTED",
            status = "AGUARDANDO_HUMANO",
            messageId = message.id,
            details = "Contato: $displayName | Motivo: ${reason.name} | Trecho: \"${session.lastMessageSnippet}\""
        )

        val handoffReply = Reply(
            text = resolvedHandoffText,
            delayMs = 800L
        )
        sendDirectReply(message, handoffReply, contactIdentifier, ruleId = null)

        if (aiSettings.handoffNotifyOnTransfer && context != null) {
            HandoffNotifier.notifyHandoffStarted(context, session)
        }
    }

    suspend fun resumeHandoff(contactIdentifier: String): Boolean {
        val removed = handoffManager.resumeBot(contactIdentifier)
        if (context != null) {
            HandoffNotifier.cancelNotification(context, removed?.contactIdentifier ?: contactIdentifier)
        }
        if (removed != null) {
            messageRepository.logAction(
                action = "HANDOFF_ENDED",
                status = "RETOMADO",
                details = "Atendimento humano encerrado; bot retomado para ${removed.displayName}."
            )
            return true
        }
        return false
    }

    private fun handlePendingSpreadsheetChoice(
        contactIdentifier: String,
        inputMessage: IncomingMessage
    ): Pair<AutomationRule, Reply>? {
        val pending = pendingSpreadsheetChoices[contactIdentifier] ?: return null
        val now = System.currentTimeMillis()
        if (now - pending.timestamp > 15 * 60_000L) {
            pendingSpreadsheetChoices.remove(contactIdentifier)
            return null
        }

        val raw = inputMessage.text.trim()
        val lower = com.example.utils.TextNormalizer.normalize(raw).lowercase()
        if (lower in listOf("cancelar", "cancela", "cancel", "sair", "parar", "fim", "0", "voltar")) {
            pendingSpreadsheetChoices.remove(contactIdentifier)
            return pending.rule to Reply(
                text = "Consulta cancelada. Quando precisar, é só enviar uma mensagem.",
                delayMs = 800L
            )
        }

        val candidates = pending.candidates.take(25)
        val choiceNumber = if (raw.length <= 12 && raw.any { it.isDigit() }) {
            raw.filter { it.isDigit() }.toIntOrNull()
        } else {
            null
        }

        if (choiceNumber != null && choiceNumber in 1..candidates.size) {
            val chosen = candidates[choiceNumber - 1]
            pendingSpreadsheetChoices.remove(contactIdentifier)
            return pending.rule to responseEngine.resolveForChosenCandidate(
                rule = pending.rule,
                originalMessage = pending.originalMessage,
                chosenResult = chosen
            )
        }

        // Também aceita caso a pessoa digite o nome completo com sobrenome da lista
        if (lower.length >= 4) {
            val exactCandidate = candidates.firstOrNull { cand ->
                val full = com.example.utils.TextNormalizer.normalize(cand.fullName.orEmpty()).lowercase()
                full.isNotBlank() && (full == lower || lower.contains(full))
            }
            if (exactCandidate != null) {
                pendingSpreadsheetChoices.remove(contactIdentifier)
                return pending.rule to responseEngine.resolveForChosenCandidate(
                    rule = pending.rule,
                    originalMessage = pending.originalMessage,
                    chosenResult = exactCandidate
                )
            }
        }

        // Se digitou outro número fora da faixa, pede novamente
        if (raw.all { it.isDigit() || it.isWhitespace() } && raw.isNotBlank()) {
            val retryText = "⚠️ Opção inválida.\n\n" +
                com.example.domain.spreadsheet.SpreadsheetLookupService.formatDisambiguationMessage(candidates)
            return pending.rule to Reply(text = retryText, delayMs = 800L)
        }

        // Nova pergunta diferente: descarta a seleção anterior e segue fluxo normal
        pendingSpreadsheetChoices.remove(contactIdentifier)
        return null
    }

    fun cancelInactivityTimer(contactIdentifier: String) {
        inactivityJobs.remove(contactIdentifier)?.cancel()
    }

    fun scheduleInactivityTimer(contactIdentifier: String, message: IncomingMessage) {
        cancelInactivityTimer(contactIdentifier)
        lastIncomingMessages[contactIdentifier] = message

        val job = inactivityScope.launch {
            val inactivityConfig = settingsRepository.getInactivitySettingsSync()
            if (!inactivityConfig.enabled) return@launch

            // 1ª etapa: Aguarda o tempo configurado (ex: X minutos) com precisão absoluta de relógio real
            val checkDelayMs = inactivityConfig.checkTimeMinutes.toLong() * 60_000L
            val targetElapsed = android.os.SystemClock.elapsedRealtime() + checkDelayMs

            val powerManager = context?.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
            val wakeLock = powerManager?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "WhatsBot:InactivityTimer")

            try {
                wakeLock?.acquire(checkDelayMs + 15_000L)
                while (isActive) {
                    val remaining = targetElapsed - android.os.SystemClock.elapsedRealtime()
                    if (remaining <= 0) break
                    delay(minOf(remaining, 1000L))
                }
            } finally {
                try {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                } catch (_: Exception) {}
            }

            if (!isActive) return@launch

            // Re-verifica se o recurso continua ativado
            val currentConfig = settingsRepository.getInactivitySettingsSync()
            if (!currentConfig.enabled) return@launch

            val isCodeFlowActive = codeFlowManager.getSession(contactIdentifier) != null
            val isMenuActive = menuSessionManager.getActiveSession(contactIdentifier) != null

            if (isCodeFlowActive || isMenuActive) {
                val lastMsg = lastIncomingMessages[contactIdentifier] ?: message
                val reminderReply = Reply(
                    text = currentConfig.checkMessage,
                    delayMs = 0L
                )
                messageRepository.logAction(
                    action = "INACTIVITY_REMINDER",
                    status = "ENVIADA",
                    messageId = lastMsg.id,
                    details = "Lembrete de inatividade (${currentConfig.checkTimeMinutes} min) enviado para $contactIdentifier."
                )
                sendDirectReply(lastMsg, reminderReply, contactIdentifier, null, isFromInactivity = true)
            } else {
                inactivityJobs.remove(contactIdentifier)
                return@launch
            }

            // 2ª etapa: Aguarda o tempo configurado (ex: Y minutos adicionais) para encerrar o atendimento
            val closeDelayMs = currentConfig.closeTimeMinutes.toLong() * 60_000L
            val targetCloseElapsed = android.os.SystemClock.elapsedRealtime() + closeDelayMs

            try {
                wakeLock?.acquire(closeDelayMs + 15_000L)
                while (isActive) {
                    val remaining = targetCloseElapsed - android.os.SystemClock.elapsedRealtime()
                    if (remaining <= 0) break
                    delay(minOf(remaining, 1000L))
                }
            } finally {
                try {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                } catch (_: Exception) {}
            }

            if (!isActive) return@launch

            val finalConfig = settingsRepository.getInactivitySettingsSync()
            if (!finalConfig.enabled) {
                inactivityJobs.remove(contactIdentifier)
                return@launch
            }

            val isStillCodeFlow = codeFlowManager.getSession(contactIdentifier) != null
            val isStillMenu = menuSessionManager.getActiveSession(contactIdentifier) != null

            if (isStillCodeFlow || isStillMenu) {
                codeFlowManager.clearSession(contactIdentifier)
                menuSessionManager.clearSession(contactIdentifier)

                val lastMsg = lastIncomingMessages[contactIdentifier] ?: message
                val cancelReply = Reply(
                    text = finalConfig.closeMessage,
                    delayMs = 0L
                )
                messageRepository.logAction(
                    action = "INACTIVITY_TIMEOUT",
                    status = "CANCELADO",
                    messageId = lastMsg.id,
                    details = "Atendimento cancelado por inatividade (${finalConfig.totalCloseMinutes} min totais) para $contactIdentifier."
                )
                sendDirectReply(lastMsg, cancelReply, contactIdentifier, null, isFromInactivity = true)
            }
            inactivityJobs.remove(contactIdentifier)
            lastIncomingMessages.remove(contactIdentifier)
        }
        inactivityJobs[contactIdentifier] = job
    }

    private fun updateInactivityMonitoring(contactIdentifier: String, message: IncomingMessage) {
        val isCodeFlowActive = codeFlowManager.getSession(contactIdentifier) != null
        val isMenuActive = menuSessionManager.getActiveSession(contactIdentifier) != null

        if (isCodeFlowActive || isMenuActive) {
            scheduleInactivityTimer(contactIdentifier, message)
        } else {
            cancelInactivityTimer(contactIdentifier)
        }
    }

    suspend fun processMessage(rawMessage: IncomingMessage) {
        try {
            // 1. Check if automation is globally enabled
            val isEnabled = settingsRepository.isAutomationEnabled.first()
            if (!isEnabled) {
                messageRepository.logAction(
                    action = "MESSAGE_RECEIVED",
                    status = "IGNORADA",
                    messageId = rawMessage.id,
                    details = "Automação desativada nas configurações."
                )
                return
            }

            // 1.1 Pré-processamento e transcrição real de notas de voz / áudios
            var message = rawMessage
            val isAudioEnabled = settingsRepository.isAudioTranscriptionEnabled.first()
            if (isAudioEnabled && audioTranscriptionService != null &&
                (rawMessage.isVoiceNote || audioTranscriptionService.isVoiceNoteNotification(rawMessage.text))) {
                val transcription = audioTranscriptionService.processVoiceNoteNotification(
                    rawNotificationText = rawMessage.text,
                    senderName = rawMessage.senderName
                )
                val hasSpokenTextFromNotification = transcription.isVoiceNote &&
                    transcription.source != "AUDIO_NOTIFICATION_DETECTOR" &&
                    !transcription.transcribedText.isNullOrBlank() &&
                    transcription.transcribedText.trim() != rawMessage.text.trim()

                if (hasSpokenTextFromNotification) {
                    val spoken = transcription.transcribedText!!.trim()
                    message = rawMessage.copy(
                        text = spoken,
                        isVoiceNote = true,
                        transcribedFromAudio = true,
                        originalAudioLabel = transcription.originalIndicator ?: rawMessage.text
                    )
                    messageRepository.logAction(
                        action = "AUDIO_TRANSCRIBED",
                        status = "SUCESSO",
                        messageId = rawMessage.id,
                        details = "Áudio processado via notificação: \"$spoken\" (Original: \"${rawMessage.text}\")"
                    )
                } else if (transcription.isVoiceNote || rawMessage.isVoiceNote) {
                    // Notificação trouxe apenas rótulo (ex.: "🎤 Mensagem de voz (0:12)"):
                    // localiza o arquivo .opus baixado pelo WhatsApp e transcreve com Gemini (máx. 25s).
                    var failureLogged = false
                    val realTranscription = withTimeoutOrNull(25_000L) {
                        val hasPermission = context?.let { voiceNoteResolver.hasAllFilesPermission(it) } ?: false
                        if (!hasPermission) {
                            messageRepository.logAction(
                                action = "AUDIO_TRANSCRIBED",
                                status = "FALHA",
                                messageId = rawMessage.id,
                                details = "Transcrição não realizada: permissão de acesso a todos os arquivos não concedida."
                            )
                            failureLogged = true
                            return@withTimeoutOrNull null
                        }

                        val voiceFile = voiceNoteResolver.findLatestVoiceNote(
                            sinceEpochMs = rawMessage.timestamp,
                            timeoutMs = 15_000L
                        )
                        if (voiceFile == null) {
                            messageRepository.logAction(
                                action = "AUDIO_TRANSCRIBED",
                                status = "FALHA",
                                messageId = rawMessage.id,
                                details = "Arquivo .opus da mensagem de voz não encontrado no aparelho (Original: \"${rawMessage.text}\")."
                            )
                            failureLogged = true
                            return@withTimeoutOrNull null
                        }

                        val audioBytes = try {
                            withContext(Dispatchers.IO) { voiceFile.readBytes() }
                        } catch (e: Exception) {
                            messageRepository.logAction(
                                action = "AUDIO_TRANSCRIBED",
                                status = "FALHA",
                                messageId = rawMessage.id,
                                details = "Erro ao ler o arquivo de voz (${voiceFile.name}).",
                                error = e.localizedMessage
                            )
                            failureLogged = true
                            return@withTimeoutOrNull null
                        }

                        if (audioBytes.isEmpty()) {
                            messageRepository.logAction(
                                action = "AUDIO_TRANSCRIBED",
                                status = "FALHA",
                                messageId = rawMessage.id,
                                details = "Arquivo de voz vazio (${voiceFile.name})."
                            )
                            failureLogged = true
                            return@withTimeoutOrNull null
                        }

                        val language = runCatching { settingsRepository.audioTranscriptionLanguage.first() }
                            .getOrDefault("Português (Brasil)")
                        val promptContext = "Transcreva com exatidão o áudio a seguir em $language (ou no idioma falado). Retorne APENAS o texto falado transcrito, sem aspas e sem nenhuma explicação adicional."

                        val geminiResult = audioTranscriptionService.transcribeAudioBytes(
                            audioBytes = audioBytes,
                            mimeType = "audio/ogg",
                            promptContext = promptContext
                        )

                        if (geminiResult.success && !geminiResult.transcribedText.isNullOrBlank()) {
                            geminiResult
                        } else {
                            messageRepository.logAction(
                                action = "AUDIO_TRANSCRIBED",
                                status = "FALHA",
                                messageId = rawMessage.id,
                                details = "Falha na transcrição via Gemini para ${voiceFile.name}.",
                                error = geminiResult.errorMessage ?: "Nenhum texto retornado pelo Gemini"
                            )
                            failureLogged = true
                            null
                        }
                    }

                    val spoken = realTranscription?.transcribedText?.trim()
                    if (!spoken.isNullOrBlank()) {
                        message = rawMessage.copy(
                            text = spoken,
                            isVoiceNote = true,
                            transcribedFromAudio = true,
                            originalAudioLabel = rawMessage.text
                        )
                        messageRepository.logAction(
                            action = "AUDIO_TRANSCRIBED",
                            status = "SUCESSO",
                            messageId = rawMessage.id,
                            details = "Áudio transcrito via IA: \"$spoken\" (Original: \"${rawMessage.text}\")"
                        )
                    } else if (!failureLogged) {
                        messageRepository.logAction(
                            action = "AUDIO_TRANSCRIBED",
                            status = "FALHA",
                            messageId = rawMessage.id,
                            details = "Tempo limite de 25s excedido ao localizar ou transcrever o áudio (Original: \"${rawMessage.text}\")."
                        )
                    }
                }
            }

            // 2. Anti-loop: Check if the text matches recent bot reply (echo detection)
            if (antiLoopEngine.isEchoFromBot(message.text)) {
                messageRepository.logAction(
                    action = "DUPLICATE_IGNORED",
                    status = "IGNORADA",
                    messageId = message.id,
                    details = "Eco detectado: a mensagem é idêntica à resposta recente enviada pelo bot."
                )
                return
            }

            // 3. Anti-loop: Deduplication window check (drops duplicate notifications from Android / WhatsApp)
            val deduplicationSeconds = settingsRepository.deduplicationSeconds.first()
            if (antiLoopEngine.isDuplicateMessage(message, deduplicationSeconds)) {
                messageRepository.logAction(
                    action = "DUPLICATE_IGNORED",
                    status = "IGNORADA",
                    messageId = message.id,
                    details = "Mensagem repetida dentro da janela de ${deduplicationSeconds}s."
                )
                return
            }

            // 4. Persist incoming message (ONLY ONCE for non-duplicate messages) e registra histórico em memória
            val shouldLogMessages = settingsRepository.isLogMessagesEnabled.first()
            if (shouldLogMessages) {
                messageRepository.saveIncomingMessage(message)
            }

            val convKey = resolveConvKey(message)
            recordInMemoryMessage(
                convKey,
                MessageEntity(
                    externalId = message.id,
                    conversationId = convKey,
                    senderName = message.senderName,
                    senderPhone = message.senderPhone,
                    text = message.text,
                    direction = "INCOMING",
                    timestamp = message.timestamp,
                    processed = false,
                    ruleId = null,
                    isGroup = message.isGroup
                )
            )

            val audioBadge = if (message.transcribedFromAudio) " [🎙️ Áudio Transcrito]" else ""
            messageRepository.logAction(
                action = "MESSAGE_RECEIVED",
                status = "RECEBIDA",
                messageId = message.id,
                details = "De: ${message.senderName ?: "Desconhecido"} | Texto: \"${message.text}\"$audioBadge"
            )

            // 5. Upsert contact
            contactRepository.upsertContactFromMessage(message)

            // 6. Contact filter mode check
            val contactIdentifier = message.senderName ?: message.conversationId ?: "unknown"
            lastIncomingMessages[contactIdentifier] = message

            val contact = contactRepository.getContactByName(contactIdentifier)
            if (contact != null && !contact.enabled) {
                messageRepository.logAction(
                    action = "CONTACT_BLOCKED",
                    status = "IGNORADA",
                    messageId = message.id,
                    details = "Contato desativado para respostas automáticas."
                )
                return
            }

            val aiSettings = settingsRepository.getAiAssistantSettingsSync()

            // 6.5 Verificação de transferência ativa para atendimento humano (pausa do bot nesta conversa)
            if (!message.isGroup && aiSettings.handoffEnabled) {
                val isPaused = handoffManager.isHandoffActive(
                    contactIdentifier = contactIdentifier,
                    autoResumeHours = aiSettings.handoffAutoResumeHours,
                    nowMs = message.timestamp,
                    onExpired = { expiredSession ->
                        if (context != null) {
                            HandoffNotifier.cancelNotification(context, expiredSession.contactIdentifier)
                        }
                        messageRepository.logAction(
                            action = "HANDOFF_ENDED",
                            status = "EXPIRADO",
                            messageId = message.id,
                            details = "Atendimento humano expirado automaticamente após ${aiSettings.handoffAutoResumeHours}h para ${expiredSession.displayName}."
                        )
                    }
                )
                if (isPaused) {
                    handoffManager.recordPausedMessage(contactIdentifier, message.text, message.timestamp)
                    messageRepository.logAction(
                        action = "HANDOFF_MESSAGE_RECEIVED",
                        status = "PAUSADO",
                        messageId = message.id,
                        details = "Atendimento humano ativo — mensagem de $contactIdentifier registrada sem resposta do bot: \"${message.text.take(120)}\""
                    )
                    return
                }
            }

            // 7. Rate limit: Max replies per contact
            val maxReplies = settingsRepository.maxRepliesPerHour.first()
            val windowMinutes = settingsRepository.limitWindowMinutes.first()
            if (!antiLoopEngine.canReplyToContact(contactIdentifier, maxReplies, windowMinutes)) {
                messageRepository.logAction(
                    action = "LIMIT_REACHED",
                    status = "IGNORADA",
                    messageId = message.id,
                    details = "Limite atingido: máximo de $maxReplies respostas em $windowMinutes minutos para este contato."
                )
                return
            }

            // 7.1 Gatilho 1 de transferência: pedido explícito para falar com humano/responsável (antes das regras)
            if (!message.isGroup && aiSettings.handoffEnabled &&
                handoffManager.matchesExplicitHumanRequest(message.text, aiSettings)
            ) {
                cancelInactivityTimer(contactIdentifier)
                codeFlowManager.clearSession(contactIdentifier)
                menuSessionManager.clearSession(contactIdentifier)
                pendingSpreadsheetChoices.remove(contactIdentifier)
                initiateHandoff(
                    message = message,
                    contactIdentifier = contactIdentifier,
                    convKey = convKey,
                    reason = HandoffReason.PEDIDO_EXPLICITO,
                    aiSettings = aiSettings
                )
                return
            }

            // 7.5 Check for Active Menu Session or Code Flow for this contact
            val spreadsheetUrl = settingsRepository.spreadsheetUrl.first().ifBlank {
                com.example.domain.spreadsheet.SpreadsheetLookupService.DEFAULT_CONGREGATION_CSV
            }

            val activeCodeFlowSession = codeFlowManager.getSession(contactIdentifier)
            if (activeCodeFlowSession != null) {
                cancelInactivityTimer(contactIdentifier)
                val matchedFlowRule = ruleRepository.getEnabledRulesSync().firstOrNull { r ->
                    r.responseType.equals("FLOW", ignoreCase = true) || r.name.contains("Entrar NW", ignoreCase = true) || r.name.contains("Fluxo de Código", ignoreCase = true)
                }
                val effectiveUrl = matchedFlowRule?.spreadsheetUrl?.ifBlank { spreadsheetUrl } ?: spreadsheetUrl
                val customTpl = matchedFlowRule?.responseText ?: ""
                val codeFlowReply = codeFlowManager.handleMessage(
                    message = message,
                    contactIdentifier = contactIdentifier,
                    spreadsheetUrl = effectiveUrl,
                    customTemplate = customTpl
                )
                if (codeFlowReply != null) {
                    val randomizedDelay = Random.nextLong(2000L, 5001L)
                    val finalReply = codeFlowReply.copy(delayMs = randomizedDelay)

                    messageRepository.logAction(
                        action = "CODE_FLOW_PROCESSED",
                        status = "SUCESSO",
                        messageId = message.id,
                        ruleId = matchedFlowRule?.id ?: 9999L,
                        details = "Mensagem processada pelo fluxo de consulta de código."
                    )
                    sendDirectReply(message, finalReply, contactIdentifier, matchedFlowRule?.id ?: 9999L)
                    return
                }
            }

            val chosenSpreadsheetReply = handlePendingSpreadsheetChoice(contactIdentifier, message)
            if (chosenSpreadsheetReply != null) {
                val (pendingRule, resolvedReply) = chosenSpreadsheetReply
                messageRepository.logAction(
                    action = "SPREADSHEET_CHOICE_SELECTED",
                    status = "SUCESSO",
                    messageId = message.id,
                    ruleId = pendingRule.id,
                    details = "Escolha numérica processada para desambiguação de planilha."
                )
                sendDirectReply(message, resolvedReply, contactIdentifier, pendingRule.id)
                return
            }

            val activeMenu = menuSessionManager.getActiveSession(contactIdentifier)
            if (activeMenu != null) {
                cancelInactivityTimer(contactIdentifier)
                val input = message.text.trim()
                val lowerInput = input.lowercase()

                // Check for cancellation / exit
                val directMatched = activeMenu.currentMenu.findMatchingOption(input)
                val isCancelTriggered = (directMatched != null && directMatched.isCancelOption()) ||
                        lowerInput in listOf("sair", "cancelar", "finalizar", "fim", "cancela")

                if (isCancelTriggered) {
                    menuSessionManager.clearSession(contactIdentifier)
                    val cancelMsg = directMatched?.responseText?.ifBlank { null }
                        ?: "Atendimento finalizado. Se precisar de mais alguma informação, basta enviar uma mensagem! 👋"
                    val exitReply = Reply(
                        text = cancelMsg,
                        delayMs = 1500L
                    )
                    messageRepository.logAction(
                        action = "MENU_SESSION_CLOSED",
                        status = "ENCERRADO",
                        messageId = message.id,
                        ruleId = activeMenu.ruleId,
                        details = "Sessão do menu encerrada pelo usuário ($input)."
                    )
                    sendDirectReply(message, exitReply, contactIdentifier, activeMenu.ruleId)
                    return
                }

                // Check for going back to previous menu
                val isBackTriggered = (directMatched != null && directMatched.isBackOption()) ||
                        lowerInput in listOf("voltar", "0", "zero", "retornar", "anterior", "menu anterior")

                if (isBackTriggered) {
                    val prevMenu = menuSessionManager.popSubMenu(contactIdentifier)
                    if (prevMenu != null) {
                        val replyText = prevMenu.formatForWhatsApp()
                        val resolvedText = VariableResolver.resolve(
                            template = replyText,
                            message = message,
                            nowTimestamp = System.currentTimeMillis()
                        )
                        val reply = Reply(text = resolvedText, delayMs = 1200L)
                        sendDirectReply(message, reply, contactIdentifier, activeMenu.ruleId)
                        return
                    } else {
                        val reply = Reply(
                            text = "Você já está no menu principal.\n\nDigite o número da opção desejada ou envie *cancelar* para encerrar.",
                            delayMs = 1000L
                        )
                        sendDirectReply(message, reply, contactIdentifier, activeMenu.ruleId)
                        return
                    }
                }

                // Check if user selected one of the menu options (e.g. "1", "2", "3")
                val matchedOption = directMatched
                if (matchedOption != null) {
                    if (matchedOption.subMenu != null && matchedOption.subMenu.options.isNotEmpty()) {
                        menuSessionManager.pushSubMenu(contactIdentifier, matchedOption.subMenu)
                        val subMenuText = matchedOption.subMenu.formatForWhatsApp() + "\n\n0 - Retornar ao menu anterior\n(Ou envie *cancelar* para sair)"
                        val resolvedOptionText = VariableResolver.resolve(
                            template = subMenuText,
                            message = message,
                            nowTimestamp = System.currentTimeMillis()
                        )
                        val reply = Reply(text = resolvedOptionText, delayMs = 1500L)
                        messageRepository.logAction(
                            action = "MENU_SUBMENU_OPENED",
                            status = "SUCESSO",
                            messageId = message.id,
                            ruleId = activeMenu.ruleId,
                            details = "Submenu da opção ${matchedOption.number} (${matchedOption.title}) aberto."
                        )
                        sendDirectReply(message, reply, contactIdentifier, activeMenu.ruleId)
                        return
                    } else {
                        val responseContent = matchedOption.responseText.ifBlank {
                            matchedOption.description.ifBlank { matchedOption.title }
                        }
                        val resolvedOptionText = VariableResolver.resolve(
                            template = responseContent,
                            message = message,
                            nowTimestamp = System.currentTimeMillis()
                        )
                        val reply = Reply(
                            text = resolvedOptionText,
                            delayMs = 1500L,
                            followUpText = CodeFlowManager.FOLLOW_UP_HELP_MESSAGE
                        )
                        // Ao entregar a resposta final de uma opção do menu, encerra a sessão e cancela a inatividade
                        menuSessionManager.clearSession(contactIdentifier)
                        cancelInactivityTimer(contactIdentifier)

                        messageRepository.logAction(
                            action = "MENU_OPTION_SELECTED",
                            status = "SUCESSO",
                            messageId = message.id,
                            ruleId = activeMenu.ruleId,
                            details = "Opção ${matchedOption.number} selecionada: \"${matchedOption.title}\""
                        )
                        sendDirectReply(message, reply, contactIdentifier, activeMenu.ruleId)
                        return
                    }
                }

                // If input looks like an option choice (numeric or short) but was invalid:
                if (input.all { it.isDigit() || it.isWhitespace() } || input.length <= 5) {
                    val invalidMsg = "${activeMenu.currentMenu.invalidOptionMessage}\n\n${activeMenu.currentMenu.formatForWhatsApp()}"
                    val reply = Reply(
                        text = invalidMsg,
                        delayMs = 1500L
                    )
                    menuSessionManager.refreshSession(contactIdentifier)
                    messageRepository.logAction(
                        action = "MENU_INVALID_OPTION",
                        status = "OPCAO_INVALIDA",
                        messageId = message.id,
                        ruleId = activeMenu.ruleId,
                        details = "Opção inválida \"$input\" digitada no menu."
                    )
                    sendDirectReply(message, reply, contactIdentifier, activeMenu.ruleId)
                    return
                }
            }

            // 8. Find matching rule
            val enabledRules = ruleRepository.getEnabledRulesSync()
            val matchResult = ruleEngine.findMatchingRule(message, enabledRules)

            if (!matchResult.matched || matchResult.rule == null) {
                if (aiReplyService != null && aiSettings.autoReplyOnNoMatch && (!message.isGroup || aiSettings.replyInGroups)) {
                    val recentHistory = buildRecentHistory(convKey, message)
                    val relevantOldMessages = loadRelevantOldMessages(convKey, message, recentHistory, shouldLogMessages)
                    val shouldGreet = shouldGreetContact(convKey, message, aiSettings, recentHistory, message.timestamp)

                    val aiResult = aiReplyService.generateAutoReply(
                        incomingMessage = message,
                        settings = aiSettings,
                        activeRules = enabledRules,
                        recentHistory = recentHistory,
                        relevantOldMessages = relevantOldMessages,
                        hasMessageLoggingEnabled = shouldLogMessages,
                        greetingWillBePrepended = shouldGreet
                    )
                    if (aiResult.isSuccess) {
                        val finalAiText = applyGreetingIfNeeded(
                            aiText = aiResult.getOrThrow(),
                            convKey = convKey,
                            message = message,
                            settings = aiSettings,
                            shouldGreet = shouldGreet
                        )
                        val aiReply = Reply(
                            text = finalAiText,
                            delayMs = Random.nextLong(1500L, 3001L)
                        )
                        messageRepository.logAction(
                            action = "AI_REPLY_GENERATED",
                            status = "SUCESSO",
                            messageId = message.id,
                            details = "Resposta gerada com IA (Gemini) para \"$contactIdentifier\"."
                        )
                        sendDirectReply(message, aiReply, contactIdentifier, ruleId = null)
                        return
                    } else {
                        val errMsg = aiResult.exceptionOrNull()?.localizedMessage ?: "Erro desconhecido na IA"
                        messageRepository.logAction(
                            action = "AI_REPLY_ERROR",
                            status = "ERRO",
                            messageId = message.id,
                            details = "Falha ao gerar resposta automática com IA.",
                            error = errMsg
                        )
                    }
                }

                // Gatilho 2 de transferência: nenhuma regra correspondeu e IA desativada ou falhou (apenas privadas)
                if (!message.isGroup && aiSettings.handoffEnabled) {
                    initiateHandoff(
                        message = message,
                        contactIdentifier = contactIdentifier,
                        convKey = convKey,
                        reason = HandoffReason.SEM_RESPOSTA,
                        aiSettings = aiSettings
                    )
                    return
                }

                messageRepository.logAction(
                    action = "RULE_NOT_MATCHED",
                    status = "SEM_CORRESPONDÊNCIA",
                    messageId = message.id,
                    details = "Nenhuma regra compatível (${matchResult.evaluatedRulesCount} regras avaliadas)."
                )
                return
            }

            val rule = matchResult.rule
            cancelInactivityTimer(contactIdentifier)
            messageRepository.logAction(
                action = "RULE_MATCHED",
                status = "SUCESSO",
                messageId = message.id,
                ruleId = rule.id,
                details = "Regra encontrada: \"${rule.name}\" (Padrão: \"${matchResult.matchedPattern}\", Prioridade: ${rule.priority})"
            )

            val isEntrarNwRule = rule.name.contains("Entrar NW", ignoreCase = true) ||
                rule.name.contains("Fluxo de Código", ignoreCase = true) ||
                rule.responseType.equals("FLOW", ignoreCase = true)

            // If this is a menu rule, activate the menu session for the contact
            val isMenuRule = rule.responseType.equals("MENU", ignoreCase = true)
            if (isMenuRule) {
                val menuDef = MenuDefinition.fromJson(rule.menuData.ifBlank { rule.responseText })
                menuSessionManager.startSession(contactIdentifier, rule.id, menuDef)
                messageRepository.logAction(
                    action = "MENU_STARTED",
                    status = "SUCESSO",
                    messageId = message.id,
                    ruleId = rule.id,
                    details = "Menu interativo iniciado com ${menuDef.options.size} opções."
                )
            }

            // 9. Generate response
            val isAiRule = rule.responseType.equals("AI", ignoreCase = true)
            val isTextRuleWithAi = rule.responseType.equals("TEXT", ignoreCase = true) &&
                aiSettings.aiTriggersEnabled &&
                aiSettings.enhanceTextRulesWithAi &&
                aiReplyService != null

            val reply: Reply = if (isAiRule) {
                if (aiReplyService == null || !aiSettings.aiTriggersEnabled) {
                    messageRepository.logAction(
                        action = "AI_RULE_PAUSED",
                        status = "IGNORADA",
                        messageId = message.id,
                        ruleId = rule.id,
                        details = "Regra de IA \"${rule.name}\" acionada, mas a IA está pausada nas configurações."
                    )
                    return
                }
                val recentHistory = buildRecentHistory(convKey, message)
                val relevantOldMessages = loadRelevantOldMessages(convKey, message, recentHistory, shouldLogMessages)
                val shouldGreet = shouldGreetContact(convKey, message, aiSettings, recentHistory, message.timestamp)

                val resolvedInstruction = if (rule.responseText.isNotBlank()) {
                    VariableResolver.resolve(
                        template = rule.responseText,
                        message = message,
                        nowTimestamp = System.currentTimeMillis(),
                        context = context,
                        assistantName = aiSettings.assistantName,
                        ownerName = aiSettings.ownerName
                    )
                } else {
                    ""
                }
                val aiResult = aiReplyService.generateTriggeredReply(
                    incomingMessage = message,
                    matchedRule = rule,
                    matchedPattern = matchResult.matchedPattern,
                    resolvedBaseText = resolvedInstruction,
                    settings = aiSettings,
                    activeRules = enabledRules,
                    recentHistory = recentHistory,
                    isEnhanceTextMode = false,
                    relevantOldMessages = relevantOldMessages,
                    hasMessageLoggingEnabled = shouldLogMessages,
                    greetingWillBePrepended = shouldGreet
                )
                if (aiResult.isSuccess) {
                    val delayMs = responseEngine.calculateDelaySeconds(rule.delayMin, rule.delayMax) * 1000L
                    val finalAiText = applyGreetingIfNeeded(
                        aiText = aiResult.getOrThrow(),
                        convKey = convKey,
                        message = message,
                        settings = aiSettings,
                        shouldGreet = shouldGreet
                    )
                    messageRepository.logAction(
                        action = "AI_RULE_REPLY_GENERATED",
                        status = "SUCESSO",
                        messageId = message.id,
                        ruleId = rule.id,
                        details = "Resposta gerada com IA (Gemini) pelo gatilho \"${matchResult.matchedPattern}\" da regra \"${rule.name}\"."
                    )
                    Reply(text = finalAiText, delayMs = delayMs)
                } else {
                    val errMsg = aiResult.exceptionOrNull()?.localizedMessage ?: "Erro desconhecido na IA"
                    messageRepository.logAction(
                        action = "AI_REPLY_ERROR",
                        status = "ERRO",
                        messageId = message.id,
                        ruleId = rule.id,
                        details = "Falha ao gerar resposta com IA para o gatilho \"${rule.name}\".",
                        error = errMsg
                    )
                    return
                }
            } else if (isEntrarNwRule) {
                val effectiveSpreadsheetUrl = rule.spreadsheetUrl.ifBlank { spreadsheetUrl }
                codeFlowManager.startFlowForRequester(
                    message = message,
                    contactIdentifier = contactIdentifier,
                    spreadsheetUrl = effectiveSpreadsheetUrl,
                    customTemplate = rule.responseText,
                    delayMin = rule.delayMin,
                    delayMax = rule.delayMax
                )
            } else if (isTextRuleWithAi) {
                val baseReply = responseEngine.generateReply(rule, message)
                if (baseReply.pendingDisambiguationCandidates.isNotEmpty()) {
                    baseReply
                } else {
                    val recentHistory = buildRecentHistory(convKey, message)
                    val relevantOldMessages = loadRelevantOldMessages(convKey, message, recentHistory, shouldLogMessages)
                    val shouldGreet = shouldGreetContact(convKey, message, aiSettings, recentHistory, message.timestamp)
                    val aiResult = aiReplyService!!.generateTriggeredReply(
                        incomingMessage = message,
                        matchedRule = rule,
                        matchedPattern = matchResult.matchedPattern,
                        resolvedBaseText = baseReply.text,
                        settings = aiSettings,
                        activeRules = enabledRules,
                        recentHistory = recentHistory,
                        isEnhanceTextMode = true,
                        relevantOldMessages = relevantOldMessages,
                        hasMessageLoggingEnabled = shouldLogMessages,
                        greetingWillBePrepended = shouldGreet
                    )
                    if (aiResult.isSuccess) {
                        val finalAiText = applyGreetingIfNeeded(
                            aiText = aiResult.getOrThrow(),
                            convKey = convKey,
                            message = message,
                            settings = aiSettings,
                            shouldGreet = shouldGreet
                        )
                        messageRepository.logAction(
                            action = "AI_RULE_REPLY_GENERATED",
                            status = "SUCESSO",
                            messageId = message.id,
                            ruleId = rule.id,
                            details = "Resposta de texto adaptada com IA (Gemini) para a regra \"${rule.name}\"."
                        )
                        baseReply.copy(text = finalAiText)
                    } else {
                        baseReply
                    }
                }
            } else {
                responseEngine.generateReply(rule, message)
            }
            if (reply.pendingDisambiguationCandidates.isNotEmpty()) {
                pendingSpreadsheetChoices[contactIdentifier] = PendingSpreadsheetChoice(
                    rule = rule,
                    originalMessage = message,
                    candidates = reply.pendingDisambiguationCandidates,
                    timestamp = System.currentTimeMillis()
                )
            }
            messageRepository.logAction(
                action = "REPLY_SCHEDULED",
                status = "AGENDADA",
                messageId = message.id,
                ruleId = rule.id,
                details = "Resposta: \"${reply.text}\" com atraso de ${reply.delayMs / 1000}s"
            )

            // 10. Schedule and send reply
            replyScheduler.scheduleReply(message, reply) { sendResult ->
                when (sendResult) {
                    is SendResult.Success -> {
                        antiLoopEngine.recordSentReply(reply.text)
                        antiLoopEngine.recordReplySentToContact(contactIdentifier)

                        recordInMemoryMessage(
                            convKey,
                            MessageEntity(
                                externalId = null,
                                conversationId = convKey,
                                senderName = "WhatsBot",
                                senderPhone = null,
                                text = reply.text,
                                direction = "OUTGOING",
                                timestamp = System.currentTimeMillis(),
                                processed = true,
                                ruleId = rule.id,
                                isGroup = message.isGroup
                            )
                        )

                        val shouldLogReplies = settingsRepository.isLogRepliesEnabled.first()
                        if (shouldLogReplies) {
                            messageRepository.saveOutgoingReply(message, reply, rule.id)
                        }

                        messageRepository.logAction(
                            action = "REPLY_SENT",
                            status = "ENVIADA",
                            messageId = message.id,
                            ruleId = rule.id,
                            details = "Resposta enviada com sucesso: \"${reply.text}\""
                        )

                        // Dispara mensagem de follow-up se houver
                        if (!reply.followUpText.isNullOrBlank()) {
                            val followUp = Reply(
                                text = reply.followUpText,
                                delayMs = reply.followUpDelayMs
                            )
                            sendDirectReply(message, followUp, contactIdentifier, rule.id)
                        } else {
                            // Inicia o temporizador de inatividade no momento exato em que a resposta foi entregue
                            updateInactivityMonitoring(contactIdentifier, message)
                        }
                    }

                    is SendResult.Error -> {
                        messageRepository.logAction(
                            action = "REPLY_FAILED",
                            status = "FALHA",
                            messageId = message.id,
                            ruleId = rule.id,
                            details = "Não foi possível enviar a resposta.",
                            error = sendResult.reason
                        )
                    }
                }
            }

        } catch (e: Exception) {
            messageRepository.logAction(
                action = "ERROR",
                status = "ERRO",
                messageId = rawMessage.id,
                details = "Erro interno no processamento da mensagem.",
                error = e.localizedMessage ?: "Erro inesperado"
            )
        }
    }

    private fun sendDirectReply(
        message: IncomingMessage,
        reply: Reply,
        contactIdentifier: String,
        ruleId: Long?,
        isFromInactivity: Boolean = false
    ) {
        replyScheduler.scheduleReply(message, reply) { sendResult ->
            when (sendResult) {
                is SendResult.Success -> {
                    antiLoopEngine.recordSentReply(reply.text)
                    antiLoopEngine.recordReplySentToContact(contactIdentifier)

                    val convKey = resolveConvKey(message)
                    recordInMemoryMessage(
                        convKey,
                        MessageEntity(
                            externalId = null,
                            conversationId = convKey,
                            senderName = "WhatsBot",
                            senderPhone = null,
                            text = reply.text,
                            direction = "OUTGOING",
                            timestamp = System.currentTimeMillis(),
                            processed = true,
                            ruleId = ruleId ?: 0L,
                            isGroup = message.isGroup
                        )
                    )

                    val shouldLogReplies = settingsRepository.isLogRepliesEnabled.first()
                    if (shouldLogReplies) {
                        messageRepository.saveOutgoingReply(message, reply, ruleId ?: 0L)
                    }

                    messageRepository.logAction(
                        action = "REPLY_SENT",
                        status = "ENVIADA",
                        messageId = message.id,
                        ruleId = ruleId,
                        details = "Resposta enviada com sucesso: \"${reply.text}\""
                    )

                    // Dispara mensagem de follow-up se houver
                    if (!reply.followUpText.isNullOrBlank()) {
                        val followUp = Reply(
                            text = reply.followUpText,
                            delayMs = reply.followUpDelayMs
                        )
                        sendDirectReply(message, followUp, contactIdentifier, ruleId, isFromInactivity)
                    } else if (!isFromInactivity) {
                        // Inicia o temporizador de inatividade no momento exato em que a resposta foi entregue ao usuário
                        updateInactivityMonitoring(contactIdentifier, message)
                    }
                }

                is SendResult.Error -> {
                    messageRepository.logAction(
                        action = "REPLY_FAILED",
                        status = "FALHA",
                        messageId = message.id,
                        ruleId = ruleId,
                        details = "Falha ao enviar resposta de menu.",
                        error = sendResult.reason
                    )
                }
            }
        }
    }

    /**
     * Executes the rule matching and response engine in simulation mode without sending actual replies.
     */
    suspend fun simulateMessage(
        rawMessage: IncomingMessage,
        allRules: List<AutomationRule>? = null
    ): SimulationResult {
        var message = rawMessage
        var isAudioTranscribed = false
        var transcribedText: String? = null

        if (audioTranscriptionService != null &&
            (rawMessage.isVoiceNote || audioTranscriptionService.isVoiceNoteNotification(rawMessage.text))) {
            val transcription = audioTranscriptionService.processVoiceNoteNotification(
                rawNotificationText = rawMessage.text,
                senderName = rawMessage.senderName
            )
            if (transcription.isVoiceNote && !transcription.transcribedText.isNullOrBlank()) {
                message = rawMessage.copy(
                    text = transcription.transcribedText,
                    isVoiceNote = true,
                    transcribedFromAudio = true,
                    originalAudioLabel = transcription.originalIndicator ?: rawMessage.text
                )
                isAudioTranscribed = true
                transcribedText = transcription.transcribedText
            }
        }

        // Check active menu session or code flow in simulation
        val contactIdentifier = rawMessage.senderName ?: rawMessage.conversationId ?: "unknown"

        val spreadsheetUrl = settingsRepository.spreadsheetUrl.first().ifBlank {
            com.example.domain.spreadsheet.SpreadsheetLookupService.DEFAULT_CONGREGATION_CSV
        }

        val codeFlowReply = codeFlowManager.handleMessage(message, contactIdentifier, spreadsheetUrl)
        if (codeFlowReply != null) {
            val randomizedDelay = Random.nextLong(2000L, 5001L)
            val finalReply = codeFlowReply.copy(delayMs = randomizedDelay)
            return SimulationResult(
                matchResult = MatchResult(matched = true, rule = null, matchedPattern = message.text),
                generatedReply = finalReply,
                wouldSend = true,
                note = "Processado pelo fluxo de consulta de código (atraso de ${randomizedDelay}ms).",
                isAudioTranscribed = isAudioTranscribed,
                transcribedText = transcribedText
            )
        }

        val chosenSpreadsheetSim = handlePendingSpreadsheetChoice(contactIdentifier, message)
        if (chosenSpreadsheetSim != null) {
            val (pendingRule, resolvedReply) = chosenSpreadsheetSim
            return SimulationResult(
                matchResult = MatchResult(matched = true, rule = pendingRule, matchedPattern = message.text),
                generatedReply = resolvedReply,
                wouldSend = true,
                note = "Escolha numérica processada para \"${pendingRule.name}\".",
                isAudioTranscribed = isAudioTranscribed,
                transcribedText = transcribedText
            )
        }

        val activeMenu = menuSessionManager.getActiveSession(contactIdentifier)
        if (activeMenu != null) {
            val input = message.text.trim()
            val lowerInput = input.lowercase()
            val directMatched = activeMenu.currentMenu.findMatchingOption(input)
            val isCancelTriggered = (directMatched != null && directMatched.isCancelOption()) ||
                    lowerInput in listOf("sair", "cancelar", "finalizar", "fim", "cancela")

            if (isCancelTriggered) {
                menuSessionManager.clearSession(contactIdentifier)
                val cancelMsg = directMatched?.responseText?.ifBlank { null }
                    ?: "Atendimento finalizado. Se precisar de mais alguma informação, basta enviar uma mensagem! 👋"
                val reply = Reply(
                    text = cancelMsg,
                    delayMs = 500L
                )
                return SimulationResult(
                    matchResult = MatchResult(matched = true, rule = null, matchedPattern = input),
                    generatedReply = reply,
                    wouldSend = true,
                    note = "Menu encerrado pelo usuário."
                )
            }

            val isBackTriggered = (directMatched != null && directMatched.isBackOption()) ||
                    lowerInput in listOf("voltar", "0", "zero", "retornar", "anterior", "menu anterior")

            if (isBackTriggered) {
                val prevMenu = menuSessionManager.popSubMenu(contactIdentifier)
                if (prevMenu != null) {
                    val replyText = prevMenu.formatForWhatsApp()
                    val resolvedText = VariableResolver.resolve(
                        template = replyText,
                        message = message,
                        nowTimestamp = System.currentTimeMillis()
                    )
                    val reply = Reply(text = resolvedText, delayMs = 500L)
                    return SimulationResult(
                        matchResult = MatchResult(matched = true, rule = null, matchedPattern = input),
                        generatedReply = reply,
                        wouldSend = true,
                        note = "Retornou ao menu anterior."
                    )
                } else {
                    val reply = Reply(
                        text = "Você já está no menu principal.\n\nDigite o número da opção desejada ou envie *cancelar* para encerrar.",
                        delayMs = 500L
                    )
                    return SimulationResult(
                        matchResult = MatchResult(matched = true, rule = null, matchedPattern = input),
                        generatedReply = reply,
                        wouldSend = true,
                        note = "Já no menu principal."
                    )
                }
            }

            val matchedOption = directMatched
            if (matchedOption != null) {
                if (matchedOption.subMenu != null && matchedOption.subMenu.options.isNotEmpty()) {
                    menuSessionManager.pushSubMenu(contactIdentifier, matchedOption.subMenu)
                    val subMenuText = matchedOption.subMenu.formatForWhatsApp()
                    val resolvedOptionText = VariableResolver.resolve(
                        template = subMenuText,
                        message = message,
                        nowTimestamp = System.currentTimeMillis()
                    )
                    val reply = Reply(text = resolvedOptionText, delayMs = 500L)
                    return SimulationResult(
                        matchResult = MatchResult(matched = true, rule = null, matchedPattern = matchedOption.number),
                        generatedReply = reply,
                        wouldSend = true,
                        note = "Submenu da opção ${matchedOption.number} (${matchedOption.title}) aberto."
                    )
                } else {
                    val responseContent = matchedOption.responseText.ifBlank {
                        matchedOption.description.ifBlank { matchedOption.title }
                    }
                    val resolvedOptionText = VariableResolver.resolve(
                        template = responseContent,
                        message = message,
                        nowTimestamp = System.currentTimeMillis()
                    )
                    val reply = Reply(text = resolvedOptionText, delayMs = 500L)
                    menuSessionManager.clearSession(contactIdentifier)
                    cancelInactivityTimer(contactIdentifier)
                    return SimulationResult(
                        matchResult = MatchResult(matched = true, rule = null, matchedPattern = matchedOption.number),
                        generatedReply = reply,
                        wouldSend = true,
                        note = "Opção ${matchedOption.number} selecionada: \"${matchedOption.title}\""
                    )
                }
            }

            if (input.all { it.isDigit() || it.isWhitespace() } || input.length <= 5) {
                val invalidMsg = "${activeMenu.currentMenu.invalidOptionMessage}\n\n${activeMenu.currentMenu.formatForWhatsApp()}"
                val reply = Reply(text = invalidMsg, delayMs = 500L)
                return SimulationResult(
                    matchResult = MatchResult(matched = true, rule = null, matchedPattern = input),
                    generatedReply = reply,
                    wouldSend = true,
                    note = "Opção inválida digitada no menu."
                )
            }
        }

        val rules = allRules ?: ruleRepository.getAllRulesSync()
        val matchResult = ruleEngine.findMatchingRule(message, rules)

        if (!matchResult.matched || matchResult.rule == null) {
            val aiSettings = settingsRepository.getAiAssistantSettingsSync()
            if (aiReplyService != null && aiSettings.autoReplyOnNoMatch && (!message.isGroup || aiSettings.replyInGroups)) {
                val convKey = resolveConvKey(message)
                val shouldLogMessages = settingsRepository.isLogMessagesEnabled.first()
                val recentHistory = buildRecentHistory(convKey, message)
                val relevantOldMessages = loadRelevantOldMessages(convKey, message, recentHistory, shouldLogMessages)
                val aiResult = aiReplyService.generateAutoReply(
                    incomingMessage = message,
                    settings = aiSettings,
                    activeRules = rules,
                    recentHistory = recentHistory,
                    relevantOldMessages = relevantOldMessages,
                    hasMessageLoggingEnabled = shouldLogMessages
                )
                val audioNote = if (isAudioTranscribed) " (Transcreveu áudio: \"$transcribedText\")" else ""
                if (aiResult.isSuccess) {
                    val aiText = aiResult.getOrThrow()
                    return SimulationResult(
                        matchResult = matchResult,
                        generatedReply = Reply(text = aiText, delayMs = 800L),
                        wouldSend = true,
                        note = "Resposta gerada pela IA (Gemini) sem regra fixa correspondente.$audioNote",
                        isAudioTranscribed = isAudioTranscribed,
                        transcribedText = transcribedText,
                        isAiGenerated = true
                    )
                } else {
                    val errMsg = aiResult.exceptionOrNull()?.localizedMessage ?: "Erro desconhecido ao consultar a IA."
                    return SimulationResult(
                        matchResult = matchResult,
                        generatedReply = null,
                        wouldSend = false,
                        note = "Falha na resposta com IA: $errMsg",
                        isAudioTranscribed = isAudioTranscribed,
                        transcribedText = transcribedText,
                        isAiGenerated = false,
                        aiError = errMsg
                    )
                }
            }

            return SimulationResult(
                matchResult = matchResult,
                generatedReply = null,
                wouldSend = false,
                note = if (isAudioTranscribed) "Áudio transcrito para: \"$transcribedText\". Nenhuma regra correspondeu." else "Nenhuma regra correspondeu à mensagem de teste.",
                isAudioTranscribed = isAudioTranscribed,
                transcribedText = transcribedText
            )
        }

        if (matchResult.rule.responseType.equals("MENU", ignoreCase = true)) {
            val menuDef = MenuDefinition.fromJson(matchResult.rule.menuData.ifBlank { matchResult.rule.responseText })
            menuSessionManager.startSession(contactIdentifier, matchResult.rule.id, menuDef)
        }

        val isEntrarNwRule = matchResult.rule.name.contains("Entrar NW", ignoreCase = true) ||
            matchResult.rule.name.contains("Fluxo de Código", ignoreCase = true) ||
            matchResult.rule.responseType.equals("FLOW", ignoreCase = true)

        val aiSettings = settingsRepository.getAiAssistantSettingsSync()
        val matchedRule = matchResult.rule
        val isAiRule = matchedRule.responseType.equals("AI", ignoreCase = true)
        val isTextRuleWithAi = matchedRule.responseType.equals("TEXT", ignoreCase = true) &&
            aiSettings.aiTriggersEnabled &&
            aiSettings.enhanceTextRulesWithAi &&
            aiReplyService != null
        val audioNote = if (isAudioTranscribed) " (Transcreveu áudio: \"$transcribedText\")" else ""

        if (isAiRule) {
            if (aiReplyService == null || !aiSettings.aiTriggersEnabled) {
                return SimulationResult(
                    matchResult = matchResult,
                    generatedReply = null,
                    wouldSend = false,
                    note = "Regra IA \"${matchedRule.name}\" ativada pelo gatilho, mas a IA está pausada nas configurações.",
                    isAudioTranscribed = isAudioTranscribed,
                    transcribedText = transcribedText
                )
            }
            val convKey = resolveConvKey(message)
            val recentHistory = buildRecentHistory(convKey, message)
            val resolvedInstruction = if (matchedRule.responseText.isNotBlank()) {
                VariableResolver.resolve(
                    template = matchedRule.responseText,
                    message = message,
                    nowTimestamp = System.currentTimeMillis(),
                    context = context
                )
            } else {
                ""
            }
            val aiResult = aiReplyService.generateTriggeredReply(
                incomingMessage = message,
                matchedRule = matchedRule,
                matchedPattern = matchResult.matchedPattern,
                resolvedBaseText = resolvedInstruction,
                settings = aiSettings,
                activeRules = rules,
                recentHistory = recentHistory,
                isEnhanceTextMode = false
            )
            return if (aiResult.isSuccess) {
                val delayMs = responseEngine.calculateDelaySeconds(matchedRule.delayMin, matchedRule.delayMax) * 1000L
                SimulationResult(
                    matchResult = matchResult,
                    generatedReply = Reply(text = aiResult.getOrThrow(), delayMs = delayMs),
                    wouldSend = true,
                    note = "Regra IA \"${matchedRule.name}\" ativada pelo gatilho \"${matchResult.matchedPattern ?: matchedRule.matchType.label}\".$audioNote",
                    isAudioTranscribed = isAudioTranscribed,
                    transcribedText = transcribedText,
                    isAiGenerated = true
                )
            } else {
                val errMsg = aiResult.exceptionOrNull()?.localizedMessage ?: "Erro desconhecido ao consultar a IA."
                SimulationResult(
                    matchResult = matchResult,
                    generatedReply = null,
                    wouldSend = false,
                    note = "Falha na regra IA \"${matchedRule.name}\": $errMsg",
                    isAudioTranscribed = isAudioTranscribed,
                    transcribedText = transcribedText,
                    isAiGenerated = false,
                    aiError = errMsg
                )
            }
        }

        var usedAi = false
        val reply = if (isEntrarNwRule) {
            val effectiveSpreadsheetUrl = matchedRule.spreadsheetUrl.ifBlank { spreadsheetUrl }
            codeFlowManager.startFlowForRequester(
                message = message,
                contactIdentifier = contactIdentifier,
                spreadsheetUrl = effectiveSpreadsheetUrl,
                customTemplate = matchedRule.responseText,
                delayMin = matchedRule.delayMin,
                delayMax = matchedRule.delayMax
            )
        } else if (isTextRuleWithAi) {
            val baseReply = responseEngine.generateReply(matchedRule, message)
            if (baseReply.pendingDisambiguationCandidates.isNotEmpty()) {
                baseReply
            } else {
                val convKey = resolveConvKey(message)
                val recentHistory = buildRecentHistory(convKey, message)
                val aiResult = aiReplyService!!.generateTriggeredReply(
                    incomingMessage = message,
                    matchedRule = matchedRule,
                    matchedPattern = matchResult.matchedPattern,
                    resolvedBaseText = baseReply.text,
                    settings = aiSettings,
                    activeRules = rules,
                    recentHistory = recentHistory,
                    isEnhanceTextMode = true
                )
                if (aiResult.isSuccess) {
                    usedAi = true
                    baseReply.copy(text = aiResult.getOrThrow())
                } else {
                    baseReply
                }
            }
        } else {
            responseEngine.generateReply(matchedRule, message)
        }
        if (reply.pendingDisambiguationCandidates.isNotEmpty()) {
            pendingSpreadsheetChoices[contactIdentifier] = PendingSpreadsheetChoice(
                rule = matchedRule,
                originalMessage = message,
                candidates = reply.pendingDisambiguationCandidates,
                timestamp = System.currentTimeMillis()
            )
        }
        return SimulationResult(
            matchResult = matchResult,
            generatedReply = reply,
            wouldSend = true,
            note = if (usedAi) {
                "Regra \"${matchedRule.name}\" adaptada com IA (Gemini).$audioNote"
            } else {
                "Regra \"${matchedRule.name}\" venceu com prioridade ${matchedRule.priority}.$audioNote"
            },
            isAudioTranscribed = isAudioTranscribed,
            transcribedText = transcribedText,
            isAiGenerated = usedAi
        )
    }
}
