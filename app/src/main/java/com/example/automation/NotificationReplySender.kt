package com.example.automation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.example.domain.model.IncomingMessage
import com.example.domain.model.Reply
import com.example.domain.model.SendResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class ReplyActionHolder(
    val action: NotificationCompat.Action,
    val remoteInput: RemoteInput,
    val timestamp: Long = System.currentTimeMillis()
)

class NotificationReplySender(
    private val context: Context
) : ReplySender {

    // notificationKey or conversationId -> ReplyActionHolder
    private val activeReplyActions = ConcurrentHashMap<String, ReplyActionHolder>()

    fun registerReplyAction(
        notificationKey: String,
        conversationId: String?,
        action: NotificationCompat.Action,
        remoteInput: RemoteInput
    ) {
        val holder = ReplyActionHolder(action, remoteInput)
        activeReplyActions[notificationKey] = holder
        if (!conversationId.isNullOrBlank()) {
            activeReplyActions[conversationId] = holder
        }
        cleanupOldActions()
    }

    override suspend fun sendReply(
        message: IncomingMessage,
        reply: Reply
    ): SendResult = withContext(Dispatchers.IO) {
        val key = message.rawNotificationKey
        val convId = message.conversationId

        val holder = (key?.let { activeReplyActions[it] })
            ?: (convId?.let { activeReplyActions[it] })

        if (holder == null) {
            return@withContext SendResult.Error(
                "Não foi encontrada uma ação de resposta ativa na notificação."
            )
        }

        try {
            val pendingIntent = holder.action.actionIntent ?: return@withContext SendResult.Error(
                "Ação de resposta sem PendingIntent válido."
            )
            val replyIntent = Intent()
            val bundle = Bundle().apply {
                putCharSequence(holder.remoteInput.resultKey, reply.text)
            }
            RemoteInput.addResultsToIntent(
                arrayOf(holder.remoteInput),
                replyIntent,
                bundle
            )

            pendingIntent.send(context, 0, replyIntent)
            SendResult.Success
        } catch (e: Exception) {
            SendResult.Error("Falha ao disparar resposta via RemoteInput: ${e.message ?: "Erro desconhecido"}")
        }
    }

    private fun cleanupOldActions() {
        val now = System.currentTimeMillis()
        val maxAgeMs = 15 * 60 * 1000L // 15 minutes
        val iterator = activeReplyActions.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value.timestamp > maxAgeMs) {
                iterator.remove()
            }
        }
    }

    fun clearAll() {
        activeReplyActions.clear()
    }
}
