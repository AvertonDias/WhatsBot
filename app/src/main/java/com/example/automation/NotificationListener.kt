package com.example.automation

import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.WhatsBotApp
import com.example.connection.WhatsAppDetector
import com.example.connection.WhatsAppNotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class NotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            val app = applicationContext as? WhatsBotApp
            app?.setServiceConnected(true)
        } catch (_: Exception) {}
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            val app = applicationContext as? WhatsBotApp
            app?.setServiceConnected(false)
        } catch (_: Exception) {}
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        // 1. Filter only WhatsApp notifications
        if (!WhatsAppDetector.isWhatsAppNotification(sbn.packageName)) {
            return
        }

        // Quick debounce: If identical notification key was handled in the last 2000ms, ignore
        val now = System.currentTimeMillis()
        val eventKey = "${sbn.key}_${sbn.postTime}"
        val lastSeen = recentNotificationTimestamps[eventKey]
        if (lastSeen != null && (now - lastSeen) < 2000L) {
            return
        }
        recentNotificationTimestamps[eventKey] = now
        if (recentNotificationTimestamps.size > 200) {
            recentNotificationTimestamps.entries.removeIf { now - it.value > 10_000L }
        }

        // 2. Offload parsing and processing to background coroutine
        serviceScope.launch(Dispatchers.IO) {
            try {
                val app = applicationContext as? WhatsBotApp ?: return@launch

                val currentMode = app.settingsRepository.connectionMode.first()
                if (currentMode == com.example.domain.model.ConnectionMode.MULTI_DEVICE_WEB || currentMode == com.example.domain.model.ConnectionMode.EVOLUTION_API) {
                    // Modo exclusivo Multi-Device / Evolution API ativo, ignora notificação
                    return@launch
                }

                val parsed = WhatsAppNotificationParser.parse(sbn) ?: return@launch

                // 3. Register reply action if available
                if (parsed.replyAction != null && parsed.remoteInput != null) {
                    app.notificationReplySender.registerReplyAction(
                        notificationKey = parsed.incomingMessage.rawNotificationKey ?: sbn.key,
                        conversationId = parsed.incomingMessage.conversationId,
                        action = parsed.replyAction,
                        remoteInput = parsed.remoteInput
                    )
                }

                // 4. Dispatch to input adapter
                app.notificationMessageReceiver.dispatchIncomingMessage(parsed.incomingMessage)

            } catch (e: Exception) {
                // Safeguard: Never let exceptions crash the service
                try {
                    val app = applicationContext as? WhatsBotApp
                    app?.messageRepository?.logAction(
                        action = "ERROR",
                        status = "ERRO_PARSER",
                        messageId = sbn.id.toString(),
                        error = e.localizedMessage ?: "Falha ao processar notificação recebida"
                    )
                } catch (_: Exception) {}
            }
        }
    }

    companion object {
        private val recentNotificationTimestamps = java.util.concurrent.ConcurrentHashMap<String, Long>()

        fun isNotificationAccessGranted(context: Context): Boolean {
            val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(context)
            return enabledListeners.contains(context.packageName)
        }
    }
}
