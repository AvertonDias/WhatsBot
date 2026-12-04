package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector? = null
) {
    data object Splash : Screen("splash", "Abertura")
    data object Dashboard : Screen("dashboard", "Início", Icons.Default.Dashboard)
    data object Rules : Screen("rules", "Regras", Icons.Default.Rule)
    data object Conversations : Screen("conversations", "Conversas", Icons.Default.Forum)
    data object Logs : Screen("logs", "Logs", Icons.Default.History)
    data object Simulator : Screen("simulator", "Simulador", Icons.Default.PlayArrow)
    data object AutoReplyWeb : Screen("auto_reply_web", "WhatsBot Web")
    data object MultiDevice : Screen("multi_device", "Conexão Multi-Device")
    data object Settings : Screen("settings", "Configurações", Icons.Default.Settings)
    data object Auth : Screen("auth", "Conta e Login")

    data object RuleEdit : Screen("rule_edit/{ruleId}", "Editar Regra") {
        fun createRoute(ruleId: Long = -1L) = "rule_edit/$ruleId"
    }

    data object ConversationDetail : Screen("conversation/{conversationId}", "Conversa") {
        fun createRoute(conversationId: String) = "conversation/$conversationId"
    }

    companion object {
        val bottomNavItems = listOf(
            Dashboard,
            Rules,
            Conversations,
            Logs
        )
    }
}
