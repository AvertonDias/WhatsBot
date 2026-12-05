package com.example.web

import android.content.Context
import android.util.Log
import com.example.WhatsBotApp
import com.example.domain.ai.AiAssistantSettings
import com.example.domain.ai.AiTone
import com.example.domain.ai.AiUiState
import com.example.domain.model.AutomationRule
import com.example.domain.model.IncomingMessage
import com.example.domain.model.MatchType
import com.example.domain.spreadsheet.SpreadsheetLookupService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class WebServerManager(private val context: Context) {

    private val app = context.applicationContext as WhatsBotApp
    private val ruleRepository = app.ruleRepository
    private val messageEngine = app.messageEngine
    private val settingsRepository = app.settingsRepository
    private val messageRepository = app.messageRepository
    private val customTagRepository = app.customTagRepository

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _serverUrl = MutableStateFlow("Offline")
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _accessCode = MutableStateFlow("Offline")
    val accessCode: StateFlow<String> = _accessCode.asStateFlow()

    private var currentPin: String = ""
    private val authenticatedTokens = ConcurrentHashMap.newKeySet<String>()

    fun getLocalIpAddress(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val networkInterface = interfaces.nextElement()
                if (networkInterface.isLoopback || !networkInterface.isUp) continue

                val addresses = networkInterface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (!address.isLoopbackAddress && address is Inet4Address) {
                        val host = address.hostAddress
                        if (host != null && !host.startsWith("127.")) {
                            return host
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("WebServerManager", "Erro ao obter IP: ${e.message}")
        }
        return "192.168.1.100"
    }

    fun startServer(port: Int = 9999, scope: CoroutineScope): Boolean {
        if (_isRunning.value) return true

        return try {
            val generatedPin = String.format("%06d", Random.nextInt(100000, 999999))
            currentPin = generatedPin
            authenticatedTokens.clear()

            serverSocket = ServerSocket(port)
            val ip = getLocalIpAddress()
            val url = "http://$ip:$port"

            _serverUrl.value = url
            _accessCode.value = generatedPin
            _isRunning.value = true

            serverJob = scope.launch(Dispatchers.IO) {
                while (isActive && _isRunning.value) {
                    try {
                        val socket = serverSocket?.accept() ?: break
                        launch(Dispatchers.IO) {
                            handleClientSocket(socket)
                        }
                    } catch (e: Exception) {
                        if (!_isRunning.value) break
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e("WebServerManager", "Erro ao iniciar servidor na porta $port: ${e.message}", e)
            stopServer()
            false
        }
    }

    fun stopServer() {
        _isRunning.value = false
        _serverUrl.value = "Offline"
        _accessCode.value = "Offline"
        currentPin = ""
        authenticatedTokens.clear()

        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverSocket = null

        serverJob?.cancel()
        serverJob = null
    }

    private suspend fun handleClientSocket(socket: Socket) {
        socket.use { s ->
            var output: OutputStream? = null
            try {
                s.soTimeout = 30_000
                val request = HttpRequestParser.parse(s.getInputStream()) ?: return
                val out = s.getOutputStream()
                output = out

                val rawAuth = request.headers["x-auth-token"]
                    ?: request.headers["authorization"]
                    ?: ""
                val authToken = rawAuth.removePrefix("Bearer ").trim()

                s.soTimeout = 120_000
                routeRequest(
                    method = request.method,
                    path = request.cleanPath,
                    rawPath = request.rawPath,
                    body = request.body,
                    token = authToken,
                    output = out
                )
            } catch (t: Throwable) {
                if (t is CancellationException && t !is TimeoutCancellationException && !_isRunning.value) {
                    throw t
                }
                Log.e("WebServerManager", "Erro na requisição web: ${t.message}", t)
                val out = output
                if (out != null && !s.isClosed) {
                    try {
                        val errJson = JSONObject()
                            .put("success", false)
                            .put("error", t.message ?: "Erro interno no servidor")
                            .toString()
                        sendJsonResponse(out, 500, errJson)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private suspend fun routeRequest(
        method: String,
        path: String,
        rawPath: String,
        body: String,
        token: String,
        output: OutputStream
    ) {
        when {
            method == "OPTIONS" -> {
                sendOptionsResponse(output)
            }

            (method == "GET" && (path == "/" || path == "/index.html")) -> {
                sendHtmlResponse(output, WebDashboardHtml.getHtml())
            }

            (method == "POST" && path == "/api/login") -> {
                try {
                    val json = JSONObject(body)
                    val enteredCode = json.optString("code", "").trim()
                    if (enteredCode == currentPin && currentPin.isNotEmpty()) {
                        val sessionToken = UUID.randomUUID().toString()
                        authenticatedTokens.add(sessionToken)
                        sendJsonResponse(output, 200, """{"success":true,"token":"$sessionToken"}""")
                    } else {
                        sendJsonResponse(output, 401, """{"success":false,"error":"Código de acesso incorreto"}""")
                    }
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"success":false,"error":"JSON inválido"}""")
                }
            }

            (method == "GET" && path == "/api/status") -> {
                val isAuth = authenticatedTokens.contains(token)
                val isAutoEnabled = settingsRepository.isAutomationEnabled.first()
                val rules = ruleRepository.getAllRulesSync()
                val battery = app.batteryTuyaManager.currentBatteryStatus.value
                val tuya = settingsRepository.tuyaSettings.first()

                val statusObj = JSONObject().apply {
                    put("authenticated", isAuth)
                    put("automationEnabled", isAutoEnabled)
                    put("activeRules", rules.count { it.enabled })
                    put("batteryLevel", battery.level)
                    put("batteryCharging", battery.isCharging)
                    put("batteryPlug", battery.plugType)
                    put("tuyaEnabled", tuya.enabled)
                    put("tuyaConfigured", tuya.isConfigured)
                    put("tuyaLastAction", tuya.lastAction ?: "")
                    put("tuyaLastError", tuya.lastError ?: "")
                }

                sendJsonResponse(output, 200, statusObj.toString())
            }

            (method == "GET" && path == "/api/tuya") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                val tuya = settingsRepository.tuyaSettings.first()
                val battery = app.batteryTuyaManager.currentBatteryStatus.value
                val obj = JSONObject().apply {
                    put("enabled", tuya.enabled)
                    put("useBackendProxy", tuya.useBackendProxy)
                    put("backendUrl", tuya.backendUrl)
                    put("backendAuthToken", if (tuya.backendAuthToken.isNotEmpty()) "••••••••" else "")
                    put("hasBackendAuthToken", tuya.backendAuthToken.isNotEmpty())
                    put("clientId", tuya.clientId)
                    put("clientSecret", if (tuya.clientSecret.isNotEmpty()) "••••••••" else "")
                    put("hasClientSecret", tuya.clientSecret.isNotEmpty())
                    put("deviceId", tuya.deviceId)
                    put("region", tuya.region)
                    put("minBattery", tuya.minBatteryLevel)
                    put("maxBattery", tuya.maxBatteryLevel)
                    put("lastAction", tuya.lastAction ?: "")
                    put("lastError", tuya.lastError ?: "")
                    put("batteryLevel", battery.level)
                    put("batteryCharging", battery.isCharging)
                    put("batteryPlug", battery.plugType)
                }
                sendJsonResponse(output, 200, obj.toString())
            }

            (method == "POST" && path == "/api/tuya") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val currentSettings = settingsRepository.tuyaSettings.first()
                    val enabled = json.optBoolean("enabled", currentSettings.enabled)
                    val useBackendProxy = json.optBoolean("useBackendProxy", currentSettings.useBackendProxy)
                    val backendUrl = json.optString("backendUrl", currentSettings.backendUrl)
                    val rawAuthToken = json.optString("backendAuthToken", "")
                    val backendAuthToken = if (rawAuthToken.isNotBlank() && rawAuthToken != "••••••••") rawAuthToken else currentSettings.backendAuthToken
                    val clientId = json.optString("clientId", currentSettings.clientId)
                    val rawSecret = json.optString("clientSecret", "")
                    val clientSecret = if (rawSecret.isNotBlank() && rawSecret != "••••••••") rawSecret else currentSettings.clientSecret
                    val deviceId = json.optString("deviceId", currentSettings.deviceId)
                    val region = json.optString("region", currentSettings.region)
                    val minBattery = json.optInt("minBattery", currentSettings.minBatteryLevel)
                    val maxBattery = json.optInt("maxBattery", currentSettings.maxBatteryLevel)

                    settingsRepository.updateTuyaSettings(
                        enabled = enabled,
                        clientId = clientId,
                        clientSecret = clientSecret,
                        deviceId = deviceId,
                        region = region,
                        minBattery = minBattery,
                        maxBattery = maxBattery,
                        useBackendProxy = useBackendProxy,
                        backendUrl = backendUrl,
                        backendAuthToken = backendAuthToken
                    )
                    sendJsonResponse(output, 200, """{"success":true}""")
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "POST" && path == "/api/tuya/power") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val turnOn = json.optBoolean("turnOn", true)
                    val res = app.batteryTuyaManager.executeManualToggle(turnOn)
                    when (res) {
                        is com.example.domain.tuya.TuyaResult.Success -> {
                            sendJsonResponse(output, 200, """{"success":true,"turnOn":$turnOn,"message":"${res.message ?: ""}"}""")
                        }
                        is com.example.domain.tuya.TuyaResult.Error -> {
                            sendJsonResponse(output, 400, """{"success":false,"error":"${res.error}"}""")
                        }
                    }
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, JSONObject().put("error", e.message ?: "Erro ao acionar tomada").toString())
                }
            }

            (method == "GET" && path == "/api/ai") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val ai = settingsRepository.aiAssistantSettings.first()
                    val audioEnabled = settingsRepository.isAudioTranscriptionEnabled.first()
                    val audioLang = settingsRepository.audioTranscriptionLanguage.first()

                    val sheetsArray = JSONArray()
                    val sheetNamesObj = JSONObject()
                    ai.knowledgeSpreadsheetUrls.forEach { u ->
                        sheetsArray.put(u)
                        val cachedName = SpreadsheetLookupService.getCachedSpreadsheetName(u)
                        if (!cachedName.isNullOrBlank()) {
                            sheetNamesObj.put(u, cachedName)
                        }
                    }

                    val tonesArray = JSONArray()
                    AiTone.entries.forEach { tone ->
                        tonesArray.put(
                            JSONObject().apply {
                                put("value", tone.name)
                                put("label", tone.label)
                                put("instruction", tone.instruction)
                            }
                        )
                    }

                    val handoffKeywordsArr = JSONArray()
                    ai.handoffHumanKeywords.forEach { handoffKeywordsArr.put(it) }
                    val defaultHandoffKeywordsArr = JSONArray()
                    AiAssistantSettings.DEFAULT_HANDOFF_KEYWORDS.forEach { defaultHandoffKeywordsArr.put(it) }

                    val obj = JSONObject().apply {
                        put("aiTriggersEnabled", ai.aiTriggersEnabled)
                        put("enhanceTextRulesWithAi", ai.enhanceTextRulesWithAi)
                        put("autoReplyOnNoMatch", ai.autoReplyOnNoMatch)
                        put("includeRulesContext", ai.includeRulesContext)
                        put("replyInGroups", ai.replyInGroups)
                        put("tone", ai.tone.name)
                        put("availableTones", tonesArray)
                        put("systemPrompt", ai.systemPrompt)
                        put("defaultSystemPrompt", AiAssistantSettings.DEFAULT_SYSTEM_PROMPT)
                        put("addAiSignature", ai.addAiSignature)
                        put("knowledgeSpreadsheetUrls", sheetsArray)
                        put("spreadsheetNames", sheetNamesObj)
                        put("audioTranscriptionEnabled", audioEnabled)
                        put("audioTranscriptionLanguage", audioLang)
                        put("assistantName", ai.assistantName)
                        put("defaultAssistantName", AiAssistantSettings.DEFAULT_ASSISTANT_NAME)
                        put("ownerName", ai.ownerName)
                        put("defaultOwnerName", AiAssistantSettings.DEFAULT_OWNER_NAME)
                        put("greetingEnabled", ai.greetingEnabled)
                        put("greetingTemplate", ai.greetingTemplate)
                        put("defaultGreetingTemplate", AiAssistantSettings.DEFAULT_GREETING_TEMPLATE)
                        put("greetOnlyOnFirstContact", ai.greetOnlyOnFirstContact)
                        put("greetingInactivityHours", ai.greetingInactivityHours)
                        put("handoffEnabled", ai.handoffEnabled)
                        put("handoffMessage", ai.handoffMessage)
                        put("defaultHandoffMessage", AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE)
                        put("handoffHumanKeywords", handoffKeywordsArr)
                        put("defaultHandoffKeywords", defaultHandoffKeywordsArr)
                        put("handoffAutoResumeHours", ai.handoffAutoResumeHours)
                        put("handoffNotifyOnTransfer", ai.handoffNotifyOnTransfer)
                    }
                    sendJsonResponse(output, 200, obj.toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, JSONObject().put("error", e.message ?: "Erro ao carregar IA").toString())
                }
            }

            (method == "POST" && path == "/api/ai") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val current = settingsRepository.aiAssistantSettings.first()

                    val toneName = json.optString("tone", current.tone.name)
                    val tone = runCatching { AiTone.valueOf(toneName) }.getOrDefault(current.tone)

                    val rawPrompt = if (json.optBoolean("resetPrompt", false)) {
                        AiAssistantSettings.DEFAULT_SYSTEM_PROMPT
                    } else {
                        json.optString("systemPrompt", current.systemPrompt)
                            .ifBlank { AiAssistantSettings.DEFAULT_SYSTEM_PROMPT }
                    }

                    val sheetsList = if (json.has("knowledgeSpreadsheetUrls")) {
                        val arr = json.optJSONArray("knowledgeSpreadsheetUrls")
                        val list = mutableListOf<String>()
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val u = arr.optString(i, "").trim()
                                if (u.isNotBlank()) list.add(u)
                            }
                        }
                        list.distinct()
                    } else {
                        current.knowledgeSpreadsheetUrls
                    }

                    val keywordsList = if (json.has("handoffHumanKeywords")) {
                        val arr = json.optJSONArray("handoffHumanKeywords")
                        val list = mutableListOf<String>()
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val kw = arr.optString(i, "").trim()
                                if (kw.isNotBlank()) list.add(kw)
                            }
                        } else {
                            val rawStr = json.optString("handoffHumanKeywords", "")
                            rawStr.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { list.add(it) }
                        }
                        list.distinct()
                    } else {
                        current.handoffHumanKeywords
                    }

                    val updated = AiAssistantSettings(
                        aiTriggersEnabled = json.optBoolean("aiTriggersEnabled", current.aiTriggersEnabled),
                        enhanceTextRulesWithAi = json.optBoolean("enhanceTextRulesWithAi", current.enhanceTextRulesWithAi),
                        autoReplyOnNoMatch = json.optBoolean("autoReplyOnNoMatch", current.autoReplyOnNoMatch),
                        includeRulesContext = json.optBoolean("includeRulesContext", current.includeRulesContext),
                        replyInGroups = json.optBoolean("replyInGroups", current.replyInGroups),
                        tone = tone,
                        systemPrompt = rawPrompt,
                        addAiSignature = json.optBoolean("addAiSignature", current.addAiSignature),
                        knowledgeSpreadsheetUrls = sheetsList,
                        assistantName = json.optString("assistantName", current.assistantName)
                            .trim().ifBlank { AiAssistantSettings.DEFAULT_ASSISTANT_NAME },
                        ownerName = json.optString("ownerName", current.ownerName)
                            .trim().ifBlank { AiAssistantSettings.DEFAULT_OWNER_NAME },
                        greetingEnabled = json.optBoolean("greetingEnabled", current.greetingEnabled),
                        greetingTemplate = json.optString("greetingTemplate", current.greetingTemplate)
                            .ifBlank { AiAssistantSettings.DEFAULT_GREETING_TEMPLATE },
                        greetOnlyOnFirstContact = json.optBoolean("greetOnlyOnFirstContact", current.greetOnlyOnFirstContact),
                        greetingInactivityHours = json.optInt("greetingInactivityHours", current.greetingInactivityHours).coerceIn(1, 720),
                        handoffEnabled = json.optBoolean("handoffEnabled", current.handoffEnabled),
                        handoffMessage = json.optString("handoffMessage", current.handoffMessage)
                            .ifBlank { AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE },
                        handoffHumanKeywords = keywordsList,
                        handoffAutoResumeHours = json.optInt("handoffAutoResumeHours", current.handoffAutoResumeHours).coerceIn(1, 720),
                        handoffNotifyOnTransfer = json.optBoolean("handoffNotifyOnTransfer", current.handoffNotifyOnTransfer)
                    )
                    settingsRepository.updateAiAssistantSettings(updated)

                    if (json.has("audioTranscriptionEnabled")) {
                        settingsRepository.setAudioTranscriptionEnabled(json.optBoolean("audioTranscriptionEnabled", true))
                    }
                    if (json.has("audioTranscriptionLanguage")) {
                        val lang = json.optString("audioTranscriptionLanguage", "Português (Brasil)").trim()
                        if (lang.isNotBlank()) {
                            settingsRepository.setAudioTranscriptionLanguage(lang)
                        }
                    }

                    sendJsonResponse(output, 200, JSONObject().put("success", true).toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, JSONObject().put("success", false).put("error", e.message ?: "JSON inválido").toString())
                }
            }

            (method == "GET" && path == "/api/handoffs") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val ai = settingsRepository.aiAssistantSettings.first()
                    app.handoffManager.purgeExpired(ai.handoffAutoResumeHours)
                    val arr = JSONArray()
                    val sdf = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
                    app.handoffManager.activeHandoffs.value.forEach { h ->
                        arr.put(
                            JSONObject().apply {
                                put("contactIdentifier", h.contactIdentifier)
                                put("displayName", h.displayName)
                                put("conversationKey", h.conversationKey)
                                put("startedAtMs", h.startedAtMs)
                                put("lastMessageAtMs", h.lastMessageAtMs)
                                put("timeFormatted", sdf.format(java.util.Date(h.lastMessageAtMs)))
                                put("reason", h.reason.name)
                                put("reasonLabel", h.reason.label)
                                put("lastMessageSnippet", h.lastMessageSnippet)
                            }
                        )
                    }
                    sendJsonResponse(output, 200, arr.toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, JSONObject().put("error", e.message ?: "Erro ao listar atendimentos").toString())
                }
            }

            (method == "POST" && path == "/api/handoffs/resume") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val contactId = json.optString("contactIdentifier", "").trim()
                    if (contactId.isBlank()) {
                        sendJsonResponse(output, 400, JSONObject().put("success", false).put("error", "Contato inválido").toString())
                        return
                    }
                    val resumed = messageEngine.resumeHandoff(contactId)
                    sendJsonResponse(output, 200, JSONObject().put("success", resumed).toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, JSONObject().put("success", false).put("error", e.message ?: "Erro ao retomar bot").toString())
                }
            }

            (method == "POST" && path == "/api/ai/spreadsheets/verify") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val arr = json.optJSONArray("urls")
                    val urls = mutableListOf<String>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val u = arr.optString(i, "").trim()
                            if (u.isNotBlank()) urls.add(u)
                        }
                    }
                    val statuses = SpreadsheetLookupService.inspectKnowledgeSpreadsheets(urls)
                    val statusArray = JSONArray()
                    statuses.forEach { st ->
                        val headersArr = JSONArray()
                        st.headers.forEach { headersArr.put(it) }
                        statusArray.put(
                            JSONObject().apply {
                                put("urlOrSource", st.urlOrSource)
                                put("success", st.success)
                                put("name", st.name ?: "")
                                put("rowCount", st.rowCount)
                                put("headers", headersArr)
                                put("errorMessage", st.errorMessage ?: "")
                            }
                        )
                    }
                    sendJsonResponse(
                        output,
                        200,
                        JSONObject().put("success", true).put("statuses", statusArray).toString()
                    )
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, JSONObject().put("success", false).put("error", e.message ?: "Erro ao verificar planilhas").toString())
                }
            }

            (method == "POST" && path == "/api/ai/test") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val sampleMessage = json.optString("message", "").trim()
                    if (sampleMessage.isBlank()) {
                        sendJsonResponse(output, 400, JSONObject().put("success", false).put("error", "Digite uma mensagem de exemplo para testar a IA.").toString())
                        return
                    }
                    val sampleSenderName = json.optString("senderName", "Maria Silva").trim().ifBlank { "Maria Silva" }
                    val saved = settingsRepository.aiAssistantSettings.first()
                    val draftJson = json.optJSONObject("draftSettings")
                    val effectiveSettings = if (draftJson != null) {
                        val toneName = draftJson.optString("tone", saved.tone.name)
                        val tone = runCatching { AiTone.valueOf(toneName) }.getOrDefault(saved.tone)
                        val sheets = if (draftJson.has("knowledgeSpreadsheetUrls")) {
                            val arr = draftJson.optJSONArray("knowledgeSpreadsheetUrls")
                            val list = mutableListOf<String>()
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val u = arr.optString(i, "").trim()
                                    if (u.isNotBlank()) list.add(u)
                                }
                            }
                            list.distinct()
                        } else {
                            saved.knowledgeSpreadsheetUrls
                        }
                        saved.copy(
                            aiTriggersEnabled = draftJson.optBoolean("aiTriggersEnabled", saved.aiTriggersEnabled),
                            enhanceTextRulesWithAi = draftJson.optBoolean("enhanceTextRulesWithAi", saved.enhanceTextRulesWithAi),
                            autoReplyOnNoMatch = draftJson.optBoolean("autoReplyOnNoMatch", saved.autoReplyOnNoMatch),
                            includeRulesContext = draftJson.optBoolean("includeRulesContext", saved.includeRulesContext),
                            replyInGroups = draftJson.optBoolean("replyInGroups", saved.replyInGroups),
                            tone = tone,
                            systemPrompt = draftJson.optString("systemPrompt", saved.systemPrompt)
                                .ifBlank { AiAssistantSettings.DEFAULT_SYSTEM_PROMPT },
                            addAiSignature = draftJson.optBoolean("addAiSignature", saved.addAiSignature),
                            knowledgeSpreadsheetUrls = sheets,
                            assistantName = draftJson.optString("assistantName", saved.assistantName)
                                .trim().ifBlank { saved.assistantName },
                            ownerName = draftJson.optString("ownerName", saved.ownerName)
                                .trim().ifBlank { saved.ownerName },
                            greetingEnabled = draftJson.optBoolean("greetingEnabled", saved.greetingEnabled),
                            greetingTemplate = draftJson.optString("greetingTemplate", saved.greetingTemplate)
                                .ifBlank { saved.greetingTemplate },
                            greetOnlyOnFirstContact = draftJson.optBoolean("greetOnlyOnFirstContact", saved.greetOnlyOnFirstContact),
                            greetingInactivityHours = draftJson.optInt("greetingInactivityHours", saved.greetingInactivityHours).coerceIn(1, 720)
                        )
                    } else {
                        saved
                    }

                    val activeRules = ruleRepository.getEnabledRulesSync()
                    var replyResult = ""
                    var errorResult: String? = null
                    app.aiReplyService.streamTestReply(
                        sampleIncomingText = sampleMessage,
                        settings = effectiveSettings,
                        activeRules = activeRules,
                        sampleSenderName = sampleSenderName
                    ).collect { uiState ->
                        when (uiState) {
                            is AiUiState.Success -> replyResult = uiState.text
                            is AiUiState.Error -> errorResult = uiState.message
                            else -> Unit
                        }
                    }

                    if (errorResult != null) {
                        sendJsonResponse(
                            output,
                            400,
                            JSONObject().put("success", false).put("error", errorResult).toString()
                        )
                    } else if (replyResult.isBlank()) {
                        sendJsonResponse(
                            output,
                            500,
                            JSONObject().put("success", false).put("error", "O modelo de IA não retornou nenhuma resposta.").toString()
                        )
                    } else {
                        sendJsonResponse(
                            output,
                            200,
                            JSONObject().put("success", true).put("reply", replyResult).toString()
                        )
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException && t !is TimeoutCancellationException && !_isRunning.value) {
                        throw t
                    }
                    Log.e("WebServerManager", "Erro em /api/ai/test: ${t.message}", t)
                    sendJsonResponse(
                        output,
                        500,
                        JSONObject().put("success", false).put("error", t.message ?: "Falha ao testar IA").toString()
                    )
                }
            }

            (method == "GET" && path == "/api/rules") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                val rules = ruleRepository.getAllRulesSync()
                val array = JSONArray()
                rules.forEach { item ->
                    val rObj = JSONObject()
                    rObj.put("id", item.id)
                    rObj.put("name", item.name)
                    rObj.put("enabled", item.enabled)
                    rObj.put("priority", item.priority)
                    rObj.put("matchType", item.matchType.name)
                    rObj.put("responseType", item.responseType)
                    rObj.put("responseText", item.responseText)

                    val isMenuType = item.responseType.equals("MENU", ignoreCase = true)
                    val rawMenu = if (item.menuData.isNotBlank()) item.menuData else if (isMenuType) item.responseText else ""
                    if (rawMenu.isNotBlank() || isMenuType) {
                        try {
                            val menuDef = com.example.domain.model.MenuDefinition.fromJson(rawMenu)
                            val menuJsonStr = menuDef.toJson()
                            rObj.put("menuData", menuJsonStr)
                            val menuJsonObj = JSONObject(menuJsonStr)
                            rObj.put("interactiveMenu", menuJsonObj)
                            rObj.put("menuDefinition", menuJsonObj)
                        } catch (_: Exception) {
                            rObj.put("menuData", rawMenu)
                        }
                    } else {
                        rObj.put("menuData", "")
                    }
                    rObj.put("delayMin", item.delayMin)
                    rObj.put("delayMax", item.delayMax)
                    rObj.put("recipientTarget", item.recipientTarget)
                    rObj.put("applyToPrivate", item.applyToPrivate)
                    rObj.put("applyToGroups", item.applyToGroups)
                    rObj.put("specificContactsType", item.specificContactsType)
                    rObj.put("specificContacts", item.specificContacts)
                    rObj.put("ignoredContactsType", item.ignoredContactsType)
                    rObj.put("ignoredContacts", item.ignoredContacts)
                    rObj.put("connectToSpreadsheet", item.connectToSpreadsheet)
                    rObj.put("spreadsheetUrl", item.spreadsheetUrl)
                    rObj.put("spreadsheetIdColumn", item.spreadsheetIdColumn)
                    rObj.put("spreadsheetResultColumn", item.spreadsheetResultColumn)
                    rObj.put("scheduleEnabled", item.scheduleEnabled)
                    rObj.put("startTime", item.startTime ?: "")
                    rObj.put("endTime", item.endTime ?: "")

                    val pArray = JSONArray()
                    item.patterns.forEach { p ->
                        pArray.put(p)
                    }
                    rObj.put("patterns", pArray)
                    array.put(rObj)
                }
                sendJsonResponse(output, 200, array.toString())
            }

            ((method == "POST" || method == "PUT") && path == "/api/rules") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val id = json.optLong("id", 0L)
                    val name = json.optString("name", if (id > 0L) "Regra #$id" else "Nova Regra Web").trim()
                    val enabled = json.optBoolean("enabled", true)
                    val priority = json.optInt("priority", 10)
                    val matchTypeStr = json.optString("matchType", "CONTAINS")
                    val matchType = MatchType.fromString(matchTypeStr)

                    val patternsList = mutableListOf<String>()
                    val patternsArray = json.optJSONArray("patterns")
                    if (patternsArray != null) {
                        for (i in 0 until patternsArray.length()) {
                            val p = patternsArray.optString(i, "").trim()
                            if (p.isNotEmpty()) patternsList.add(p)
                        }
                    } else {
                        val patternStr = json.optString("pattern", "")
                        if (patternStr.isNotBlank()) {
                            patternStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { patternsList.add(it) }
                        }
                    }

                    val responseType = json.optString("responseType", "TEXT")
                    val responseText = json.optString("responseText", json.optString("reply", ""))
                    val menuData = when {
                        json.optJSONObject("menuDefinition") != null -> json.getJSONObject("menuDefinition").toString()
                        json.optJSONObject("interactiveMenu") != null -> json.getJSONObject("interactiveMenu").toString()
                        json.optJSONObject("menuData") != null -> json.getJSONObject("menuData").toString()
                        json.optJSONObject("menu") != null -> json.getJSONObject("menu").toString()
                        json.optString("menuData", "").isNotBlank() -> json.optString("menuData", "")
                        json.optString("interactiveMenu", "").isNotBlank() -> json.optString("interactiveMenu", "")
                        json.optString("menuDefinition", "").isNotBlank() -> json.optString("menuDefinition", "")
                        responseType.equals("MENU", ignoreCase = true) && responseText.trim().startsWith("{") -> responseText.trim()
                        else -> ""
                    }
                    val delayMin = json.optInt("delayMin", 2)
                    val delayMax = json.optInt("delayMax", 4)

                    val recipientTarget = json.optString("recipientTarget", "INDIVIDUALS")
                    val applyToPrivate = recipientTarget == "INDIVIDUALS" || recipientTarget == "BOTH"
                    val applyToGroups = recipientTarget == "GROUPS" || recipientTarget == "BOTH"

                    val specificContactsType = json.optString("specificContactsType", "CONTAINS")
                    val specificContacts = json.optString("specificContacts", "")
                    val ignoredContactsType = json.optString("ignoredContactsType", "CONTAINS")
                    val ignoredContacts = json.optString("ignoredContacts", "")

                    val connectToSpreadsheet = json.optBoolean("connectToSpreadsheet", false)
                    val spreadsheetUrl = json.optString("spreadsheetUrl", "")
                    val spreadsheetIdColumn = json.optString("spreadsheetIdColumn", "")
                    val spreadsheetResultColumn = json.optString("spreadsheetResultColumn", "")

                    val scheduleEnabled = json.optBoolean("scheduleEnabled", false)
                    val startTime = json.optString("startTime").takeIf { it.isNotBlank() && it != "null" }
                    val endTime = json.optString("endTime").takeIf { it.isNotBlank() && it != "null" }

                    val existingRule = if (id > 0L) ruleRepository.getRuleById(id) else null

                    val rule = AutomationRule(
                        id = id,
                        name = name,
                        enabled = enabled,
                        priority = priority,
                        matchType = matchType,
                        patterns = patternsList,
                        responseType = responseType,
                        responseText = responseText,
                        menuData = menuData,
                        delayMin = delayMin,
                        delayMax = delayMax,
                        applyToGroups = applyToGroups,
                        applyToPrivate = applyToPrivate,
                        recipientTarget = recipientTarget,
                        specificContactsType = specificContactsType,
                        specificContacts = specificContacts,
                        ignoredContactsType = ignoredContactsType,
                        ignoredContacts = ignoredContacts,
                        connectToSpreadsheet = connectToSpreadsheet,
                        spreadsheetUrl = spreadsheetUrl,
                        spreadsheetIdColumn = spreadsheetIdColumn,
                        spreadsheetResultColumn = spreadsheetResultColumn,
                        scheduleEnabled = scheduleEnabled,
                        startTime = startTime,
                        endTime = endTime,
                        createdAt = existingRule?.createdAt ?: System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )

                    val savedId = ruleRepository.saveRule(rule)
                    sendJsonResponse(output, 200, """{"success":true,"id":$savedId}""")
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"success":false,"error":"${e.message}"}""")
                }
            }

            (method == "POST" && path == "/api/rules/toggle") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val id = json.getLong("id")
                    val isEnabled = json.getBoolean("isEnabled")
                    ruleRepository.setRuleEnabled(id, isEnabled)
                    sendJsonResponse(output, 200, """{"success":true}""")
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"success":false,"error":"${e.message}"}""")
                }
            }

            (method == "DELETE" && path.startsWith("/api/rules")) -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val ruleIdStr = path.substringAfter("/api/rules/").substringBefore("?")
                    val ruleId = ruleIdStr.toLongOrNull()
                    if (ruleId != null) {
                        ruleRepository.deleteRule(ruleId)
                        sendJsonResponse(output, 200, """{"success":true}""")
                    } else {
                        sendJsonResponse(output, 400, """{"error":"ID de regra inválido"}""")
                    }
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "POST" && path == "/api/simulate") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val messageText = json.optString("text", "")
                    val sender = json.optString("sender", "Contato Teste").trim().ifEmpty { "Contato Teste" }
                    val phone = json.optString("phone", "+55 11 98888-7777").trim().ifEmpty { "+55 11 98888-7777" }
                    val isGroup = json.optBoolean("isGroup", false)

                    val incoming = IncomingMessage(
                        id = UUID.randomUUID().toString(),
                        packageName = "com.whatsapp",
                        senderName = sender,
                        senderPhone = phone,
                        conversationId = sender,
                        text = messageText,
                        timestamp = System.currentTimeMillis(),
                        isGroup = isGroup,
                        rawNotificationKey = "web_sim"
                    )

                    val simResult = messageEngine.simulateMessage(incoming)
                    val resObj = JSONObject()
                    resObj.put("matched", simResult.matchResult.matched)
                    resObj.put("ruleName", simResult.matchResult.rule?.name ?: "")
                    resObj.put("replyText", simResult.generatedReply?.text ?: "Nenhuma regra correspondente encontrada.")
                    sendJsonResponse(output, 200, resObj.toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "POST" && path == "/api/automation/toggle") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val enabled = json.optBoolean("enabled", true)
                    settingsRepository.setAutomationEnabled(enabled)
                    sendJsonResponse(output, 200, """{"success":true,"automationEnabled":$enabled}""")
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"success":false,"error":"${e.message}"}""")
                }
            }

            (method == "GET" && path.startsWith("/api/stats")) -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val messages = messageRepository.getAllMessagesDirect()
                    var totalIncoming = 0
                    var totalOutgoing = 0
                    var indIncoming = 0
                    var indOutgoing = 0
                    var grpIncoming = 0
                    var grpOutgoing = 0

                    val indMap = mutableMapOf<String, Pair<Int, Int>>()
                    val grpMap = mutableMapOf<String, Pair<Int, Int>>()

                    for (m in messages) {
                        val isIncoming = m.direction == "INCOMING"
                        if (isIncoming) totalIncoming++ else totalOutgoing++

                        val name = m.senderName?.ifBlank { m.conversationId } ?: m.conversationId
                        val isGroup = m.isGroup || m.conversationId.contains("@g.us") || name.startsWith("Grupo", ignoreCase = true) || name.contains("Grupo", ignoreCase = true)

                        if (isGroup) {
                            if (isIncoming) grpIncoming++ else grpOutgoing++
                            val prev = grpMap[name] ?: Pair(0, 0)
                            grpMap[name] = if (isIncoming) prev.copy(first = prev.first + 1) else prev.copy(second = prev.second + 1)
                        } else {
                            if (isIncoming) indIncoming++ else indOutgoing++
                            val prev = indMap[name] ?: Pair(0, 0)
                            indMap[name] = if (isIncoming) prev.copy(first = prev.first + 1) else prev.copy(second = prev.second + 1)
                        }
                    }

                    val res = JSONObject()
                    val totalObj = JSONObject().apply {
                        put("incoming", totalIncoming)
                        put("outgoing", totalOutgoing)
                    }
                    val indObj = JSONObject().apply {
                        put("incoming", indIncoming)
                        put("outgoing", indOutgoing)
                    }
                    val grpObj = JSONObject().apply {
                        put("incoming", grpIncoming)
                        put("outgoing", grpOutgoing)
                    }

                    val indArray = JSONArray()
                    indMap.toList().sortedByDescending { it.second.first + it.second.second }.forEach { (name, counts) ->
                        val obj = JSONObject()
                        obj.put("name", name)
                        obj.put("incoming", counts.first)
                        obj.put("outgoing", counts.second)
                        indArray.put(obj)
                    }

                    val grpArray = JSONArray()
                    grpMap.toList().sortedByDescending { it.second.first + it.second.second }.forEach { (name, counts) ->
                        val obj = JSONObject()
                        obj.put("name", name)
                        obj.put("incoming", counts.first)
                        obj.put("outgoing", counts.second)
                        grpArray.put(obj)
                    }

                    res.put("total", totalObj)
                    res.put("individuals", indObj)
                    res.put("groups", grpObj)
                    res.put("individualsList", indArray)
                    res.put("groupsList", grpArray)

                    sendJsonResponse(output, 200, res.toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "GET" && path == "/api/tags") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val tags = customTagRepository.getAllTags()
                    val array = JSONArray()
                    tags.forEach { t ->
                        val obj = JSONObject()
                        obj.put("id", t.id)
                        obj.put("tag", t.tag)
                        obj.put("message", t.message)
                        array.put(obj)
                    }
                    sendJsonResponse(output, 200, array.toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            ((method == "POST" || method == "PUT") && path == "/api/tags") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val json = JSONObject(body)
                    val id = json.optString("id", UUID.randomUUID().toString())
                    val tag = json.optString("tag", "").trim()
                    val message = json.optString("message", "").trim()
                    if (tag.isEmpty()) {
                        sendJsonResponse(output, 400, """{"error":"Nome da etiqueta não pode ser vazio"}""")
                        return
                    }
                    val saved = customTagRepository.saveTag(com.example.domain.model.CustomTag(id = id, tag = tag, message = message))
                    sendJsonResponse(output, 200, """{"success":true,"id":"${saved.id}","tag":"${saved.tag}"}""")
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "DELETE" && path.startsWith("/api/tags")) -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val tagId = path.substringAfter("/api/tags/").substringBefore("?").trim()
                    val deleted = customTagRepository.deleteTag(tagId)
                    sendJsonResponse(output, 200, """{"success":$deleted}""")
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "GET" && path.startsWith("/api/reports")) -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val query = if (rawPath.contains("?")) rawPath.substringAfter("?") else ""
                    val queryParams = parseQueryParams(query)
                    val typeFilter = queryParams["type"] ?: "INDIVIDUAL" // INDIVIDUAL, GROUP, ALL
                    val dateFilter = queryParams["dateFilter"] == "true"
                    val startDateStr = queryParams["startDate"] // YYYY-MM-DD
                    val endDateStr = queryParams["endDate"]     // YYYY-MM-DD

                    val allMessages = messageRepository.getAllMessagesDirect()
                    val filtered = allMessages.filter { msg ->
                        // Filter out any WhatsApp system/sync notifications
                        if (msg.senderName.equals("WhatsApp", ignoreCase = true) ||
                            msg.text.startsWith("Novas mensagens:", ignoreCase = true) ||
                            msg.text.startsWith("Procurando novas mensagens", ignoreCase = true)
                        ) {
                            return@filter false
                        }

                        val name = msg.senderName?.ifBlank { msg.conversationId } ?: msg.conversationId
                        val isGroup = msg.isGroup || msg.conversationId.contains("@g.us") || name.startsWith("Grupo", ignoreCase = true) || name.contains("Grupo", ignoreCase = true)

                        val matchType = when (typeFilter.uppercase()) {
                            "INDIVIDUAL" -> !isGroup
                            "GROUP" -> isGroup
                            else -> true
                        }

                        if (!matchType) return@filter false

                        if (dateFilter && (!startDateStr.isNullOrBlank() || !endDateStr.isNullOrBlank())) {
                            val msgDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(msg.timestamp))
                            if (!startDateStr.isNullOrBlank() && msgDate < startDateStr) return@filter false
                            if (!endDateStr.isNullOrBlank() && msgDate > endDateStr) return@filter false
                        }

                        true
                    }

                    val array = JSONArray()
                    val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
                    filtered.forEach { m ->
                        val obj = JSONObject()
                        obj.put("id", m.id)
                        obj.put("sender", m.senderName?.ifBlank { m.conversationId } ?: m.conversationId)
                        obj.put("direction", m.direction)
                        obj.put("text", m.text)
                        obj.put("isGroup", m.isGroup)
                        obj.put("timestamp", m.timestamp)
                        obj.put("dateFormatted", sdf.format(java.util.Date(m.timestamp)))
                        array.put(obj)
                    }

                    sendJsonResponse(output, 200, array.toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "POST" && path == "/api/reports/reset") -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    messageRepository.clearAllMessages()
                    sendJsonResponse(output, 200, """{"success":true}""")
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            (method == "GET" && path.startsWith("/api/export/csv")) -> {
                if (!authenticatedTokens.contains(token)) {
                    sendJsonResponse(output, 401, """{"error":"Não autorizado"}""")
                    return
                }
                try {
                    val messages = messageRepository.getAllMessagesDirect()
                    val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
                    val sb = StringBuilder()
                    // UTF-8 BOM for Microsoft Excel compatibility
                    sb.append("\uFEFF")
                    sb.append("\"Data/Hora\",\"Tipo\",\"Remetente / Grupo\",\"Direção\",\"Mensagem\"\r\n")

                    for (m in messages) {
                        if (m.senderName.equals("WhatsApp", ignoreCase = true) ||
                            m.text.startsWith("Novas mensagens:", ignoreCase = true) ||
                            m.text.startsWith("Procurando novas mensagens", ignoreCase = true)
                        ) {
                            continue
                        }

                        val name = m.senderName?.ifBlank { m.conversationId } ?: m.conversationId
                        val isGroup = m.isGroup || m.conversationId.contains("@g.us") || name.startsWith("Grupo", ignoreCase = true)
                        val typeStr = if (isGroup) "Grupo" else "Individual"
                        val dirStr = if (m.direction == "INCOMING") "Recebida" else "Resposta Enviada"
                        val cleanText = m.text.replace("\"", "\"\"").replace("\n", " ")

                        sb.append("\"").append(sdf.format(java.util.Date(m.timestamp))).append("\",")
                        sb.append("\"").append(typeStr).append("\",")
                        sb.append("\"").append(name.replace("\"", "\"\"")).append("\",")
                        sb.append("\"").append(dirStr).append("\",")
                        sb.append("\"").append(cleanText).append("\"\r\n")
                    }

                    sendCsvResponse(output, "relatorio_whatsbot_${System.currentTimeMillis()}.csv", sb.toString())
                } catch (e: Exception) {
                    sendJsonResponse(output, 400, """{"error":"${e.message}"}""")
                }
            }

            else -> {
                sendJsonResponse(output, 404, """{"error":"Not Found"}""")
            }
        }
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        if (query.isBlank()) return map
        val pairs = query.split("&")
        for (p in pairs) {
            val idx = p.indexOf("=")
            if (idx > 0) {
                val key = java.net.URLDecoder.decode(p.substring(0, idx), "UTF-8")
                val value = java.net.URLDecoder.decode(p.substring(idx + 1), "UTF-8")
                map[key] = value
            }
        }
        return map
    }

    private fun sendCsvResponse(output: OutputStream, filename: String, csv: String) {
        val bytes = csv.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/csv; charset=UTF-8\r\n" +
                "Content-Disposition: attachment; filename=\"$filename\"\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n" +
                "\r\n"
        output.write(header.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun sendHtmlResponse(output: OutputStream, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/html; charset=UTF-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n" +
                "\r\n"
        output.write(header.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun sendOptionsResponse(output: OutputStream) {
        val header = "HTTP/1.1 204 No Content\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS\r\n" +
                "Access-Control-Allow-Headers: Content-Type, X-Auth-Token, Authorization\r\n" +
                "Content-Length: 0\r\n" +
                "Connection: close\r\n" +
                "\r\n"
        output.write(header.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun sendJsonResponse(output: OutputStream, statusCode: Int, json: String) {
        val statusText = when (statusCode) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            500 -> "Internal Server Error"
            else -> "Error"
        }
        val bytes = json.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $statusCode $statusText\r\n" +
                "Content-Type: application/json; charset=UTF-8\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Access-Control-Allow-Headers: Content-Type, X-Auth-Token, Authorization\r\n" +
                "Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n" +
                "\r\n"
        output.write(header.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }
}

