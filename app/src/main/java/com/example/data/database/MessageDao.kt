package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {

    @Query("SELECT * FROM messages ORDER BY timestamp DESC")
    fun getAllMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages ORDER BY timestamp DESC")
    suspend fun getAllMessagesDirect(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun getMessagesForConversation(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessagesForConversationDirect(conversationId: String, limit: Int): List<MessageEntity>

    @Query("""
        SELECT * FROM messages
        WHERE conversationId = :conversationId
          AND LOWER(text) LIKE '%' || :keyword || '%'
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    suspend fun searchMessagesByKeywordInConversation(
        conversationId: String,
        keyword: String,
        limit: Int
    ): List<MessageEntity>

    /**
     * Retrieves the latest message for each conversation to list distinct conversations.
     */
    @Query("""
        SELECT m.* FROM messages m
        INNER JOIN (
            SELECT conversationId, MAX(timestamp) AS maxTime
            FROM messages
            GROUP BY conversationId
        ) latest ON m.conversationId = latest.conversationId AND m.timestamp = latest.maxTime
        ORDER BY m.timestamp DESC
    """)
    fun getRecentConversations(): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("""
        SELECT COUNT(*) FROM messages 
        WHERE conversationId = :conversationId 
          AND text = :text 
          AND direction = :direction 
          AND timestamp >= :minTimestamp
    """)
    suspend fun countRecentIdenticalMessages(
        conversationId: String,
        text: String,
        direction: String,
        minTimestamp: Long
    ): Int

    @Query("""
        DELETE FROM messages 
        WHERE senderName = 'WhatsApp' 
           OR text LIKE 'Procurando novas mensagens%' 
           OR text LIKE 'Novas mensagens:%' 
           OR text LIKE '%novas mensagens'
    """)
    suspend fun cleanupSystemNotifications()

    @Query("""
        DELETE FROM messages 
        WHERE id NOT IN (
            SELECT MIN(id) 
            FROM messages 
            GROUP BY conversationId, text, direction, (timestamp / 3000)
        )
    """)
    suspend fun cleanupDuplicateMessages()

    @Query("SELECT COUNT(*) FROM messages WHERE direction = 'INCOMING' AND timestamp >= :startOfDay")
    fun getTodayIncomingCount(startOfDay: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE direction = 'OUTGOING' AND timestamp >= :startOfDay")
    fun getTodayOutgoingCount(startOfDay: Long): Flow<Int>

    @Query("SELECT COUNT(DISTINCT conversationId) FROM messages")
    fun getTotalConversationsCount(): Flow<Int>

    @Query("DELETE FROM messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM messages WHERE timestamp < :cutoffTimestamp")
    suspend fun deleteMessagesOlderThan(cutoffTimestamp: Long)
}
