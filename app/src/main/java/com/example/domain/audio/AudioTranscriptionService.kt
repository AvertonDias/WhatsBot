package com.example.domain.audio

data class AudioTranscriptionResult(
    val isVoiceNote: Boolean,
    val transcribedText: String?,
    val originalIndicator: String? = null,
    val source: String = "GEMINI_SPEECH_TO_TEXT",
    val success: Boolean = true,
    val errorMessage: String? = null
)

interface AudioTranscriptionService {
    /**
     * Checks whether the incoming message notification indicates a voice note / audio message.
     */
    fun isVoiceNoteNotification(text: String?): Boolean

    /**
     * Transcribes raw audio bytes using Gemini multimodal AI.
     */
    suspend fun transcribeAudioBytes(
        audioBytes: ByteArray,
        mimeType: String = "audio/ogg",
        promptContext: String? = null
    ): AudioTranscriptionResult

    /**
     * Processes and resolves the voice note text from notification indicators and/or extracts transcribed speech.
     */
    suspend fun processVoiceNoteNotification(
        rawNotificationText: String,
        senderName: String?
    ): AudioTranscriptionResult
}
