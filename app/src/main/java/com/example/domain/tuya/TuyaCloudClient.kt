package com.example.domain.tuya

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

sealed class TuyaResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : TuyaResult<T>()
    data class Error(val error: String, val code: Int? = null) : TuyaResult<Nothing>()
}

class TuyaCloudClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var cachedToken: String? = null
    @Volatile
    private var tokenExpiresAt: Long = 0L

    /**
     * Obtém token de acesso OAuth da Tuya Cloud (com cache de validade)
     */
    suspend fun getAccessToken(settings: TuyaSettings): TuyaResult<String> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedToken != null && now < tokenExpiresAt - 60_000L) {
            return@withContext TuyaResult.Success(cachedToken!!)
        }

        if (!settings.isConfigured) {
            return@withContext TuyaResult.Error("Credenciais da Tuya (Client ID, Secret ou Device ID) não preenchidas.")
        }

        try {
            val t = now.toString()
            val path = "/v1.0/token?grant_type=1"
            val stringToSign = "GET\ne3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855\n\n$path"
            val sign = calculateSign(settings.clientId, settings.clientSecret, t, "", stringToSign)

            val url = "${settings.endpoint}$path"
            val request = Request.Builder()
                .url(url)
                .addHeader("client_id", settings.clientId)
                .addHeader("sign", sign)
                .addHeader("t", t)
                .addHeader("sign_method", "HMAC-SHA256")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext TuyaResult.Error("Erro HTTP ${response.code}: $body", response.code)
            }

            val json = JSONObject(body)
            val success = json.optBoolean("success", false)
            if (!success) {
                val msg = json.optString("msg", "Falha ao obter token da Tuya")
                val code = json.optInt("code", -1)
                return@withContext TuyaResult.Error("Erro Tuya ($code): $msg", code)
            }

            val resultObj = json.optJSONObject("result")
                ?: return@withContext TuyaResult.Error("Resposta da Tuya não contém objeto result")
            val token = resultObj.getString("access_token")
            val expireTime = resultObj.optLong("expire_time", 7200L)

            cachedToken = token
            tokenExpiresAt = now + (expireTime * 1000L)

            TuyaResult.Success(token)
        } catch (e: Exception) {
            Log.e("TuyaCloudClient", "Erro ao obter token Tuya", e)
            TuyaResult.Error("Falha de conexão com a Tuya: ${e.localizedMessage ?: e.message}")
        }
    }

    /**
     * Liga ou desliga a tomada inteligente Tuya
     * @param turnOn true = Ligar, false = Desligar
     * @param code Código do interruptor (normalmente "switch_1" ou "switch")
     */
    suspend fun setPower(
        settings: TuyaSettings,
        turnOn: Boolean,
        code: String = "switch_1"
    ): TuyaResult<Boolean> = withContext(Dispatchers.IO) {
        if (!settings.isConfigured) {
            return@withContext TuyaResult.Error("Configurações da tomada incompletas.")
        }

        // SE ESTIVER EM MODO BACKEND PROXY: O Android não conhece o Client Secret!
        if (settings.useBackendProxy) {
            return@withContext setPowerViaBackendProxy(settings, turnOn, code)
        }

        // MODO DIRETO (DESENVOLVIMENTO/PESSOAL):
        val tokenResult = getAccessToken(settings)
        val token = when (tokenResult) {
            is TuyaResult.Success -> tokenResult.data
            is TuyaResult.Error -> return@withContext TuyaResult.Error(tokenResult.error, tokenResult.code)
        }

        try {
            val now = System.currentTimeMillis().toString()
            val path = "/v1.0/devices/${settings.deviceId}/commands"

            val commandObj = JSONObject().apply {
                put("code", code)
                put("value", turnOn)
            }
            val commandsArray = JSONArray().apply { put(commandObj) }
            val requestBodyJson = JSONObject().apply { put("commands", commandsArray) }.toString()

            val bodyHash = sha256Hex(requestBodyJson)
            val stringToSign = "POST\n$bodyHash\n\n$path"
            val sign = calculateSign(settings.clientId, settings.clientSecret, now, token, stringToSign)

            val url = "${settings.endpoint}$path"
            val request = Request.Builder()
                .url(url)
                .addHeader("client_id", settings.clientId)
                .addHeader("access_token", token)
                .addHeader("sign", sign)
                .addHeader("t", now)
                .addHeader("sign_method", "HMAC-SHA256")
                .addHeader("Content-Type", "application/json")
                .post(requestBodyJson.toRequestBody(jsonMediaType))
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext TuyaResult.Error("Erro HTTP ${response.code}: $body", response.code)
            }

            val json = JSONObject(body)
            val success = json.optBoolean("success", false)
            if (!success) {
                val msg = json.optString("msg", "Falha ao executar comando na tomada")
                val errCode = json.optInt("code", -1)
                return@withContext TuyaResult.Error("Erro Tuya ($errCode): $msg", errCode)
            }

            val actionDesc = if (turnOn) "Tomada ligada com sucesso!" else "Tomada desligada com sucesso!"
            TuyaResult.Success(turnOn, actionDesc)
        } catch (e: Exception) {
            Log.e("TuyaCloudClient", "Erro ao controlar tomada Tuya", e)
            TuyaResult.Error("Falha de conexão ao enviar comando: ${e.localizedMessage ?: e.message}")
        }
    }

    /**
     * Envia o comando via Backend Intermediário Seguro (Firebase Cloud Function / API Server)
     * O Android NÃO envia e nem armazena nenhuma chave de API secreta da Tuya.
     */
    private fun setPowerViaBackendProxy(
        settings: TuyaSettings,
        turnOn: Boolean,
        code: String
    ): TuyaResult<Boolean> {
        return try {
            val payload = JSONObject().apply {
                put("deviceId", settings.deviceId)
                put("turnOn", turnOn)
                put("code", code)
                put("region", settings.region)
            }.toString()

            val reqBuilder = Request.Builder()
                .url(settings.backendUrl)
                .post(payload.toRequestBody(jsonMediaType))
                .addHeader("Content-Type", "application/json")

            if (settings.backendAuthToken.isNotBlank()) {
                val authHeader = if (settings.backendAuthToken.startsWith("Bearer ", ignoreCase = true)) {
                    settings.backendAuthToken
                } else {
                    "Bearer ${settings.backendAuthToken}"
                }
                reqBuilder.addHeader("Authorization", authHeader)
            }

            val response = httpClient.newCall(reqBuilder.build()).execute()
            val body = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return TuyaResult.Error("Erro do Backend (${response.code}): $body", response.code)
            }

            val json = JSONObject(body)
            val success = json.optBoolean("success", false)
            if (!success) {
                val msg = json.optString("error", json.optString("msg", "Falha reportada pelo Backend"))
                return TuyaResult.Error("Erro no Backend: $msg")
            }

            val actionDesc = if (turnOn) "Tomada ligada pelo Backend Seguro!" else "Tomada desligada pelo Backend Seguro!"
            TuyaResult.Success(turnOn, actionDesc)
        } catch (e: Exception) {
            Log.e("TuyaCloudClient", "Erro no backend proxy Tuya", e)
            TuyaResult.Error("Falha ao comunicar com Backend Seguro: ${e.localizedMessage ?: e.message}")
        }
    }

    /**
     * Consulta o status atual da tomada na Tuya Cloud
     */
    suspend fun getDeviceStatus(settings: TuyaSettings): TuyaResult<Boolean?> = withContext(Dispatchers.IO) {
        if (!settings.isConfigured) {
            return@withContext TuyaResult.Error("Configurações da tomada incompletas.")
        }

        if (settings.useBackendProxy) {
            return@withContext getDeviceStatusViaBackendProxy(settings)
        }

        val tokenResult = getAccessToken(settings)
        val token = when (tokenResult) {
            is TuyaResult.Success -> tokenResult.data
            is TuyaResult.Error -> return@withContext TuyaResult.Error(tokenResult.error, tokenResult.code)
        }

        try {
            val now = System.currentTimeMillis().toString()
            val path = "/v1.0/devices/${settings.deviceId}/status"
            val stringToSign = "GET\ne3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855\n\n$path"
            val sign = calculateSign(settings.clientId, settings.clientSecret, now, token, stringToSign)

            val url = "${settings.endpoint}$path"
            val request = Request.Builder()
                .url(url)
                .addHeader("client_id", settings.clientId)
                .addHeader("access_token", token)
                .addHeader("sign", sign)
                .addHeader("t", now)
                .addHeader("sign_method", "HMAC-SHA256")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext TuyaResult.Error("Erro HTTP ${response.code}: $body", response.code)
            }

            val json = JSONObject(body)
            if (!json.optBoolean("success", false)) {
                return@withContext TuyaResult.Error(json.optString("msg", "Erro ao obter status"))
            }

            val statusArray = json.optJSONArray("result")
            var isTurnedOn: Boolean? = null
            if (statusArray != null) {
                for (i in 0 until statusArray.length()) {
                    val item = statusArray.getJSONObject(i)
                    val code = item.optString("code")
                    if (code == "switch_1" || code == "switch") {
                        isTurnedOn = item.optBoolean("value")
                        break
                    }
                }
            }

            TuyaResult.Success(isTurnedOn)
        } catch (e: Exception) {
            TuyaResult.Error("Falha ao consultar status: ${e.localizedMessage ?: e.message}")
        }
    }

    private fun getDeviceStatusViaBackendProxy(settings: TuyaSettings): TuyaResult<Boolean?> {
        return try {
            val url = if (settings.backendUrl.contains("?")) {
                "${settings.backendUrl}&deviceId=${settings.deviceId}&action=status"
            } else {
                "${settings.backendUrl}?deviceId=${settings.deviceId}&action=status"
            }

            val reqBuilder = Request.Builder()
                .url(url)
                .get()

            if (settings.backendAuthToken.isNotBlank()) {
                val authHeader = if (settings.backendAuthToken.startsWith("Bearer ", ignoreCase = true)) {
                    settings.backendAuthToken
                } else {
                    "Bearer ${settings.backendAuthToken}"
                }
                reqBuilder.addHeader("Authorization", authHeader)
            }

            val response = httpClient.newCall(reqBuilder.build()).execute()
            val body = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return TuyaResult.Error("Erro do Backend (${response.code}): $body", response.code)
            }

            val json = JSONObject(body)
            if (!json.optBoolean("success", false)) {
                return TuyaResult.Error(json.optString("error", json.optString("msg", "Erro ao obter status")))
            }

            val isTurnedOn = if (json.has("isTurnedOn")) {
                json.optBoolean("isTurnedOn")
            } else if (json.has("value")) {
                json.optBoolean("value")
            } else {
                null
            }

            TuyaResult.Success(isTurnedOn)
        } catch (e: Exception) {
            Log.e("TuyaCloudClient", "Erro ao consultar status via backend", e)
            TuyaResult.Error("Falha de conexão com Backend: ${e.localizedMessage ?: e.message}")
        }
    }

    private fun calculateSign(
        clientId: String,
        secret: String,
        t: String,
        accessToken: String,
        stringToSign: String
    ): String {
        val payload = "$clientId$accessToken$t$stringToSign"
        return hmacSha256Hex(payload, secret).uppercase()
    }

    private fun sha256Hex(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(content.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha256Hex(data: String, key: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        val secretKey = SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), "HmacSHA256")
        mac.init(secretKey)
        val raw = mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
        return raw.joinToString("") { "%02x".format(it) }
    }
}
