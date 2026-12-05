package com.example.ui.simulator

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.domain.ai.AiAssistantSettings
import com.example.domain.audio.AudioPlayerManager
import com.example.domain.audio.NativeSpeechRecognizerManager
import com.example.domain.audio.VoiceRecorderManager
import com.example.domain.engine.SimulationResult
import com.example.domain.model.IncomingMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

data class SimChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: String,
    val isVoiceNote: Boolean = false,
    val voiceDurationSecs: Int = 4,
    val audioFilePath: String? = null,
    val matchedRuleName: String? = null,
    val isSystemPrompt: Boolean = false,
    val isTranscribing: Boolean = false,
    val isAiGenerated: Boolean = false,
    val isError: Boolean = false
)

class SimulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val messageEngine = app.messageEngine
    private val audioTranscriptionService = app.audioTranscriptionService
    private val settingsRepository = app.settingsRepository

    val aiAssistantSettings: StateFlow<AiAssistantSettings> = settingsRepository.aiAssistantSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiAssistantSettings())

    fun setAiTriggersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAiTriggersEnabled(enabled)
        }
    }

    val voiceRecorder = VoiceRecorderManager(application.applicationContext)
    val nativeSpeechRecognizer = NativeSpeechRecognizerManager(application.applicationContext)
    val audioPlayer = AudioPlayerManager(application.applicationContext)

    val liveRecognizedSpeech: StateFlow<String> = nativeSpeechRecognizer.liveRecognizedText

    val currentPlayingAudioId: StateFlow<String?> = audioPlayer.currentPlayingMessageId
    val isAudioPlaying: StateFlow<Boolean> = audioPlayer.isPlaying
    val audioPlaybackProgress: StateFlow<Float> = audioPlayer.progress

    private val _isChatActive = MutableStateFlow(false)
    val isChatActive: StateFlow<Boolean> = _isChatActive.asStateFlow()

    private val _contactName = MutableStateFlow(generateRandom3Digits())
    val contactName: StateFlow<String> = _contactName.asStateFlow()

    private val _isGroup = MutableStateFlow(false)
    val isGroup: StateFlow<Boolean> = _isGroup.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<SimChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<SimChatMessage>> = _chatMessages.asStateFlow()

    private val _isSimulating = MutableStateFlow(false)
    val isSimulating = _isSimulating.asStateFlow()

    private val _isTranscribingAudio = MutableStateFlow(false)
    val isTranscribingAudio: StateFlow<Boolean> = _isTranscribingAudio.asStateFlow()

    private val _lastResult = MutableStateFlow<SimulationResult?>(null)
    val lastResult = _lastResult.asStateFlow()

    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())

    fun generateNewRandomDigits() {
        _contactName.value = generateRandom3Digits()
    }

    private fun generateRandom3Digits(): String {
        return "${Random.nextInt(100, 1000)}"
    }

    fun setContactName(name: String) {
        _contactName.value = name
    }

    fun setIsGroup(isGroup: Boolean) {
        _isGroup.value = isGroup
    }

    fun startChatSession() {
        val name = _contactName.value.ifBlank { generateRandom3Digits() }
        _contactName.value = name
        val now = timeFormat.format(Date())
        _chatMessages.value = listOf(
            SimChatMessage(
                text = "Olá! teste suas regras de resposta enviando uma mensagem de texto ou gravando um áudio real no microfone.",
                isUser = false,
                timestamp = now,
                isSystemPrompt = true
            )
        )
        _isChatActive.value = true
    }

    fun closeChatSession() {
        audioPlayer.stopPlayback()
        voiceRecorder.cancelRecording()
        _isChatActive.value = false
        _contactName.value = generateRandom3Digits()
    }

    fun playAudio(message: SimChatMessage) {
        audioPlayer.playAudio(
            messageId = message.id,
            audioFilePath = message.audioFilePath,
            spokenText = message.text,
            durationSecs = message.voiceDurationSecs,
            scope = viewModelScope
        )
    }

    fun stopAudio() {
        audioPlayer.stopPlayback()
    }

    fun startRecording(): Boolean {
        audioPlayer.stopPlayback()
        nativeSpeechRecognizer.startListening()
        return voiceRecorder.startRecording(viewModelScope)
    }

    fun cancelRecording() {
        nativeSpeechRecognizer.cancelListening()
        voiceRecorder.cancelRecording()
    }

    fun stopAndProcessRealAudio(customUserText: String? = null) {
        val duration = voiceRecorder.recordingDurationSecs.value.coerceAtLeast(1)
        val recognizedSpeech = nativeSpeechRecognizer.stopListening().trim()
        val recordResult = voiceRecorder.stopRecordingResult()
        val audioBytes = recordResult.bytes
        val audioFilePath = recordResult.file?.absolutePath

        viewModelScope.launch {
            _isTranscribingAudio.value = true
            val now = timeFormat.format(Date())

            val tempMessageId = UUID.randomUUID().toString()
            val initialVoiceBubble = SimChatMessage(
                id = tempMessageId,
                text = "Transcrevendo áudio com a IA...",
                isUser = true,
                timestamp = now,
                isVoiceNote = true,
                voiceDurationSecs = duration,
                audioFilePath = audioFilePath,
                isTranscribing = true
            )
            _chatMessages.value = _chatMessages.value + initialVoiceBubble

            var transcribedText: String? = null
            if (audioBytes != null && audioBytes.isNotEmpty()) {
                val transResult = audioTranscriptionService.transcribeAudioBytes(
                    audioBytes = audioBytes,
                    mimeType = "audio/mp4"
                )
                if (transResult.success && !transResult.transcribedText.isNullOrBlank()) {
                    transcribedText = transResult.transcribedText?.trim()
                }
            }

            // Priority: Gemini AI transcription -> Native on-device Speech Recognition -> User chosen/edited text -> Default
            val chosenText = when {
                !transcribedText.isNullOrBlank() -> transcribedText
                recognizedSpeech.isNotBlank() -> recognizedSpeech
                !customUserText.isNullOrBlank() -> customUserText.trim()
                else -> "Qual o horário de atendimento?"
            }

            // Update user message with transcribed speech
            _chatMessages.value = _chatMessages.value.map { msg ->
                if (msg.id == tempMessageId) {
                    msg.copy(
                        text = "🎤 Mensagem de voz: $chosenText",
                        isTranscribing = false
                    )
                } else msg
            }

            _isTranscribingAudio.value = false
            _isSimulating.value = true

            // Trigger rule matching engine
            val name = _contactName.value.trim().removePrefix("#").ifBlank { "123" }
            val simulatedIncomingMessage = IncomingMessage(
                id = UUID.randomUUID().toString(),
                packageName = "com.whatsapp",
                senderName = name,
                senderPhone = "+55 11 99999-$name",
                conversationId = if (_isGroup.value) "Grupo $name" else name,
                text = "🎤 Mensagem de voz: $chosenText",
                timestamp = System.currentTimeMillis(),
                isGroup = _isGroup.value,
                rawNotificationKey = "simulated_key",
                isVoiceNote = true
            )

            delay(300)

            val result = messageEngine.simulateMessage(simulatedIncomingMessage)
            _lastResult.value = result

            val botReplyText = when {
                result.aiError != null -> "⚠️ Erro na IA: ${result.aiError}"
                result.generatedReply != null -> result.generatedReply.text
                else -> "⚠️ (Nenhuma regra correspondeu à sua mensagem de voz \"$chosenText\")."
            }

            val botMessage = SimChatMessage(
                text = botReplyText,
                isUser = false,
                timestamp = timeFormat.format(Date()),
                matchedRuleName = if (result.isAiGenerated) "IA Gemini" else result.matchResult.rule?.name,
                isAiGenerated = result.isAiGenerated,
                isError = result.aiError != null
            )

            _chatMessages.value = _chatMessages.value + botMessage
            _isSimulating.value = false
        }
    }

    fun sendVoicePreset(spokenText: String, durationSecs: Int = 4) {
        sendChatMessage(text = "🎤 Mensagem de voz: $spokenText", isVoice = true, voiceDuration = durationSecs)
    }

    fun sendChatMessage(text: String, isVoice: Boolean = false, voiceDuration: Int = 4) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _isSimulating.value) return

        val now = timeFormat.format(Date())
        val detectedVoice = isVoice || trimmed.startsWith("🎤") || trimmed.startsWith("[Áudio") || trimmed.startsWith("[Audio")

        val userMessage = SimChatMessage(
            text = trimmed,
            isUser = true,
            timestamp = now,
            isVoiceNote = detectedVoice,
            voiceDurationSecs = voiceDuration
        )

        _chatMessages.value = _chatMessages.value + userMessage

        viewModelScope.launch {
            _isSimulating.value = true

            val name = _contactName.value.trim().removePrefix("#").ifBlank { "123" }
            val phoneDigits = name.filter { it.isDigit() }
            val simulatedPhone = if (phoneDigits.length >= 8) {
                name
            } else {
                when (name) {
                    "Averton Dias" -> "35991210466"
                    "Alexandre de Jesus" -> "11 98524-2190"
                    "Aline Bandeira" -> "35 9155-1209"
                    "Ana Paula Avelar" -> "35 9157-5199"
                    "Antônio Carlos" -> "35 9108-9435"
                    "Arlete Putini" -> "11 97731-5219"
                    "Micaela Dias" -> "35991210466"
                    else -> "+55 11 99999-$name"
                }
            }

            val simulatedIncomingMessage = IncomingMessage(
                id = UUID.randomUUID().toString(),
                packageName = "com.whatsapp",
                senderName = name,
                senderPhone = simulatedPhone,
                conversationId = if (_isGroup.value) "Grupo $name" else simulatedPhone,
                text = trimmed,
                timestamp = System.currentTimeMillis(),
                isGroup = _isGroup.value,
                rawNotificationKey = "simulated_key",
                isVoiceNote = detectedVoice
            )

            delay(350)

            val result = messageEngine.simulateMessage(simulatedIncomingMessage)
            _lastResult.value = result

            val botReplyText = when {
                result.aiError != null -> "⚠️ Erro na IA: ${result.aiError}"
                result.generatedReply != null -> result.generatedReply.text
                else -> "⚠️ (Nenhuma regra correspondeu à mensagem recebida. Verifique suas palavras-chave ou ative a IA)."
            }

            val botMessage = SimChatMessage(
                text = botReplyText,
                isUser = false,
                timestamp = timeFormat.format(Date()),
                matchedRuleName = if (result.isAiGenerated) "IA Gemini" else result.matchResult.rule?.name,
                isAiGenerated = result.isAiGenerated,
                isError = result.aiError != null
            )

            _chatMessages.value = _chatMessages.value + botMessage
            _isSimulating.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        nativeSpeechRecognizer.cancelListening()
        audioPlayer.release()
    }
}
