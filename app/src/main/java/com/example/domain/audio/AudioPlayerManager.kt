package com.example.domain.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class AudioPlayerManager(private val context: Context) : TextToSpeech.OnInitListener {

    private var mediaPlayer: MediaPlayer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsInitialized = false

    private var progressJob: Job? = null
    private var ttsSimJob: Job? = null

    private val _currentPlayingMessageId = MutableStateFlow<String?>(null)
    val currentPlayingMessageId: StateFlow<String?> = _currentPlayingMessageId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    init {
        try {
            textToSpeech = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e("AudioPlayerManager", "Erro ao inicializar TextToSpeech: ${e.message}")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            textToSpeech?.let { tts ->
                val ptLocale = Locale("pt", "BR")
                val langResult = tts.setLanguage(ptLocale)
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.language = Locale.getDefault()
                }
                isTtsInitialized = true

                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isPlaying.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        stopPlayback()
                    }

                    override fun onError(utteranceId: String?) {
                        stopPlayback()
                    }
                })
            }
        }
    }

    fun playAudio(
        messageId: String,
        audioFilePath: String?,
        spokenText: String,
        durationSecs: Int = 4,
        scope: CoroutineScope
    ) {
        // If already playing this message, toggle pause/stop
        if (_currentPlayingMessageId.value == messageId && _isPlaying.value) {
            stopPlayback()
            return
        }

        stopPlayback()
        _currentPlayingMessageId.value = messageId
        _isPlaying.value = true
        _progress.value = 0f

        val audioFile = audioFilePath?.let { File(it) }
        if (audioFile != null && audioFile.exists() && audioFile.length() > 0) {
            // Play real recorded audio file via MediaPlayer
            playWithMediaPlayer(audioFile, scope)
        } else {
            // Play using TextToSpeech or timed synthesis
            playWithTts(messageId, spokenText, durationSecs, scope)
        }
    }

    private fun playWithMediaPlayer(file: File, scope: CoroutineScope) {
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                start()
            }
            mediaPlayer = player

            val totalDuration = player.duration.coerceAtLeast(1000)

            player.setOnCompletionListener {
                stopPlayback()
            }

            player.setOnErrorListener { _, _, _ ->
                stopPlayback()
                true
            }

            progressJob = scope.launch(Dispatchers.Default) {
                while (isActive && _isPlaying.value) {
                    try {
                        val current = mediaPlayer?.currentPosition ?: 0
                        _progress.value = (current.toFloat() / totalDuration).coerceIn(0f, 1f)
                    } catch (_: Exception) {}
                    delay(100)
                }
            }
        } catch (e: Exception) {
            Log.e("AudioPlayerManager", "Erro no MediaPlayer: ${e.message}")
            stopPlayback()
        }
    }

    private fun playWithTts(
        messageId: String,
        text: String,
        durationSecs: Int,
        scope: CoroutineScope
    ) {
        val cleanText = text
            .removePrefix("🎤 Mensagem de voz: ")
            .removePrefix("[Áudio: ")
            .removeSuffix("]")
            .trim()

        if (isTtsInitialized && textToSpeech != null && cleanText.isNotBlank()) {
            val utteranceId = "tts_$messageId"
            val params = android.os.Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }
            textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)

            val estimatedTimeMs = (durationSecs * 1000).coerceAtLeast(2000).toLong()
            progressJob = scope.launch(Dispatchers.Default) {
                val startTime = System.currentTimeMillis()
                while (isActive && _isPlaying.value) {
                    val elapsed = System.currentTimeMillis() - startTime
                    _progress.value = (elapsed.toFloat() / estimatedTimeMs).coerceIn(0f, 1f)
                    if (elapsed >= estimatedTimeMs) break
                    delay(100)
                }
            }
        } else {
            // Simulated audio progress loop if TTS not available
            ttsSimJob = scope.launch(Dispatchers.Default) {
                val totalSteps = (durationSecs * 10).coerceAtLeast(20)
                for (step in 1..totalSteps) {
                    if (!isActive || !_isPlaying.value) break
                    _progress.value = step.toFloat() / totalSteps
                    delay(100)
                }
                stopPlayback()
            }
        }
    }

    fun stopPlayback() {
        progressJob?.cancel()
        progressJob = null
        ttsSimJob?.cancel()
        ttsSimJob = null

        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        } catch (_: Exception) {}
        mediaPlayer = null

        try {
            textToSpeech?.stop()
        } catch (_: Exception) {}

        _isPlaying.value = false
        _currentPlayingMessageId.value = null
        _progress.value = 0f
    }

    fun release() {
        stopPlayback()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {}
        textToSpeech = null
        isTtsInitialized = false
    }
}
