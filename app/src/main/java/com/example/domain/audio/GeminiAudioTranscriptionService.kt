package com.example.domain.audio

import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class GeminiAudioTranscriptionService(
    private val apiKeyProvider: () -> String = { BuildConfig.GEMINI_API_KEY }
) : AudioTranscriptionService {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val voiceKeywordsPattern = Pattern.compile(
        "(?i).*(mensagem de voz|áudio|audio|voice note|voice message|gravação de voz|gravacao de voz|nota de voz|🎤).*"
    )

    override fun isVoiceNoteNotification(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val trimmed = text.trim()
        return voiceKeywordsPattern.matcher(trimmed).matches() ||
                trimmed.startsWith("🎤") ||
                trimmed.startsWith("[Áudio") ||
                trimmed.startsWith("[Audio") ||
                trimmed.contains("Mensagem de voz")
    }

    override suspend fun transcribeAudioBytes(
        audioBytes: ByteArray,
        mimeType: String,
        promptContext: String?
    ): AudioTranscriptionResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider().trim()
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext AudioTranscriptionResult(
                isVoiceNote = true,
                transcribedText = null,
                source = "GEMINI_SPEECH_TO_TEXT",
                success = false,
                errorMessage = "Chave da API Gemini não configurada no painel Secrets."
            )
        }

        try {
            val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
            val prompt = promptContext
                ?: "Transcreva com exatidão o áudio a seguir em português (ou no idioma falado). Retorne APENAS o texto falado transcrito, sem aspas e sem nenhuma explicação adicional."

            val jsonBody = JSONObject().apply {
                val contents = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val parts = JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                            put(JSONObject().apply {
                                put("inlineData", JSONObject().apply {
                                    put("mimeType", mimeType)
                                    put("data", base64Audio)
                                })
                            })
                        }
                        put("parts", parts)
                    }
                    put(contentObj)
                }
                put("contents", contents)
            }

            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
                .post(jsonBody.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val response = httpClient.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                return@withContext AudioTranscriptionResult(
                    isVoiceNote = true,
                    transcribedText = null,
                    success = false,
                    errorMessage = "Erro na API Gemini (${response.code}): $responseBody"
                )
            }

            val rootJson = JSONObject(responseBody)
            val candidates = rootJson.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val content = firstCandidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val textPart = parts?.optJSONObject(0)?.optString("text", "")?.trim()

            if (!textPart.isNullOrBlank()) {
                AudioTranscriptionResult(
                    isVoiceNote = true,
                    transcribedText = textPart,
                    source = "GEMINI_SPEECH_TO_TEXT",
                    success = true
                )
            } else {
                AudioTranscriptionResult(
                    isVoiceNote = true,
                    transcribedText = null,
                    source = "GEMINI_SPEECH_TO_TEXT",
                    success = false,
                    errorMessage = "Nenhum texto transcrito retornado pelo modelo."
                )
            }
        } catch (e: Exception) {
            Log.e("GeminiAudioService", "Falha na transcrição de áudio: ${e.message}", e)
            AudioTranscriptionResult(
                isVoiceNote = true,
                transcribedText = null,
                success = false,
                errorMessage = e.localizedMessage ?: "Erro durante transcrição do áudio"
            )
        }
    }

    override suspend fun processVoiceNoteNotification(
        rawNotificationText: String,
        senderName: String?
    ): AudioTranscriptionResult = withContext(Dispatchers.Default) {
        val trimmed = rawNotificationText.trim()
        if (!isVoiceNoteNotification(trimmed)) {
            return@withContext AudioTranscriptionResult(
                isVoiceNote = false,
                transcribedText = trimmed,
                originalIndicator = trimmed,
                success = true
            )
        }

        // Check if notification text contains embedded spoken text (e.g. "[Áudio: link da reunião]")
        val embeddedPattern = Pattern.compile("(?i)(?:\\[(?:Áudio|Audio)\\s*:\\s*|\"|“)(.+?)(?:\\]|\"|”)?$")
        val matcher = embeddedPattern.matcher(trimmed)
        if (matcher.find()) {
            val spokenText = matcher.group(1)?.trim()
            if (!spokenText.isNullOrBlank()) {
                return@withContext AudioTranscriptionResult(
                    isVoiceNote = true,
                    transcribedText = spokenText,
                    originalIndicator = trimmed,
                    source = "AUDIO_TRANSCRIPTION_RESOLVER",
                    success = true
                )
            }
        }

        // Clean prefix like "🎤 Mensagem de voz: Quero o link da reunião"
        val prefixRegex = Regex("^(?:🎤\\s*)?(?:mensagem de voz|áudio|audio|voice message|voice note)(?:\\s*\\([0-9:]+\\))?\\s*[:\\-–—]?\\s*", RegexOption.IGNORE_CASE)
        val extractedText = trimmed.replace(prefixRegex, "").trim()

        if (extractedText.isNotEmpty() && !extractedText.matches(Regex("^(?:🎤|[0-9:]+|\\([0-9:]+\\))+$"))) {
            return@withContext AudioTranscriptionResult(
                isVoiceNote = true,
                transcribedText = extractedText,
                originalIndicator = trimmed,
                source = "AUDIO_TRANSCRIPTION_RESOLVER",
                success = true
            )
        }

        // Generic voice note indicator (e.g. "🎤 Mensagem de voz (0:12)" without direct payload)
        return@withContext AudioTranscriptionResult(
            isVoiceNote = true,
            transcribedText = trimmed,
            originalIndicator = trimmed,
            source = "AUDIO_NOTIFICATION_DETECTOR",
            success = true
        )
    }
}
