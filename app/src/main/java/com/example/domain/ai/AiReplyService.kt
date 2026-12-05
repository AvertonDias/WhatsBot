package com.example.domain.ai

import android.util.Log
import com.example.data.entity.MessageEntity
import com.example.domain.model.AutomationRule
import com.example.domain.model.IncomingMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiReplyService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

enum class RuleAiAssistAction(val label: String, val instruction: String) {
    GENERATE("Gerar do zero", "Crie uma mensagem de resposta automática completa para WhatsApp com base na descrição."),
    IMPROVE("Melhorar texto", "Aprimore a clareza, naturalidade e fluidez desta resposta mantendo as variáveis (#Primeiro_Nome, etc.) intactas."),
    FRIENDLY("Mais amigável", "Reescreva esta resposta deixando o tom mais acolhedor e simpático para WhatsApp, preservando as variáveis."),
    SHORTER("Mais curta", "Resuma esta resposta para ficar mais direta e rápida de ler no WhatsApp, preservando as informações essenciais e variáveis."),
    PROFESSIONAL("Mais profissional", "Reescreva esta resposta com um tom profissional e organizado, preservando as variáveis.")
}

class AiReplyService {

    private data class PersonNameInfo(
        val fullName: String,
        val firstName: String,
        val hasReadableName: Boolean
    )

    private fun extractPersonName(rawName: String?): PersonNameInfo {
        val cleaned = rawName
            ?.trim()
            ?.removePrefix("~")
            ?.trim()
            .orEmpty()

        val isPlaceholderOrPhone = cleaned.isBlank() ||
            cleaned.equals("Desconhecido", ignoreCase = true) ||
            cleaned.equals("WhatsApp", ignoreCase = true) ||
            cleaned.equals("Contato Teste", ignoreCase = true) ||
            cleaned.equals("Cliente Teste", ignoreCase = true) ||
            cleaned.equals("Cliente", ignoreCase = true) ||
            cleaned.all { it.isDigit() || it in charArrayOf('+', '-', ' ', '(', ')', '.') }

        if (isPlaceholderOrPhone) {
            return PersonNameInfo(fullName = "", firstName = "", hasReadableName = false)
        }

        val first = cleaned.split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotBlank() } ?: cleaned
        return PersonNameInfo(fullName = cleaned, firstName = first, hasReadableName = true)
    }

    suspend fun resolveReadableFirstName(
        incomingMessage: IncomingMessage,
        settings: AiAssistantSettings
    ): String? {
        val info = resolveEffectivePersonName(incomingMessage, settings)
        return if (info.hasReadableName && info.firstName.isNotBlank()) info.firstName else null
    }

    private suspend fun resolveEffectivePersonName(
        incomingMessage: IncomingMessage,
        settings: AiAssistantSettings
    ): PersonNameInfo {
        val direct = extractPersonName(incomingMessage.senderName)
        if (direct.hasReadableName) return direct

        val resolvedFromSheet = try {
            com.example.domain.spreadsheet.SpreadsheetLookupService.resolvePersonNameFromSpreadsheets(
                senderName = incomingMessage.senderName,
                senderPhone = incomingMessage.senderPhone ?: incomingMessage.conversationId,
                urls = settings.knowledgeSpreadsheetUrls
            )
        } catch (_: Exception) {
            null
        }
        return extractPersonName(resolvedFromSheet)
    }

    private suspend fun loadKnowledgeSpreadsheetsBlock(
        settings: AiAssistantSettings,
        messageText: String,
        senderName: String?,
        recentHistory: List<MessageEntity> = emptyList()
    ): String {
        if (settings.knowledgeSpreadsheetUrls.isEmpty()) return ""
        val extraHint = recentHistory.takeLast(4).joinToString(" ") { it.text.take(400) }
        return try {
            com.example.domain.spreadsheet.SpreadsheetLookupService.buildKnowledgeContextForAi(
                urls = settings.knowledgeSpreadsheetUrls,
                messageText = messageText,
                senderName = senderName,
                extraSearchHint = extraHint
            )
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao carregar planilhas de conhecimento para IA: ${e.message}")
            ""
        }
    }

    private val sharedSystemInstruction: Content by lazy {
        content {
            text(
                "Você é o assistente de IA integrado ao aplicativo WhatsBot para WhatsApp. " +
                    "Escreva respostas naturais, bem formatadas para WhatsApp (use quebras de linha leves e *negrito* quando útil, sem exageros), " +
                    "em português do Brasil (a menos que a mensagem recebida esteja claramente em outro idioma). " +
                    "REGRA OBRIGATÓRIA DE TRATAMENTO: NUNCA chame a pessoa de \"cliente\" (nem \"prezado cliente\", \"caro cliente\", \"olá cliente\", etc.). " +
                    "Sempre chame a pessoa pelo nome real dela (primeiro nome informado nos dados do remetente). " +
                    "Se o nome da pessoa não estiver disponível, cumprimente de forma cordial sem nunca usar a palavra \"cliente\". " +
                    "REGRA OBRIGATÓRIA PARA NOMES REPETIDOS NA PLANILHA: Se a pessoa pedir informações de alguém apenas pelo primeiro nome e houver MAIS DE UMA pessoa com esse mesmo primeiro nome na planilha, NUNCA adivinhe nem escolha uma delas, e NUNCA envie dados/PINs de várias pessoas juntas. Liste todos os nomes completos disponíveis com sobrenome numerados e peça para escolher o número, no formato: \"Encontrei mais de uma pessoa com esse nome:\\n1 - Nome Sobrenome\\n2 - Nome Sobrenome\\n...\\nDigite o número correspondente à pessoa desejada.\" " +
                    "Quando houver planilhas com as respostas principais ou regras fornecidas no contexto, use esses dados com fidelidade. " +
                    "Retorne apenas o texto da resposta pronta para envio, sem comentários meta ou aspas extras."
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency low safely.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun buildRulesKnowledgeSummary(activeRules: List<AutomationRule>): String {
        val enabled = activeRules.filter { it.enabled }.take(12)
        if (enabled.isEmpty()) return ""
        return buildString {
            appendLine("Base de conhecimento das regras ativas do WhatsBot (use apenas se ajudar a responder a dúvida):")
            enabled.forEach { rule ->
                val keywords = rule.patterns.take(5).joinToString(", ")
                val snippet = rule.responseText
                    .replace("\n", " ")
                    .trim()
                    .take(260)
                appendLine("- Regra \"${rule.name}\" (gatilhos: ${keywords.ifBlank { rule.matchType.label }}): $snippet")
            }
        }
    }

    internal suspend fun buildAutoReplyPrompt(
        incomingMessage: IncomingMessage,
        settings: AiAssistantSettings,
        activeRules: List<AutomationRule>,
        recentHistory: List<MessageEntity>,
        relevantOldMessages: List<MessageEntity> = emptyList(),
        hasMessageLoggingEnabled: Boolean = true,
        greetingWillBePrepended: Boolean = false
    ): String {
        val personInfo = resolveEffectivePersonName(incomingMessage, settings)
        val effectiveSenderLabel = if (personInfo.hasReadableName) personInfo.fullName else (incomingMessage.senderName ?: "Contato")
        val personLineLabel = if (personInfo.hasReadableName) personInfo.firstName else (incomingMessage.senderName ?: "Contato")

        val sanitizedHistory = recentHistory
            .filterNot { msg ->
                msg.direction == "INCOMING" &&
                    msg.text.trim() == incomingMessage.text.trim() &&
                    kotlin.math.abs(msg.timestamp - incomingMessage.timestamp) <= 2000L
            }
            .sortedBy { it.timestamp }
            .takeLast(12)

        val historyBlock = sanitizedHistory.joinToString("\n") { msg ->
            val role = if (msg.direction == "OUTGOING") "WhatsBot" else personLineLabel
            "$role: ${msg.text.take(300)}"
        }

        val oldMessagesBlock = if (relevantOldMessages.isNotEmpty()) {
            val dateFmt = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            relevantOldMessages
                .sortedBy { it.timestamp }
                .take(10)
                .joinToString("\n") { msg ->
                    val role = if (msg.direction == "OUTGOING") "WhatsBot" else personLineLabel
                    val dateStr = dateFmt.format(java.util.Date(msg.timestamp))
                    "- [$dateStr] $role: ${msg.text.take(300)}"
                }
        } else {
            ""
        }

        val rulesBlock = if (settings.includeRulesContext) {
            buildRulesKnowledgeSummary(activeRules)
        } else {
            ""
        }

        val spreadsheetsBlock = loadKnowledgeSpreadsheetsBlock(
            settings = settings,
            messageText = incomingMessage.text,
            senderName = effectiveSenderLabel,
            recentHistory = sanitizedHistory
        )

        val assistantDisplay = settings.assistantName.trim().ifBlank { AiAssistantSettings.DEFAULT_ASSISTANT_NAME }
        val ownerDisplay = settings.ownerName.trim().ifBlank { AiAssistantSettings.DEFAULT_OWNER_NAME }

        return buildString {
            appendLine("Identidade configurada: você se chama $assistantDisplay e é assistente virtual de $ownerDisplay.")
            appendLine("Instruções configuradas pelo administrador:")
            appendLine(settings.systemPrompt.ifBlank { AiAssistantSettings.DEFAULT_SYSTEM_PROMPT })
            appendLine()
            appendLine("Tom de resposta desejado: ${settings.tone.label} — ${settings.tone.instruction}")
            if (spreadsheetsBlock.isNotBlank()) {
                appendLine()
                appendLine(spreadsheetsBlock)
            }
            if (rulesBlock.isNotBlank()) {
                appendLine()
                appendLine(rulesBlock)
            }
            if (oldMessagesBlock.isNotBlank()) {
                appendLine()
                appendLine("Mensagens antigas relevantes desta conversa:")
                appendLine(oldMessagesBlock)
            } else if (!hasMessageLoggingEnabled) {
                appendLine()
                appendLine("Memória de longo prazo: não há mensagens antigas salvas nesta conversa (registro de mensagens desativado). Não invente fatos de conversas anteriores.")
            }
            if (historyBlock.isNotBlank()) {
                appendLine()
                appendLine("Histórico recente da conversa:")
                appendLine(historyBlock)
            } else {
                appendLine()
                appendLine("Status da conversa: PRIMEIRA MENSAGEM desta conversa (histórico vazio).")
                if (greetingWillBePrepended) {
                    appendLine("Observação de saudação: Uma saudação de boas-vindas com a apresentação de $assistantDisplay já será adicionada antes da sua resposta; vá direto ao ponto sem repetir \"Olá\" ou se reapresentar.")
                } else {
                    appendLine("Como é o primeiro contato, apresente-se naturalmente como $assistantDisplay, assistente virtual de $ownerDisplay, sem chamar a pessoa de \"cliente\".")
                }
            }
            appendLine()
            appendLine("Dados da pessoa que enviou a mensagem:")
            if (personInfo.hasReadableName) {
                appendLine("- Nome da pessoa: ${personInfo.fullName} (Primeiro nome: ${personInfo.firstName})")
                appendLine("- REGRA DE TRATAMENTO: Chame a pessoa pelo nome \"${personInfo.firstName}\" na resposta. NUNCA a chame de \"cliente\".")
            } else {
                appendLine("- Nome da pessoa: não identificado (remetente: ${incomingMessage.senderName ?: "não salvo"})")
                appendLine("- REGRA DE TRATAMENTO: Cumprimente naturalmente (ex: \"Olá!\") e NUNCA a chame de \"cliente\".")
            }
            appendLine("- Tipo de conversa: ${if (incomingMessage.isGroup) "Grupo" else "Conversa privada"}")
            appendLine()
            appendLine("Nova mensagem recebida para responder agora:")
            appendLine("\"${incomingMessage.text}\"")
            appendLine()
            appendLine("Gere uma única resposta pronta para enviar no WhatsApp para essa mensagem.")
        }
    }

    /**
     * Generates a single automatic reply using streaming collection with primary->fallback failover.
     */
    suspend fun generateAutoReply(
        incomingMessage: IncomingMessage,
        settings: AiAssistantSettings,
        activeRules: List<AutomationRule>,
        recentHistory: List<MessageEntity>,
        relevantOldMessages: List<MessageEntity> = emptyList(),
        hasMessageLoggingEnabled: Boolean = true,
        greetingWillBePrepended: Boolean = false
    ): Result<String> {
        val prompt = buildAutoReplyPrompt(
            incomingMessage = incomingMessage,
            settings = settings,
            activeRules = activeRules,
            recentHistory = recentHistory,
            relevantOldMessages = relevantOldMessages,
            hasMessageLoggingEnabled = hasMessageLoggingEnabled,
            greetingWillBePrepended = greetingWillBePrepended
        )
        return try {
            val fullText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }

            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("O modelo de IA retornou uma resposta vazia."))
            } else {
                val finalText = if (settings.addAiSignature) {
                    "$fullText\n\n_✨ Resposta assistida por IA_"
                } else {
                    fullText
                }
                Result.success(finalText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI auto-reply timed out after fallback attempt", e)
            Result.failure(Exception("Tempo limite esgotado ao gerar resposta com IA. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate AI auto-reply", e)
            Result.failure(Exception(mapFriendlyErrorMessage(e), e))
        }
    }

    /**
     * Generates a reply specifically when an automation rule trigger matched the incoming message.
     */
    suspend fun generateTriggeredReply(
        incomingMessage: IncomingMessage,
        matchedRule: AutomationRule,
        matchedPattern: String?,
        resolvedBaseText: String,
        settings: AiAssistantSettings,
        activeRules: List<AutomationRule>,
        recentHistory: List<MessageEntity>,
        isEnhanceTextMode: Boolean = false,
        relevantOldMessages: List<MessageEntity> = emptyList(),
        hasMessageLoggingEnabled: Boolean = true,
        greetingWillBePrepended: Boolean = false
    ): Result<String> {
        val personInfo = resolveEffectivePersonName(incomingMessage, settings)
        val effectiveSenderLabel = if (personInfo.hasReadableName) personInfo.fullName else (incomingMessage.senderName ?: "Contato")
        val personLineLabel = if (personInfo.hasReadableName) personInfo.firstName else (incomingMessage.senderName ?: "Contato")

        val sanitizedHistory = recentHistory
            .filterNot { msg ->
                msg.direction == "INCOMING" &&
                    msg.text.trim() == incomingMessage.text.trim() &&
                    kotlin.math.abs(msg.timestamp - incomingMessage.timestamp) <= 2000L
            }
            .sortedBy { it.timestamp }
            .takeLast(12)

        val historyBlock = sanitizedHistory.joinToString("\n") { msg ->
            val role = if (msg.direction == "OUTGOING") "WhatsBot" else personLineLabel
            "$role: ${msg.text.take(300)}"
        }

        val oldMessagesBlock = if (relevantOldMessages.isNotEmpty()) {
            val dateFmt = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            relevantOldMessages
                .sortedBy { it.timestamp }
                .take(10)
                .joinToString("\n") { msg ->
                    val role = if (msg.direction == "OUTGOING") "WhatsBot" else personLineLabel
                    val dateStr = dateFmt.format(java.util.Date(msg.timestamp))
                    "- [$dateStr] $role: ${msg.text.take(300)}"
                }
        } else {
            ""
        }

        val rulesBlock = if (settings.includeRulesContext) {
            buildRulesKnowledgeSummary(activeRules)
        } else {
            ""
        }

        val spreadsheetsBlock = loadKnowledgeSpreadsheetsBlock(
            settings = settings,
            messageText = incomingMessage.text,
            senderName = effectiveSenderLabel,
            recentHistory = sanitizedHistory
        )

        val assistantDisplay = settings.assistantName.trim().ifBlank { AiAssistantSettings.DEFAULT_ASSISTANT_NAME }
        val ownerDisplay = settings.ownerName.trim().ifBlank { AiAssistantSettings.DEFAULT_OWNER_NAME }

        val prompt = buildString {
            appendLine("Identidade configurada: você se chama $assistantDisplay e é assistente virtual de $ownerDisplay.")
            appendLine("Instruções gerais do assistente:")
            appendLine(settings.systemPrompt.ifBlank { AiAssistantSettings.DEFAULT_SYSTEM_PROMPT })
            appendLine()
            appendLine("Tom de resposta desejado: ${settings.tone.label} — ${settings.tone.instruction}")
            appendLine()
            appendLine("Regra acionada pelo gatilho:")
            appendLine("- Nome da regra: \"${matchedRule.name}\"")
            if (!matchedPattern.isNullOrBlank()) {
                appendLine("- Gatilho correspondente: \"$matchedPattern\"")
            }
            if (isEnhanceTextMode) {
                appendLine("- Texto base configurado na regra:")
                appendLine("\"\"\"")
                appendLine(resolvedBaseText)
                appendLine("\"\"\"")
                appendLine("Tarefa: Adapte e humanize o texto base acima mantendo exatamente todas as informações, valores, códigos, horários e links intactos, adequando apenas a saudação/fluidez à mensagem recebida.")
            } else if (resolvedBaseText.isNotBlank()) {
                appendLine("- Instruções específicas desta regra:")
                appendLine("\"\"\"")
                appendLine(resolvedBaseText)
                appendLine("\"\"\"")
                appendLine("Tarefa: Siga as instruções específicas desta regra acima para responder à mensagem recebida.")
            } else {
                appendLine("Tarefa: Responda de forma útil e objetiva considerando o tema do gatilho acionado (\"${matchedRule.name}\") e as planilhas/regras configuradas.")
            }

            if (spreadsheetsBlock.isNotBlank()) {
                appendLine()
                appendLine(spreadsheetsBlock)
            }
            if (rulesBlock.isNotBlank()) {
                appendLine()
                appendLine(rulesBlock)
            }
            if (oldMessagesBlock.isNotBlank()) {
                appendLine()
                appendLine("Mensagens antigas relevantes desta conversa:")
                appendLine(oldMessagesBlock)
            } else if (!hasMessageLoggingEnabled) {
                appendLine()
                appendLine("Memória de longo prazo: não há mensagens antigas salvas nesta conversa (registro de mensagens desativado). Não invente fatos de conversas anteriores.")
            }
            if (historyBlock.isNotBlank()) {
                appendLine()
                appendLine("Histórico recente da conversa:")
                appendLine(historyBlock)
            } else {
                appendLine()
                appendLine("Status da conversa: PRIMEIRA MENSAGEM desta conversa (histórico vazio).")
                if (greetingWillBePrepended) {
                    appendLine("Observação de saudação: Uma saudação inicial já será adicionada antes da sua resposta; vá direto ao conteúdo sem repetir apresentação.")
                }
            }
            appendLine()
            appendLine("Dados da pessoa que enviou a mensagem:")
            if (personInfo.hasReadableName) {
                appendLine("- Nome da pessoa: ${personInfo.fullName} (Primeiro nome: ${personInfo.firstName})")
                appendLine("- REGRA DE TRATAMENTO: Chame a pessoa pelo nome \"${personInfo.firstName}\" na resposta. NUNCA a chame de \"cliente\".")
            } else {
                appendLine("- Nome da pessoa: não identificado (remetente: ${incomingMessage.senderName ?: "não salvo"})")
                appendLine("- REGRA DE TRATAMENTO: Cumprimente naturalmente (ex: \"Olá!\") e NUNCA a chame de \"cliente\".")
            }
            appendLine("- Tipo de conversa: ${if (incomingMessage.isGroup) "Grupo" else "Conversa privada"}")
            appendLine()
            appendLine("Mensagem recebida:")
            appendLine("\"${incomingMessage.text}\"")
            appendLine()
            appendLine("Gere uma única resposta pronta para enviar no WhatsApp.")
        }

        return try {
            val fullText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }

            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("O modelo de IA retornou uma resposta vazia."))
            } else {
                val finalText = if (settings.addAiSignature) {
                    "$fullText\n\n_✨ Resposta assistida por IA_"
                } else {
                    fullText
                }
                Result.success(finalText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI triggered reply timed out after fallback attempt", e)
            Result.failure(Exception("Tempo limite esgotado ao gerar resposta com IA. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate AI triggered reply", e)
            Result.failure(Exception(mapFriendlyErrorMessage(e), e))
        }
    }

    /**
     * Streams a drafted or improved reply template for RuleEditScreen.
     */
    fun streamRuleDraft(
        action: RuleAiAssistAction,
        userInstruction: String,
        currentResponseText: String,
        ruleName: String,
        patterns: List<String>
    ): Flow<AiUiState> = flow {
        emit(AiUiState.Loading)

        val prompt = buildString {
            appendLine("Tarefa: ${action.label} — ${action.instruction}")
            if (ruleName.isNotBlank()) {
                appendLine("Nome da regra de automação: $ruleName")
            }
            if (patterns.isNotEmpty()) {
                appendLine("Palavras-chave que ativam esta regra: ${patterns.joinToString(", ")}")
            }
            if (currentResponseText.isNotBlank()) {
                appendLine()
                appendLine("Texto atual da resposta na regra:")
                appendLine("\"\"\"")
                appendLine(currentResponseText)
                appendLine("\"\"\"")
            }
            if (userInstruction.isNotBlank()) {
                appendLine()
                appendLine("Pedido adicional do usuário:")
                appendLine(userInstruction)
            }
            appendLine()
            appendLine("Observação importante: Você pode usar as variáveis dinâmicas do WhatsBot quando fizer sentido, como #Primeiro_Nome (primeiro nome da pessoa) e #Nome (nome completo). NUNCA use a palavra \"cliente\".")
            appendLine("Retorne APENAS o texto final sugerido para colocar na regra do WhatsApp.")
        }

        val fullText = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(AiUiState.Streaming(accumulated.toString()))
                }
            }
            accumulated.toString().trim()
        }

        if (fullText.isNotBlank()) {
            emit(AiUiState.Success(fullText))
        } else {
            emit(AiUiState.Error("O modelo não retornou nenhum texto."))
        }
    }.catch { e ->
        if (e is CancellationException && e !is TimeoutCancellationException) {
            throw e
        }
        Log.e(TAG, "Rule draft streaming failed", e)
        val msg = if (e is TimeoutCancellationException) {
            "A geração demorou mais que o esperado e atingiu o tempo limite. Tente novamente."
        } else {
            mapFriendlyErrorMessage(e)
        }
        emit(AiUiState.Error(msg))
    }

    /**
     * Streams a contextual reply suggestion for ConversationDetailScreen.
     */
    fun streamConversationSuggestion(
        contactName: String,
        messages: List<MessageEntity>,
        extraInstruction: String,
        settings: AiAssistantSettings,
        activeRules: List<AutomationRule>
    ): Flow<AiUiState> = flow {
        emit(AiUiState.Loading)

        val historyText = messages.takeLast(12).joinToString("\n") { msg ->
            val author = if (msg.direction == "OUTGOING") "Atendente/Bot" else (msg.senderName ?: contactName)
            "$author: ${msg.text}"
        }

        val rulesBlock = if (settings.includeRulesContext) {
            buildRulesKnowledgeSummary(activeRules)
        } else {
            ""
        }

        val lastIncomingMsg = messages.lastOrNull { it.direction != "OUTGOING" }
        val lastIncomingText = lastIncomingMsg?.text.orEmpty()
        var personInfo = extractPersonName(contactName)
        if (!personInfo.hasReadableName && lastIncomingMsg != null) {
            personInfo = extractPersonName(lastIncomingMsg.senderName)
        }
        if (!personInfo.hasReadableName) {
            val resolved = try {
                com.example.domain.spreadsheet.SpreadsheetLookupService.resolvePersonNameFromSpreadsheets(
                    senderName = contactName,
                    senderPhone = lastIncomingMsg?.senderName ?: contactName,
                    urls = settings.knowledgeSpreadsheetUrls
                )
            } catch (_: Exception) {
                null
            }
            personInfo = extractPersonName(resolved)
        }
        val spreadsheetsBlock = loadKnowledgeSpreadsheetsBlock(
            settings = settings,
            messageText = "$lastIncomingText $extraInstruction",
            senderName = if (personInfo.hasReadableName) personInfo.fullName else contactName
        )

        val prompt = buildString {
            appendLine("Contexto geral configurado:")
            appendLine(settings.systemPrompt.ifBlank { AiAssistantSettings.DEFAULT_SYSTEM_PROMPT })
            appendLine("Tom desejado: ${settings.tone.label} — ${settings.tone.instruction}")
            if (spreadsheetsBlock.isNotBlank()) {
                appendLine()
                appendLine(spreadsheetsBlock)
            }
            if (rulesBlock.isNotBlank()) {
                appendLine()
                appendLine(rulesBlock)
            }
            appendLine()
            if (personInfo.hasReadableName) {
                appendLine("Pessoa da conversa: ${personInfo.fullName} (Primeiro nome: ${personInfo.firstName})")
                appendLine("REGRA DE TRATAMENTO: Chame a pessoa pelo nome \"${personInfo.firstName}\". NUNCA a chame de \"cliente\".")
            } else {
                appendLine("Contato da conversa: $contactName")
                appendLine("REGRA DE TRATAMENTO: Cumprimente naturalmente sem nunca chamar de \"cliente\".")
            }
            if (historyText.isNotBlank()) {
                appendLine("Mensagens recentes da conversa:")
                appendLine(historyText)
            } else {
                appendLine("Ainda não há mensagens registradas nesta conversa.")
            }
            if (extraInstruction.isNotBlank()) {
                appendLine()
                appendLine("Orientação específica do usuário para esta resposta:")
                appendLine(extraInstruction)
            }
            appendLine()
            appendLine("Sugira uma resposta pronta para copiar e enviar para ${if (personInfo.hasReadableName) personInfo.firstName else contactName} no WhatsApp.")
        }

        val fullText = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(AiUiState.Streaming(accumulated.toString()))
                }
            }
            accumulated.toString().trim()
        }

        if (fullText.isNotBlank()) {
            emit(AiUiState.Success(fullText))
        } else {
            emit(AiUiState.Error("O modelo retornou uma sugestão vazia."))
        }
    }.catch { e ->
        if (e is CancellationException && e !is TimeoutCancellationException) {
            throw e
        }
        Log.e(TAG, "Conversation suggestion streaming failed", e)
        val msg = if (e is TimeoutCancellationException) {
            "Tempo limite esgotado ao sugerir resposta com IA. Tente novamente."
        } else {
            mapFriendlyErrorMessage(e)
        }
        emit(AiUiState.Error(msg))
    }

    /**
     * Streams a live test reply from SettingsScreen using the configured prompt & tone.
     */
    fun streamTestReply(
        sampleIncomingText: String,
        settings: AiAssistantSettings,
        activeRules: List<AutomationRule>,
        sampleSenderName: String = "Maria Silva"
    ): Flow<AiUiState> = flow {
        emit(AiUiState.Loading)

        val effectiveName = sampleSenderName.trim().ifBlank { "Maria Silva" }
        val dummyMessage = IncomingMessage(
            id = "ai_test",
            packageName = "com.whatsapp",
            senderName = effectiveName,
            senderPhone = null,
            conversationId = effectiveName,
            text = sampleIncomingText,
            timestamp = System.currentTimeMillis(),
            isGroup = false,
            rawNotificationKey = "ai_test"
        )

        val prompt = buildAutoReplyPrompt(
            incomingMessage = dummyMessage,
            settings = settings,
            activeRules = activeRules,
            recentHistory = emptyList()
        )

        val fullText = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(AiUiState.Streaming(accumulated.toString()))
                }
            }
            accumulated.toString().trim()
        }

        if (fullText.isNotBlank()) {
            val finalText = if (settings.addAiSignature) {
                "$fullText\n\n_✨ Resposta assistida por IA_"
            } else {
                fullText
            }
            emit(AiUiState.Success(finalText))
        } else {
            emit(AiUiState.Error("O modelo retornou uma resposta vazia."))
        }
    }.catch { e ->
        if (e is CancellationException && e !is TimeoutCancellationException) {
            throw e
        }
        Log.e(TAG, "Test reply streaming failed", e)
        val msg = if (e is TimeoutCancellationException) {
            "Tempo limite esgotado ao testar a IA. Tente novamente."
        } else {
            mapFriendlyErrorMessage(e)
        }
        emit(AiUiState.Error(msg))
    }

    private fun mapFriendlyErrorMessage(e: Throwable): String {
        val raw = e.localizedMessage ?: e.message ?: "Falha inesperada na geração com IA."
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "403" in lower ->
                "Falha de verificação do App Check / permissão Firebase (403): $raw"
            "quota" in lower || "429" in lower || "rate limit" in lower ->
                "Limite de requisições da IA atingido no momento. Tente novamente em instantes."
            else -> raw
        }
    }
}
