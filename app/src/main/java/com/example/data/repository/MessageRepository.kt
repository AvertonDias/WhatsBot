package com.example.data.repository

import com.example.data.database.AutomationLogDao
import com.example.data.database.MessageDao
import com.example.data.entity.AutomationLogEntity
import com.example.data.entity.MessageEntity
import com.example.domain.model.IncomingMessage
import com.example.domain.model.Reply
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
}
