package com.example.ui.web

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import kotlinx.coroutines.flow.StateFlow

class AutoReplyWebViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    val webServer = app.webServerManager

    val isRunning: StateFlow<Boolean> = webServer.isRunning
    val serverUrl: StateFlow<String> = webServer.serverUrl
    val accessCode: StateFlow<String> = webServer.accessCode

    fun toggleServer() {
        if (isRunning.value) {
            webServer.stopServer()
        } else {
            webServer.startServer(port = 9999, scope = app.applicationScope)
        }
    }
}
