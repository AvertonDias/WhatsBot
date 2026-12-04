package com.example.connection.multidevice

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.connection.evolution.EvolutionApiClient
import com.example.data.repository.MessageRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.audio.AudioTranscriptionService
import com.example.domain.engine.MessageEngine
import com.example.domain.model.ConnectionMode
import com.example.domain.model.IncomingMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class MultiDeviceManager(
    private val context: Context,
    private val audioTranscriptionService: AudioTranscriptionService,
    private val messageRepository: MessageRepository,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default),
    private val messageEngineProvider: () -> MessageEngine
) {

    private val _state = MutableStateFlow(MultiDeviceState())
    val state: StateFlow<MultiDeviceState> = _state.asStateFlow()

    private val evolutionApiClient = EvolutionApiClient()
    private var activeWebView: WebView? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    init {
        scope.launch {
            val url = settingsRepository.evolutionApiUrl.first()
            val inst = settingsRepository.evolutionInstanceName.first()
            val autoConnect = settingsRepository.evolutionAutoConnect.first()
            _state.update { it.copy(apiUrl = url, instanceName = inst) }

            if (autoConnect && url.isNotBlank() && !url.contains("10.0.2.2") && !url.contains("localhost")) {
                refreshEvolutionStatus()
            }
        }
    }

    // ==========================================
    // MÉTODOS DA EVOLUTION API (MULTI-DEVICE)
    // ==========================================

    fun refreshEvolutionStatus() {
        scope.launch {
            val url = settingsRepository.evolutionApiUrl.first()
            val apiKey = settingsRepository.evolutionApiKey.first()
            val inst = settingsRepository.evolutionInstanceName.first()

            if (url.isBlank() || apiKey.isBlank()) {
                _state.update {
                    it.copy(
                        status = MultiDeviceStatus.DISCONNECTED,
                        isConnected = false,
                        apiUrl = url,
                        instanceName = inst,
                        statusMessage = "Informe a URL e a API Key da Evolution API para conectar."
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    status = MultiDeviceStatus.CONNECTING,
                    apiUrl = url,
                    instanceName = inst,
                    statusMessage = "Consultando status da instância '$inst'..."
                )
            }

            val result = evolutionApiClient.checkConnectionState(url, apiKey, inst)
            result.onSuccess { info ->
                if (info.isConnected) {
                    _state.update {
                        it.copy(
                            status = MultiDeviceStatus.CONNECTED,
                            isConnected = true,
                            connectedPhoneNumber = info.ownerJid,
                            profileName = info.profileName,
                            activePairingCode = null,
                            qrCodeBase64 = null,
                            statusMessage = "Conectado via Evolution API (${info.instanceName})"
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            status = MultiDeviceStatus.DISCONNECTED,
                            isConnected = false,
                            statusMessage = "Instância ativa na Evolution API (${info.state}). Aguardando pareamento."
                        )
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        status = MultiDeviceStatus.ERROR,
                        isConnected = false,
                        lastError = err.message,
                        statusMessage = "Não foi possível conectar à Evolution API: ${err.message}"
                    )
                }
            }
        }
    }

    fun requestEvolutionQrCode() {
        scope.launch {
            val url = settingsRepository.evolutionApiUrl.first()
            val apiKey = settingsRepository.evolutionApiKey.first()
            val inst = settingsRepository.evolutionInstanceName.first()

            if (url.isBlank() || apiKey.isBlank()) {
                _state.update {
                    it.copy(
                        status = MultiDeviceStatus.ERROR,
                        statusMessage = "Preencha a URL e a API Key da Evolution API antes de gerar o QR Code."
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    status = MultiDeviceStatus.CONNECTING,
                    statusMessage = "Criando instância e gerando QR Code...",
                    qrCodeBase64 = null,
                    activePairingCode = null
                )
            }

            // Garante que a instância exista
            evolutionApiClient.createInstance(url, apiKey, inst)

            val connectRes = evolutionApiClient.getConnectData(url, apiKey, inst)
            connectRes.onSuccess { data ->
                val base64Clean = data.base64QrCode?.removePrefix("data:image/png;base64,")?.trim()
                _state.update {
                    it.copy(
                        status = MultiDeviceStatus.WAITING_PAIRING_CODE,
                        qrCodeBase64 = base64Clean,
                        statusMessage = "Escaneie o QR Code com a câmera do seu WhatsApp!"
                    )
                }

                // Inicia monitoramento automático para detectar conexão quando o usuário escanear
                startConnectionPolling(url, apiKey, inst)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        status = MultiDeviceStatus.ERROR,
                        lastError = err.message,
                        statusMessage = "Falha ao gerar QR Code: ${err.message}"
                    )
                }
            }
        }
    }

    fun requestEvolutionPairingCode(phoneNumber: String) {
        val cleanPhone = phoneNumber.replace(Regex("[^0-9]"), "")
        scope.launch {
            val url = settingsRepository.evolutionApiUrl.first()
            val apiKey = settingsRepository.evolutionApiKey.first()
            val inst = settingsRepository.evolutionInstanceName.first()

            if (url.isBlank() || apiKey.isBlank()) {
                _state.update {
                    it.copy(
                        status = MultiDeviceStatus.ERROR,
                        statusMessage = "Preencha a URL e a API Key da Evolution API."
                    )
                }
                return@launch
            }

            if (cleanPhone.length < 10) {
                _state.update {
                    it.copy(
                        status = MultiDeviceStatus.ERROR,
                        statusMessage = "Digite o número de telefone com DDI e DDD (ex: 5511999999999)"
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    isRequestingPairingCode = true,
                    status = MultiDeviceStatus.CONNECTING,
                    statusMessage = "Solicitando código de pareamento para $cleanPhone...",
                    activePairingCode = null,
                    qrCodeBase64 = null
                )
            }

            evolutionApiClient.createInstance(url, apiKey, inst)
            val connectRes = evolutionApiClient.getConnectData(url, apiKey, inst, cleanPhone)
            connectRes.onSuccess { data ->
                val code = data.pairingCode ?: data.code ?: "Código gerado"
                _state.update {
                    it.copy(
                        isRequestingPairingCode = false,
                        activePairingCode = code,
                        status = MultiDeviceStatus.WAITING_PAIRING_CODE,
                        statusMessage = "Código de pareamento gerado! Digite no seu WhatsApp."
                    )
                }
                startConnectionPolling(url, apiKey, inst)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isRequestingPairingCode = false,
                        status = MultiDeviceStatus.ERROR,
                        lastError = err.message,
                        statusMessage = "Falha ao solicitar código: ${err.message}"
                    )
                }
            }
        }
    }

    private fun startConnectionPolling(url: String, apiKey: String, inst: String) {
        scope.launch {
            repeat(25) {
                kotlinx.coroutines.delay(3500)
                if (_state.value.isConnected) return@launch
                val check = evolutionApiClient.checkConnectionState(url, apiKey, inst)
                if (check.isSuccess && check.getOrNull()?.isConnected == true) {
                    val info = check.getOrNull()!!
                    _state.update {
                        it.copy(
                            status = MultiDeviceStatus.CONNECTED,
                            isConnected = true,
                            connectedPhoneNumber = info.ownerJid,
                            profileName = info.profileName,
                            activePairingCode = null,
                            qrCodeBase64 = null,
                            statusMessage = "Conectado via Evolution API (${info.instanceName})!"
                        )
                    }
                    return@launch
                }
            }
        }
    }

    fun disconnectEvolution() {
        scope.launch {
            val url = settingsRepository.evolutionApiUrl.first()
            val apiKey = settingsRepository.evolutionApiKey.first()
            val inst = settingsRepository.evolutionInstanceName.first()

            _state.update {
                it.copy(
                    status = MultiDeviceStatus.CONNECTING,
                    statusMessage = "Desconectando da Evolution API..."
                )
            }

            evolutionApiClient.logoutInstance(url, apiKey, inst)
            _state.update {
                it.copy(
                    status = MultiDeviceStatus.DISCONNECTED,
                    isConnected = false,
                    activePairingCode = null,
                    qrCodeBase64 = null,
                    statusMessage = "Instância desconectada com sucesso."
                )
            }
        }
    }

    fun sendTestMessage(recipientPhone: String, messageText: String, onComplete: (Boolean, String) -> Unit) {
        scope.launch {
            val url = settingsRepository.evolutionApiUrl.first()
            val apiKey = settingsRepository.evolutionApiKey.first()
            val inst = settingsRepository.evolutionInstanceName.first()

            _state.update { it.copy(isTestingSend = true, lastTestSendResult = null) }

            val result = evolutionApiClient.sendTextMessage(url, apiKey, inst, recipientPhone, messageText)
            val isSuccess = result.isSuccess
            val msg = if (isSuccess) {
                "Mensagem de teste enviada com sucesso para $recipientPhone!"
            } else {
                "Falha ao enviar: ${result.exceptionOrNull()?.message ?: "Erro desconhecido"}"
            }

            _state.update {
                it.copy(
                    isTestingSend = false,
                    lastTestSendResult = msg,
                    repliesSentCount = if (isSuccess) it.repliesSentCount + 1 else it.repliesSentCount
                )
            }

            mainHandler.post {
                onComplete(isSuccess, msg)
            }
        }
    }

    // ==========================================
    // MÉTODOS DE ENVIO E TRANSCRIÇÃO MULTI-DEVICE
    // ==========================================

    suspend fun sendReply(contactId: String, text: String): Boolean {
        return try {
            val url = settingsRepository.evolutionApiUrl.first()
            val apiKey = settingsRepository.evolutionApiKey.first()
            val inst = settingsRepository.evolutionInstanceName.first()

            if (url.isNotBlank() && apiKey.isNotBlank() && inst.isNotBlank()) {
                val cleanContact = contactId.replace(Regex("[^0-9]"), "")
                if (cleanContact.length >= 8) {
                    val res = evolutionApiClient.sendTextMessage(url, apiKey, inst, cleanContact, text)
                    if (res.isSuccess) {
                        _state.update { current ->
                            val updatedRecent = current.recentTranscriptions.map { item ->
                                if (item.contactId == contactId && item.replySent == null) {
                                    item.copy(replySent = text)
                                } else {
                                    item
                                }
                            }
                            current.copy(
                                repliesSentCount = current.repliesSentCount + 1,
                                recentTranscriptions = updatedRecent
                            )
                        }
                        return true
                    }
                }
            }

            // Fallback para WebView caso esteja em uso
            val safeText = text.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "")

            mainHandler.post {
                activeWebView?.evaluateJavascript(
                    "window.sendWhatsAppMessage && window.sendWhatsAppMessage('$safeText');",
                    null
                )
            }

            _state.update { current ->
                val updatedRecent = current.recentTranscriptions.map { item ->
                    if (item.contactId == contactId && item.replySent == null) {
                        item.copy(replySent = text)
                    } else {
                        item
                    }
                }
                current.copy(
                    repliesSentCount = current.repliesSentCount + 1,
                    recentTranscriptions = updatedRecent
                )
            }

            true
        } catch (e: Exception) {
            Log.e("MultiDeviceManager", "Falha ao enviar resposta", e)
            false
        }
    }

    // ==========================================
    // SUPORTE COMPATÍVEL AO WEBVIEW (LEGADO/OPCIONAL)
    // ==========================================

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(viewContext: Context): WebView {
        val existing = activeWebView
        if (existing != null) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }

        val newWebView = WebView(viewContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                loadWithOverviewMode = true
                useWideViewPort = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            val bridge = WhatsAppWebBridge(
                onStatusChangedListener = { status, details ->
                    mainHandler.post { updateStatus(status, details) }
                },
                onPairingCodeListener = { code ->
                    mainHandler.post { updatePairingCode(code) }
                },
                onTextMessageListener = { id, contactId, senderName, text, isGroup ->
                    handleIncomingText(id, contactId, senderName, text, isGroup)
                },
                onAudioMessageListener = { id, contactId, senderName, audioBase64, mimeType, isGroup ->
                    handleIncomingAudio(id, contactId, senderName, audioBase64, mimeType, isGroup)
                },
                onLogListener = { tag, msg ->
                    Log.d("WA_WEB_$tag", msg)
                }
            )

            addJavascriptInterface(bridge, "AndroidBridge")

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(WhatsAppWebScript.JS_INJECTION, null)
                    val viewportJs = """
                        javascript:(function() {
                            var m = document.querySelector('meta[name="viewport"]');
                            if (!m) {
                                m = document.createElement('meta');
                                m.name = 'viewport';
                                document.head.appendChild(m);
                            }
                            m.content = 'width=device-width, initial-scale=0.85, user-scalable=yes';
                        })()
                    """.trimIndent()
                    view?.evaluateJavascript(viewportJs, null)

                    view?.postDelayed({
                        view.evaluateJavascript(WhatsAppWebScript.JS_INJECTION, null)
                    }, 2500)
                }
            }

            webChromeClient = WebChromeClient()
            loadUrl("https://web.whatsapp.com")
        }

        this.activeWebView = newWebView
        return newWebView
    }

    fun attachWebView(webView: WebView) {
        this.activeWebView = webView
    }

    fun detachWebView() {}

    fun reloadSession() {
        mainHandler.post { activeWebView?.reload() }
        refreshEvolutionStatus()
    }

    fun clearSession() {
        disconnectEvolution()
        mainHandler.post {
            activeWebView?.clearCache(true)
            activeWebView?.clearFormData()
        }
    }

    fun updateStatus(statusStr: String, details: String) {
        val newStatus = when (statusStr.uppercase()) {
            "CONNECTED" -> MultiDeviceStatus.CONNECTED
            "WAITING_PAIRING_CODE" -> MultiDeviceStatus.WAITING_PAIRING_CODE
            "CONNECTING" -> MultiDeviceStatus.CONNECTING
            "ERROR" -> MultiDeviceStatus.ERROR
            else -> MultiDeviceStatus.DISCONNECTED
        }

        _state.update {
            it.copy(
                status = newStatus,
                isConnected = newStatus == MultiDeviceStatus.CONNECTED,
                statusMessage = details.ifBlank {
                    if (newStatus == MultiDeviceStatus.CONNECTED) "Conectado via WhatsApp Multi-Device"
                    else "Aguardando conexão"
                }
            )
        }
    }

    fun updatePairingCode(code: String) {
        val clean = code.replace("-", "").trim().uppercase()
        if (clean == "DOWNLOAD" || clean.length != 8) return

        _state.update {
            it.copy(
                activePairingCode = code,
                isRequestingPairingCode = false,
                status = MultiDeviceStatus.WAITING_PAIRING_CODE,
                statusMessage = "Código de pareamento ativo: $code"
            )
        }
    }

    fun requestPairingWithPhoneNumber(phoneNumber: String) {
        // Tenta primeiro via Evolution API
        requestEvolutionPairingCode(phoneNumber)
    }

    fun handleIncomingText(
        id: String,
        contactId: String,
        senderName: String,
        text: String,
        isGroup: Boolean
    ) {
        scope.launch {
            val currentMode = settingsRepository.connectionMode.first()
            if (currentMode == ConnectionMode.NOTIFICATION) return@launch

            _state.update { it.copy(messagesReceivedCount = it.messagesReceivedCount + 1) }

            val incomingMessage = IncomingMessage(
                id = id.ifBlank { "evolution_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" },
                packageName = "com.whatsapp.web",
                senderName = senderName.ifBlank { contactId },
                senderPhone = if (contactId.matches(Regex("^[0-9+]+$"))) contactId else null,
                conversationId = contactId,
                text = text,
                timestamp = System.currentTimeMillis(),
                isGroup = isGroup,
                rawNotificationKey = "web_$contactId",
                isVoiceNote = false,
                transcribedFromAudio = false
            )

            messageEngineProvider().processMessage(incomingMessage)
        }
    }

    fun handleIncomingAudio(
        id: String,
        contactId: String,
        senderName: String,
        audioBase64: String,
        mimeType: String,
        isGroup: Boolean
    ) {
        scope.launch {
            val currentMode = settingsRepository.connectionMode.first()
            if (currentMode == ConnectionMode.NOTIFICATION) return@launch

            try {
                val isTranscriptionEnabled = settingsRepository.isAudioTranscriptionEnabled.first()
                val language = settingsRepository.audioTranscriptionLanguage.first()

                if (!isTranscriptionEnabled) return@launch

                val audioBytes = Base64.decode(audioBase64, Base64.DEFAULT)
                val transResult = audioTranscriptionService.transcribeAudioBytes(audioBytes, mimeType, language)

                val transcribedText = if (transResult.success && !transResult.transcribedText.isNullOrBlank()) {
                    transResult.transcribedText
                } else {
                    "[Áudio recebido, mas não foi possível transcrever: ${transResult.errorMessage ?: "Sem retorno"}]"
                }

                val logItem = AudioTranscriptionLogItem(
                    id = UUID.randomUUID().toString(),
                    senderName = senderName.ifBlank { contactId },
                    contactId = contactId,
                    timestamp = System.currentTimeMillis(),
                    transcribedText = transcribedText,
                    replySent = null,
                    isSuccess = transResult.success
                )

                _state.update { current ->
                    current.copy(
                        transcribedAudiosCount = current.transcribedAudiosCount + 1,
                        messagesReceivedCount = current.messagesReceivedCount + 1,
                        recentTranscriptions = (listOf(logItem) + current.recentTranscriptions).take(20)
                    )
                }

                val incomingMessage = IncomingMessage(
                    id = "evolution_audio_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                    packageName = "com.whatsapp.web",
                    senderName = senderName.ifBlank { contactId },
                    senderPhone = if (contactId.matches(Regex("^[0-9+]+$"))) contactId else null,
                    conversationId = contactId,
                    text = transcribedText,
                    timestamp = System.currentTimeMillis(),
                    isGroup = isGroup,
                    rawNotificationKey = "web_$contactId",
                    isVoiceNote = true,
                    transcribedFromAudio = true,
                    originalAudioLabel = "Áudio Original WhatsApp (${mimeType})"
                )

                messageEngineProvider().processMessage(incomingMessage)
            } catch (e: Exception) {
                Log.e("MultiDeviceManager", "Erro ao processar áudio MultiDevice", e)
            }
        }
    }
}
