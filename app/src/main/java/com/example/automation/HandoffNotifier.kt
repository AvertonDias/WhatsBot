package com.example.automation

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.handoff.HandoffSession

object HandoffNotifier {

    private const val TAG = "HandoffNotifier"
    const val CHANNEL_ID = "whatsbot_human_handoff"
    const val CHANNEL_NAME = "WhatsBot — Atendimento humano"
    const val EXTRA_HANDOFF_CONVERSATION_ID = "extra_handoff_conversation_id"

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alertas quando uma conversa é transferida para atendimento humano."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun notifyHandoffStarted(context: Context, session: HandoffSession) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    Log.w(TAG, "Permissão POST_NOTIFICATIONS não concedida; notificação de transferência ignorada.")
                    return
                }
            }

            ensureChannel(context)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_HANDOFF_CONVERSATION_ID, session.conversationKey)
            }
            val notificationId = 7000 + (session.contactIdentifier.hashCode() and 0x0FFF)
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val snippet = session.lastMessageSnippet.ifBlank { "Nova solicitação de atendimento" }
            val bodyText = "${session.displayName}: $snippet"

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Atendimento precisa de você")
                .setContentText(bodyText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (se: SecurityException) {
            Log.w(TAG, "Sem permissão para exibir notificação de transferência: ${se.message}")
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao exibir notificação de transferência: ${e.message}")
        }
    }

    fun cancelNotification(context: Context, contactIdentifier: String) {
        try {
            val notificationId = 7000 + (contactIdentifier.hashCode() and 0x0FFF)
            NotificationManagerCompat.from(context).cancel(notificationId)
        } catch (_: Exception) {}
    }
}
