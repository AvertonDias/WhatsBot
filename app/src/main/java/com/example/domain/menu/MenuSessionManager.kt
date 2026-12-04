package com.example.domain.menu

import com.example.domain.model.MenuDefinition
import java.util.concurrent.ConcurrentHashMap

data class MenuSession(
    val contactIdentifier: String,
    val ruleId: Long,
    val menuStack: List<MenuDefinition>,
    val timestamp: Long = System.currentTimeMillis()
) {
    val currentMenu: MenuDefinition get() = menuStack.lastOrNull() ?: MenuDefinition()
}

class MenuSessionManager(
    private val sessionTimeoutMs: Long = 30 * 60 * 1000L // 30 minutes timeout
) {
    private val sessions = ConcurrentHashMap<String, MenuSession>()

    fun startSession(contactIdentifier: String, ruleId: Long, rootMenu: MenuDefinition) {
        sessions[contactIdentifier] = MenuSession(
            contactIdentifier = contactIdentifier,
            ruleId = ruleId,
            menuStack = listOf(rootMenu),
            timestamp = System.currentTimeMillis()
        )
    }

    fun getActiveSession(contactIdentifier: String): MenuSession? {
        val session = sessions[contactIdentifier] ?: return null
        val now = System.currentTimeMillis()
        if (now - session.timestamp > sessionTimeoutMs) {
            sessions.remove(contactIdentifier)
            return null
        }
        return session
    }

    fun pushSubMenu(contactIdentifier: String, subMenu: MenuDefinition) {
        val existing = sessions[contactIdentifier] ?: return
        val newStack = existing.menuStack + subMenu
        sessions[contactIdentifier] = existing.copy(
            menuStack = newStack,
            timestamp = System.currentTimeMillis()
        )
    }

    fun popSubMenu(contactIdentifier: String): MenuDefinition? {
        val existing = sessions[contactIdentifier] ?: return null
        if (existing.menuStack.size <= 1) {
            return null
        }
        val newStack = existing.menuStack.dropLast(1)
        sessions[contactIdentifier] = existing.copy(
            menuStack = newStack,
            timestamp = System.currentTimeMillis()
        )
        return newStack.last()
    }

    fun refreshSession(contactIdentifier: String) {
        val existing = sessions[contactIdentifier] ?: return
        sessions[contactIdentifier] = existing.copy(timestamp = System.currentTimeMillis())
    }

    fun clearSession(contactIdentifier: String) {
        sessions.remove(contactIdentifier)
    }

    fun clearAll() {
        sessions.clear()
    }
}
