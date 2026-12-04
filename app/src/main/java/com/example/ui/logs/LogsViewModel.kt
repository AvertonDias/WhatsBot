package com.example.ui.logs

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.data.entity.AutomationLogEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LogFilter(val label: String) {
    ALL("Todos"),
    RECEIVED("Recebidas"),
    SENT("Enviadas"),
    IGNORED("Ignoradas"),
    FAILED("Falhas/Erros")
}

class LogsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val messageRepository = app.messageRepository

    private val _selectedFilter = MutableStateFlow(LogFilter.ALL)
    val selectedFilter = _selectedFilter.asStateFlow()

    private val rawLogs = messageRepository.getRecentLogs(limit = 200)

    val logs: StateFlow<List<AutomationLogEntity>> = combine(rawLogs, _selectedFilter) { logList, filter ->
        when (filter) {
            LogFilter.ALL -> logList
            LogFilter.RECEIVED -> logList.filter { it.action == "MESSAGE_RECEIVED" }
            LogFilter.SENT -> logList.filter { it.action == "REPLY_SENT" }
            LogFilter.IGNORED -> logList.filter {
                it.action == "DUPLICATE_IGNORED" || it.action == "LIMIT_REACHED" || it.action == "CONTACT_BLOCKED" || it.action == "RULE_NOT_MATCHED"
            }
            LogFilter.FAILED -> logList.filter {
                it.action == "REPLY_FAILED" || it.action == "ERROR" || it.error != null
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setFilter(filter: LogFilter) {
        _selectedFilter.value = filter
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            messageRepository.clearAllLogs()
        }
    }
}
