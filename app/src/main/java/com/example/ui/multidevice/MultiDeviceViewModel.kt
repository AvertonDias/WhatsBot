package com.example.ui.multidevice

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.connection.multidevice.MultiDeviceState
import com.example.domain.model.ConnectionMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MultiDeviceViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val multiDeviceManager = app.multiDeviceManager
    private val settingsRepository = app.settingsRepository

    val state: StateFlow<MultiDeviceState> = multiDeviceManager.state

    val connectionMode: StateFlow<ConnectionMode> = settingsRepository.connectionMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ConnectionMode.NOTIFICATION)

    val isFullScreen: StateFlow<Boolean> = settingsRepository.multiDeviceFullScreen
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _apiUrlInput = MutableStateFlow("http://10.0.2.2:8080")
    val apiUrlInput: StateFlow<String> = _apiUrlInput.asStateFlow()

    private val _apiKeyInput = MutableStateFlow("")
    val apiKeyInput: StateFlow<String> = _apiKeyInput.asStateFlow()

    private val _instanceNameInput = MutableStateFlow("WhatsBot")
    val instanceNameInput: StateFlow<String> = _instanceNameInput.asStateFlow()

    private val _phoneNumberInput = MutableStateFlow("")
    val phoneNumberInput: StateFlow<String> = _phoneNumberInput.asStateFlow()

    private val _testPhoneInput = MutableStateFlow("")
    val testPhoneInput: StateFlow<String> = _testPhoneInput.asStateFlow()

    private val _testMessageInput = MutableStateFlow("Olá! Esta é uma mensagem de teste do WhatsBot via Evolution API.")
    val testMessageInput: StateFlow<String> = _testMessageInput.asStateFlow()

    init {
        viewModelScope.launch {
            val savedUrl = settingsRepository.evolutionApiUrl.first()
            if (savedUrl.isNotBlank()) _apiUrlInput.value = savedUrl

            val savedKey = settingsRepository.evolutionApiKey.first()
            if (savedKey.isNotBlank()) _apiKeyInput.value = savedKey

            val savedInstance = settingsRepository.evolutionInstanceName.first()
            if (savedInstance.isNotBlank()) _instanceNameInput.value = savedInstance

            val savedPhone = settingsRepository.multiDevicePhoneNumber.first()
            if (savedPhone.isNotBlank()) {
                _phoneNumberInput.value = savedPhone
                if (_testPhoneInput.value.isBlank()) _testPhoneInput.value = savedPhone
            }
        }
    }

    fun onApiUrlChanged(url: String) {
        _apiUrlInput.value = url
    }

    fun onApiKeyChanged(key: String) {
        _apiKeyInput.value = key
    }

    fun onInstanceNameChanged(name: String) {
        _instanceNameInput.value = name
    }

    fun onPhoneNumberChanged(phone: String) {
        _phoneNumberInput.value = phone
    }

    fun onTestPhoneChanged(phone: String) {
        _testPhoneInput.value = phone
    }

    fun onTestMessageChanged(msg: String) {
        _testMessageInput.value = msg
    }

    fun saveEvolutionSettings() {
        val url = _apiUrlInput.value.trim()
        val key = _apiKeyInput.value.trim()
        val instance = _instanceNameInput.value.trim()

        viewModelScope.launch {
            settingsRepository.setEvolutionApiUrl(url)
            settingsRepository.setEvolutionApiKey(key)
            settingsRepository.setEvolutionInstanceName(instance)
            multiDeviceManager.refreshEvolutionStatus()
        }
    }

    fun refreshStatus() {
        saveEvolutionSettings()
        multiDeviceManager.refreshEvolutionStatus()
    }

    fun requestQrCode() {
        saveEvolutionSettings()
        multiDeviceManager.requestEvolutionQrCode()
    }

    fun requestPairingCode() {
        val phone = _phoneNumberInput.value.trim()
        if (phone.isNotBlank()) {
            viewModelScope.launch {
                settingsRepository.setMultiDevicePhoneNumber(phone)
                settingsRepository.setConnectionMode(ConnectionMode.EVOLUTION_API)
            }
            saveEvolutionSettings()
            multiDeviceManager.requestEvolutionPairingCode(phone)
        }
    }

    fun sendTestMessage(onComplete: (Boolean, String) -> Unit) {
        val phone = _testPhoneInput.value.trim()
        val text = _testMessageInput.value.trim()
        if (phone.isNotBlank() && text.isNotBlank()) {
            multiDeviceManager.sendTestMessage(phone, text, onComplete)
        } else {
            onComplete(false, "Informe o telefone e a mensagem de teste.")
        }
    }

    fun disconnect() {
        multiDeviceManager.disconnectEvolution()
    }

    fun setConnectionMode(mode: ConnectionMode) {
        viewModelScope.launch {
            settingsRepository.setConnectionMode(mode)
        }
    }

    fun setFullScreen(fullScreen: Boolean) {
        viewModelScope.launch {
            settingsRepository.setMultiDeviceFullScreen(fullScreen)
        }
    }

    fun reloadSession() {
        refreshStatus()
    }

    fun clearSession() {
        disconnect()
    }

    fun attachWebView(webView: WebView) {
        multiDeviceManager.attachWebView(webView)
    }

    fun detachWebView() {
        multiDeviceManager.detachWebView()
    }

    fun getOrCreateWebView(context: android.content.Context): WebView {
        return multiDeviceManager.getOrCreateWebView(context)
    }
}
