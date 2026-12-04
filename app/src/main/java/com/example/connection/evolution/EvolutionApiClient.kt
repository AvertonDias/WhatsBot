package com.example.connection.evolution

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class EvolutionConnectionStatus {
    object Disconnected : EvolutionConnectionStatus()
    object Connecting : EvolutionConnectionStatus()
    object Connected : EvolutionConnectionStatus()
    data class Error(val message: String) : EvolutionConnectionStatus()
}

data class EvolutionInstanceInfo(
    val instanceName: String,
    val state: String,
    val isConnected: Boolean,
    val ownerJid: String? = null,
    val profileName: String? = null,
    val profilePicUrl: String? = null
)

data class EvolutionConnectData(
    val base64QrCode: String? = null,
    val pairingCode: String? = null,
    val code: String? = null,
    val count: Int = 0
)

class EvolutionApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun normalizeBaseUrl(url: String): String {
        return url.trim().removeSuffix("/")
    }

    suspend fun checkConnectionState(
        baseUrl: String,
        apiKey: String,
        instanceName: String
    ): Result<EvolutionInstanceInfo> = withContext(Dispatchers.IO) {
        try {
            val rootUrl = normalizeBaseUrl(baseUrl)
            val request = Request.Builder()
                .url("$rootUrl/instance/connectionState/$instanceName")
                .header("apikey", apiKey)
                .header("apiKey", apiKey)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                Log.d("EvolutionApiClient", "checkConnectionState HTTP ${response.code}: $body")

                if (response.code == 404) {
                    return@withContext Result.failure(Exception("Instância '$instanceName' não encontrada na Evolution API."))
                }

                if (!response.isSuccessful) {
                    val msg = parseErrorMessage(body) ?: "Erro HTTP ${response.code}"
                    return@withContext Result.failure(Exception(msg))
                }

                val json = JSONObject(body)
                val instanceObj = json.optJSONObject("instance") ?: json
                val state = instanceObj.optString("state", "").lowercase()
                val owner = instanceObj.optString("owner", "").ifBlank { null }
                val profileName = instanceObj.optString("profileName", "").ifBlank { null }
                val profilePic = instanceObj.optString("profilePicUrl", "").ifBlank { null }

                val isConnected = state == "open" || state == "connected"

                Result.success(
                    EvolutionInstanceInfo(
                        instanceName = instanceName,
                        state = state,
                        isConnected = isConnected,
                        ownerJid = owner,
                        profileName = profileName,
                        profilePicUrl = profilePic
                    )
                )
            }
        } catch (e: Exception) {
            val friendlyMsg = formatFriendlyError(e, baseUrl)
            Log.w("EvolutionApiClient", "Status da Evolution API em $baseUrl: $friendlyMsg")
            Result.failure(Exception(friendlyMsg))
        }
    }

    suspend fun createInstance(
        baseUrl: String,
        apiKey: String,
        instanceName: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val rootUrl = normalizeBaseUrl(baseUrl)
            val jsonPayload = JSONObject().apply {
                put("instanceName", instanceName)
                put("token", apiKey)
                put("qrcode", true)
                put("integration", "WHATSAPP-BAILEYS")
            }

            val request = Request.Builder()
                .url("$rootUrl/instance/create")
                .header("apikey", apiKey)
                .header("apiKey", apiKey)
                .post(jsonPayload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                Log.d("EvolutionApiClient", "createInstance HTTP ${response.code}: $body")

                if (response.isSuccessful || response.code == 403 || body.contains("already in use")) {
                    Result.success(true)
                } else {
                    val msg = parseErrorMessage(body) ?: "Erro HTTP ${response.code} ao criar instância"
                    Result.failure(Exception(msg))
                }
            }
        } catch (e: Exception) {
            Log.e("EvolutionApiClient", "Falha ao criar instância", e)
            Result.failure(e)
        }
    }

    suspend fun getConnectData(
        baseUrl: String,
        apiKey: String,
        instanceName: String,
        phoneNumber: String? = null
    ): Result<EvolutionConnectData> = withContext(Dispatchers.IO) {
        try {
            val rootUrl = normalizeBaseUrl(baseUrl)
            val cleanPhone = phoneNumber?.replace(Regex("[^0-9]"), "")

            val targetUrl = if (!cleanPhone.isNullOrBlank()) {
                "$rootUrl/instance/connect/$instanceName?number=$cleanPhone"
            } else {
                "$rootUrl/instance/connect/$instanceName"
            }

            val request = Request.Builder()
                .url(targetUrl)
                .header("apikey", apiKey)
                .header("apiKey", apiKey)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                Log.d("EvolutionApiClient", "getConnectData HTTP ${response.code}")

                if (!response.isSuccessful) {
                    val msg = parseErrorMessage(body) ?: "Erro ao obter conexão HTTP ${response.code}"
                    return@withContext Result.failure(Exception(msg))
                }

                val json = JSONObject(body)
                val base64 = json.optString("base64", "").ifBlank { null }
                val code = json.optString("code", "").ifBlank { null }
                val pairingCode = json.optString("pairingCode", "").ifBlank { null }
                val count = json.optInt("count", 0)

                Result.success(
                    EvolutionConnectData(
                        base64QrCode = base64,
                        pairingCode = pairingCode,
                        code = code,
                        count = count
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("EvolutionApiClient", "Falha ao obter connectData", e)
            Result.failure(e)
        }
    }

    suspend fun sendTextMessage(
        baseUrl: String,
        apiKey: String,
        instanceName: String,
        recipient: String,
        text: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val rootUrl = normalizeBaseUrl(baseUrl)
            val cleanRecipient = recipient.replace(Regex("[^0-9]"), "")

            val jsonPayload = JSONObject().apply {
                put("number", cleanRecipient)
                put("text", text)
                put("delay", 1000)
                val options = JSONObject().apply {
                    put("delay", 1000)
                    put("presence", "composing")
                }
                put("options", options)
            }

            val request = Request.Builder()
                .url("$rootUrl/message/sendText/$instanceName")
                .header("apikey", apiKey)
                .header("apiKey", apiKey)
                .post(jsonPayload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                Log.d("EvolutionApiClient", "sendTextMessage HTTP ${response.code}: $body")

                if (response.isSuccessful) {
                    Result.success(true)
                } else {
                    val msg = parseErrorMessage(body) ?: "Erro HTTP ${response.code} ao enviar mensagem"
                    Result.failure(Exception(msg))
                }
            }
        } catch (e: Exception) {
            Log.e("EvolutionApiClient", "Falha ao enviar mensagem pela Evolution API", e)
            Result.failure(e)
        }
    }

    suspend fun logoutInstance(
        baseUrl: String,
        apiKey: String,
        instanceName: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val rootUrl = normalizeBaseUrl(baseUrl)
            val request = Request.Builder()
                .url("$rootUrl/instance/logout/$instanceName")
                .header("apikey", apiKey)
                .header("apiKey", apiKey)
                .delete()
                .build()

            client.newCall(request).execute().use { response ->
                Result.success(response.isSuccessful)
            }
        } catch (e: Exception) {
            Log.e("EvolutionApiClient", "Falha ao desconectar instância", e)
            Result.failure(e)
        }
    }

    private fun parseErrorMessage(jsonStr: String): String? {
        return try {
            val json = JSONObject(jsonStr)
            val responseObj = json.optJSONObject("response")
            val messageVal = responseObj?.opt("message") ?: json.opt("message")
            if (messageVal is org.json.JSONArray) {
                messageVal.optString(0)
            } else {
                messageVal?.toString()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatFriendlyError(e: Exception, baseUrl: String): String {
        return when {
            e is java.net.ConnectException -> {
                "Servidor não alcançado em $baseUrl. Se o app estiver no emulador em nuvem, utilize um túnel público (ex: Localtunnel/Ngrok) para alcançar seu computador."
            }
            e is java.net.SocketTimeoutException -> {
                "Tempo limite esgotado ao tentar comunicar com $baseUrl."
            }
            e is java.net.UnknownHostException -> {
                "Endereço não encontrado ($baseUrl). Verifique a URL digitada."
            }
            else -> e.localizedMessage ?: e.message ?: "Falha de conexão com o servidor."
        }
    }
}
