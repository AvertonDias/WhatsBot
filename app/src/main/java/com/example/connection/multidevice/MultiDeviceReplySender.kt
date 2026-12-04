package com.example.connection.multidevice

import com.example.automation.NotificationReplySender
import com.example.automation.ReplySender
import com.example.domain.model.IncomingMessage
import com.example.domain.model.Reply
import com.example.domain.model.SendResult

class MultiDeviceReplySender(
    private val notificationReplySender: NotificationReplySender,
    private val multiDeviceManager: MultiDeviceManager
) : ReplySender {

    override suspend fun sendReply(message: IncomingMessage, reply: Reply): SendResult {
        val rawKey = message.rawNotificationKey ?: ""
        val contactId = message.senderPhone ?: message.conversationId ?: message.senderName ?: "unknown"

        if (rawKey.startsWith("web_") || rawKey.startsWith("evolution_") || message.packageName == "com.whatsapp.web") {
            val success = multiDeviceManager.sendReply(contactId, reply.text)
            return if (success) {
                SendResult.Success
            } else {
                SendResult.Error("Falha ao enviar resposta via Evolution API / Multi-Device")
            }
        }

        // Se a Evolution API estiver ativa e conectada, tenta enviar por ela se for número de telefone
        if (multiDeviceManager.state.value.isConnected) {
            val cleanPhone = contactId.replace(Regex("[^0-9]"), "")
            if (cleanPhone.length >= 8) {
                val sent = multiDeviceManager.sendReply(cleanPhone, reply.text)
                if (sent) return SendResult.Success
            }
        }

        // Fallback para envio padrão via notificação do Android
        return notificationReplySender.sendReply(message, reply)
    }
}
