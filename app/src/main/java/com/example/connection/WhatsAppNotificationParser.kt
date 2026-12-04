package com.example.connection

import android.app.Notification
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.example.domain.model.IncomingMessage
import com.example.utils.TextNormalizer
import java.util.UUID

data class ParsedNotificationData(
    val incomingMessage: IncomingMessage,
    val replyAction: NotificationCompat.Action?,
    val remoteInput: RemoteInput?
)

object WhatsAppNotificationParser {

    fun parse(sbn: StatusBarNotification): ParsedNotificationData? {
        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: Bundle()
        val packageName = sbn.packageName ?: return null

        // 1. Ignore group summary notifications (e.g. "2 novas mensagens", "Novas mensagens: 2")
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return null
        }

        // 2. Ignore ongoing background service / sync notifications (e.g. "Procurando novas mensagens", "Chamada em andamento")
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) {
            return null
        }

        // 3. Find compatible RemoteInput reply action. Real WhatsApp messages that can be replied to ALWAYS have a RemoteInput action!
        val (action, remoteInput) = findReplyAction(notification)
        if (action == null || remoteInput == null) {
            return null
        }

        var senderName: String? = null
        var messageText: String? = null
        var isGroup = false
        var conversationId: String? = null

        // 4. Try extracting MessagingStyle (modern Android WhatsApp notifications)
        try {
            val messagingStyle = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
            if (messagingStyle != null) {
                isGroup = messagingStyle.isGroupConversation
                conversationId = messagingStyle.conversationTitle?.toString()

                val messages = messagingStyle.messages
                if (messages.isNotEmpty()) {
                    val lastMessage = messages.last()
                    messageText = lastMessage.text?.toString()
                    senderName = lastMessage.person?.name?.toString()
                }
            }
        } catch (_: Exception) {
            // Fallback to legacy extras
        }

        // 5. Fallback to standard extras if text is still null
        if (messageText.isNullOrBlank()) {
            val textSequence = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            messageText = textSequence?.toString()
        }

        if (senderName.isNullOrBlank()) {
            val titleSequence = extras.getCharSequence(Notification.EXTRA_TITLE)
            senderName = titleSequence?.toString()
        }

        // Detect group from title / subText if not yet detected
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        if (subText != null && !isGroup) {
            // Often WhatsApp puts group name in title and sender in subText or vice-versa
            if (conversationId == null) conversationId = senderName
        }

        // If no message text found, ignore notification
        if (messageText.isNullOrBlank()) {
            return null
        }

        val cleanedText = TextNormalizer.cleanRawText(messageText)
        if (cleanedText.isBlank()) {
            return null
        }

        val cleanSender = senderName?.trim()

        // 6. Filter out WhatsApp system and summary texts (e.g. "Novas mensagens: 2", "Procurando novas mensagens")
        if (isWhatsAppSystemMessage(cleanSender, cleanedText)) {
            return null
        }

        val notificationKey = sbn.key ?: UUID.randomUUID().toString()

        val isVoiceNote = cleanedText.startsWith("🎤") ||
                cleanedText.contains("Mensagem de voz", ignoreCase = true) ||
                cleanedText.contains("Áudio", ignoreCase = true) ||
                cleanedText.contains("Audio", ignoreCase = true)

        val incomingMessage = IncomingMessage(
            id = "${sbn.id}_${sbn.postTime}",
            packageName = packageName,
            senderName = cleanSender,
            senderPhone = null, // WhatsApp notifications do not disclose raw phone numbers directly
            conversationId = conversationId ?: cleanSender ?: "WhatsApp",
            text = cleanedText,
            timestamp = sbn.postTime,
            isGroup = isGroup,
            rawNotificationKey = notificationKey,
            isVoiceNote = isVoiceNote,
            transcribedFromAudio = false,
            originalAudioLabel = if (isVoiceNote) cleanedText else null
        )

        return ParsedNotificationData(
            incomingMessage = incomingMessage,
            replyAction = action,
            remoteInput = remoteInput
        )
    }

    private fun isWhatsAppSystemMessage(sender: String?, text: String): Boolean {
        val lowerText = text.lowercase().trim()
        val lowerSender = sender?.lowercase()?.trim() ?: ""

        if (lowerSender == "whatsapp") {
            if (lowerText.contains("procurando") ||
                lowerText.contains("mensagens") ||
                lowerText.contains("checking") ||
                lowerText.contains("backup") ||
                lowerText.contains("web")
            ) {
                return true
            }
        }

        // Summary regex patterns: "Novas mensagens: 2", "2 novas mensagens", "3 mensagens de 2 conversas"
        val summaryRegex = Regex(
            """^(novas?\s+mensagens?:\s*\d+|\d+\s+novas?\s+mensagens?|\d+\s+mensagens?\s+de\s+\d+\s+conversas?|procurando\s+(por\s+)?novas\s+mensagens|checking\s+for\s+new\s+messages|whatsapp\s+web\s+est[aá]\s+ativo).*""",
            RegexOption.IGNORE_CASE
        )
        if (summaryRegex.matches(lowerText)) {
            return true
        }

        return false
    }

    private fun findReplyAction(notification: Notification): Pair<NotificationCompat.Action?, RemoteInput?> {
        val actionsCount = NotificationCompat.getActionCount(notification)
        for (i in 0 until actionsCount) {
            val action = NotificationCompat.getAction(notification, i) ?: continue
            val remoteInputs = action.remoteInputs ?: continue
            for (input in remoteInputs) {
                if (input.allowFreeFormInput || input.resultKey.isNotBlank()) {
                    return Pair(action, input)
                }
            }
        }
        return Pair(null, null)
    }
}
