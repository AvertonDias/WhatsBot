package com.example.data.repository

import com.example.data.database.AutomationLogDao
import com.example.data.database.MessageDao
import com.example.data.entity.AutomationLogEntity
import com.example.data.entity.MessageEntity
import com.example.domain.model.IncomingMessage
import com.example.domain.model.Reply
import com.example.utils.TextNormalizer
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class MessageRepository(
    private val messageDao: MessageDao,
    private val logDao: AutomationLogDao
) {

    fun getAllMessages(): Flow<List<MessageEntity>> = messageDao.getAllMessages()

    suspend fun getAllMessagesDirect(): List<MessageEntity> = messageDao.getAllMessagesDirect()

    fun getMessagesForConversation(conversationId: String): Flow<List<MessageEntity>> =
        messageDao.getMessagesForConversation(conversationId)

    fun getRecentConversations(): Flow<List<MessageEntity>> =
        messageDao.getRecentConversations()

    /**
     * Busca mensagens antigas relevantes apenas dentro da conversa informada (nunca vaza outras conversas).
     */
    suspend fun searchMessages(
        conversationKey: String,
        keywords: List<String>,
        limit: Int = 10,
        excludeTimestampsAndTexts: Set<String> = emptySet()
    ): List<MessageEntity> {
        val normalizedKeywords = keywords
            .map { TextNormalizer.normalize(it) }
            .filter { it.length >= 4 }
            .distinct()
        if (conversationKey.isBlank() || normalizedKeywords.isEmpty() || limit <= 0) {
            return emptyList()
        }

        val candidatesMap = LinkedHashMap<String, MessageEntity>()

        // 1. Busca direta no banco por cada palavra-chave (escala para histórico antigo)
        for (kw in normalizedKeywords.take(8)) {
            val matches = try {
                messageDao.searchMessagesByKeywordInConversation(
                    conversationId = conversationKey,
                    keyword = kw,
                    limit = limit * 3
                )
            } catch (_: Exception) {
                emptyList()
            }
            matches.forEach { msg ->
                if (msg.conversationId == conversationKey) {
                    val uniqueKey = "${msg.timestamp}|${msg.direction}|${msg.text}"
                    candidatesMap[uniqueKey] = msg
                }
            }
        }

        // 2. Complementa com as últimas 500 mensagens da conversa para suportar busca sem acento
        val recentPool = try {
            messageDao.getRecentMessagesForConversationDirect(conversationKey, 500)
        } catch (_: Exception) {
            emptyList()
        }
        recentPool.forEach { msg ->
            if (msg.conversationId == conversationKey) {
                val uniqueKey = "${msg.timestamp}|${msg.direction}|${msg.text}"
                candidatesMap[uniqueKey] = msg
            }
        }

        return candidatesMap.values
            .asSequence()
            .filter { msg ->
                msg.conversationId == conversationKey &&
                    "${msg.timestamp}|${msg.direction}|${msg.text}" !in excludeTimestampsAndTexts
            }
            .mapNotNull { msg ->
                val normalizedMsg = TextNormalizer.normalize(msg.text)
                val score = normalizedKeywords.count { kw -> normalizedMsg.contains(kw) }
                if (score > 0) msg to score else null
            }
            .sortedWith(compareByDescending<Pair<MessageEntity, Int>> { it.second }.thenByDescending { it.first.timestamp })
            .take(limit)
            .map { it.first }
            .sortedBy { it.timestamp }
            .toList()
    }

    fun getAllLogs(): Flow<List<AutomationLogEntity>> = logDao.getAllLogs()

    fun getRecentLogs(limit: Int = 200): Flow<List<AutomationLogEntity>> = logDao.getRecentLogs(limit)

    fun getLogsByAction(action: String): Flow<List<AutomationLogEntity>> = logDao.getLogsByAction(action)

    suspend fun saveIncomingMessage(
        message: IncomingMessage,
        processed: Boolean = false,
        ruleId: Long? = null
    ): Long {
        val conversationId = message.conversationId ?: message.senderName ?: "unknown"

        // Prevent inserting duplicates within a 3-second window
        val minTimestamp = message.timestamp - 3000L
        val count = messageDao.countRecentIdenticalMessages(
            conversationId = conversationId,
            text = message.text,
            direction = "INCOMING",
            minTimestamp = minTimestamp
        )
        if (count > 0) {
            return -1L
        }

        val entity = MessageEntity(
            externalId = message.id,
            conversationId = conversationId,
            senderName = message.senderName,
            senderPhone = message.senderPhone,
            text = message.text,
            direction = "INCOMING",
            timestamp = message.timestamp,
            processed = processed,
            ruleId = ruleId,
            isGroup = message.isGroup
        )
        return messageDao.insertMessage(entity)
    }

    suspend fun cleanupSystemAndDuplicateMessages() {
        try {
            messageDao.cleanupSystemNotifications()
            messageDao.cleanupDuplicateMessages()
        } catch (_: Exception) {}
    }

    suspend fun saveOutgoingReply(
        message: IncomingMessage,
        reply: Reply,
        ruleId: Long?
    ): Long {
        val entity = MessageEntity(
            externalId = null,
            conversationId = message.conversationId ?: message.senderName ?: "unknown",
            senderName = "WhatsBot",
            senderPhone = null,
            text = reply.text,
            direction = "OUTGOING",
            timestamp = System.currentTimeMillis(),
            processed = true,
            ruleId = ruleId,
            isGroup = message.isGroup
        )
        return messageDao.insertMessage(entity)
    }

    suspend fun logAction(
        action: String,
        status: String,
        messageId: String? = null,
        ruleId: Long? = null,
        details: String? = null,
        error: String? = null
    ): Long {
        val log = AutomationLogEntity(
            messageId = messageId,
            ruleId = ruleId,
            action = action,
            status = status,
            details = details,
            timestamp = System.currentTimeMillis(),
            error = error
        )
        return logDao.insertLog(log)
    }

    fun getTodayIncomingCount(): Flow<Int> {
        val startOfDay = getStartOfDayTimestamp()
        return messageDao.getTodayIncomingCount(startOfDay)
    }

    fun getTodayOutgoingCount(): Flow<Int> {
        val startOfDay = getStartOfDayTimestamp()
        return messageDao.getTodayOutgoingCount(startOfDay)
    }

    fun getTodayNoMatchCount(): Flow<Int> {
        val startOfDay = getStartOfDayTimestamp()
        return logDao.getTodayLogsCount(startOfDay, "RULE_NOT_MATCHED")
    }

    suspend fun clearHistory() {
        messageDao.clearAllMessages()
        logDao.clearAllLogs()
    }

    suspend fun clearAllMessages() {
        messageDao.clearAllMessages()
    }

    suspend fun clearAllLogs() {
        logDao.clearAllLogs()
    }

    private fun getStartOfDayTimestamp(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    companion object {
        private val SEARCH_STOPWORDS = setOf(
            "para", "como", "voce", "voces", "mais", "muito", "muita", "muitos", "muitas",
            "essa", "esse", "isso", "este", "esta", "isto", "aqui", "quando", "onde",
            "qual", "quais", "sobre", "ontem", "hoje", "amanha", "tenho", "quero",
            "pode", "podia", "poderia", "favor", "obrigado", "obrigada", "tudo", "algo",
            "alguem", "minha", "meus", "minhas", "suas", "seus", "pelo", "pela", "pelos",
            "pelas", "comigo", "entre", "depois", "antes", "porque", "porquê", "mesmo",
            "ainda", "estou", "esta", "estao", "foram", "fazer", "preciso", "gostaria",
            "saber", "dizer", "disse", "falei", "falou", "perguntei", "perguntou",
            "mandar", "mandei", "aquele", "aquela", "aquilo", "nesta", "nesse", "nessa",
            "numa", "nuns", "umas", "uns", "cujo", "cuja", "assim", "entao", "sera",
            "tinha", "temos", "terem", "seja", "bom", "boa", "tarde", "noite", "dias",
            "semanas", "horas", "coisa", "coisas", "outra", "outro", "outros", "outras"
        )

        /**
         * Extrai palavras-chave relevantes (>= 4 letras, ignorando stopwords comuns) para busca no histórico.
         */
        fun extractSearchKeywords(text: String): List<String> {
            val normalized = TextNormalizer.normalize(text)
            if (normalized.isBlank()) return emptyList()
            return normalized
                .split(Regex("\\s+"))
                .filter { token ->
                    token.length >= 4 &&
                        token !in SEARCH_STOPWORDS &&
                        !token.all { it.isDigit() }
                }
                .distinct()
                .take(8)
        }
    }
}
