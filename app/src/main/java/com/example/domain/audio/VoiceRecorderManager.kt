package com.example.domain.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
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

data class AudioRecordResult(
    val bytes: ByteArray?,
    val file: File?
)

class VoiceRecorderManager(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var currentOutputFile: File? = null
    private var timerJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationSecs = MutableStateFlow(0)
    val recordingDurationSecs: StateFlow<Int> = _recordingDurationSecs.asStateFlow()

    private val _amplitude = MutableStateFlow(0)
    val amplitude: StateFlow<Int> = _amplitude.asStateFlow()

    @Synchronized
    fun startRecording(coroutineScope: CoroutineScope): Boolean {
        if (_isRecording.value) return true

        try {
            val audioFile = File(context.cacheDir, "voice_sim_${System.currentTimeMillis()}.m4a")
            currentOutputFile = audioFile

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(audioFile.absolutePath)
                prepare()
                start()
            }

            mediaRecorder = recorder
            _isRecording.value = true
            _recordingDurationSecs.value = 0

            timerJob = coroutineScope.launch(Dispatchers.Default) {
                var seconds = 0
                while (isActive && _isRecording.value) {
                    delay(1000)
                    seconds++
                    _recordingDurationSecs.value = seconds
                    try {
                        val maxAmp = mediaRecorder?.maxAmplitude ?: 0
                        _amplitude.value = maxAmp
                    } catch (_: Exception) {}
                }
            }
            return true
        } catch (e: Exception) {
            Log.e("VoiceRecorderManager", "Erro ao iniciar gravação de áudio: ${e.message}", e)
            cleanup()
            return false
        }
    }

    @Synchronized
    fun stopRecordingResult(): AudioRecordResult {
        if (!_isRecording.value) return AudioRecordResult(null, null)

        timerJob?.cancel()
        timerJob = null

        var audioBytes: ByteArray? = null
        val recordedFile = currentOutputFile

        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null

            recordedFile?.let { file ->
                if (file.exists() && file.length() > 0) {
                    audioBytes = file.readBytes()
                }
            }
        } catch (e: Exception) {
            Log.e("VoiceRecorderManager", "Erro ao parar gravação de áudio: ${e.message}", e)
        } finally {
            _isRecording.value = false
            currentOutputFile = null
            _recordingDurationSecs.value = 0
            _amplitude.value = 0
        }

        return AudioRecordResult(audioBytes, recordedFile)
    }

    @Synchronized
    fun stopRecording(): ByteArray? {
        return stopRecordingResult().bytes
    }

    @Synchronized
    fun cancelRecording() {
        timerJob?.cancel()
        timerJob = null
        _isRecording.value = false
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {}
        mediaRecorder = null
        cleanup()
    }

    private fun cleanup() {
        try {
            currentOutputFile?.let { file ->
                if (file.exists()) {
                    file.delete()
                }
            }
        } catch (_: Exception) {}
        currentOutputFile = null
        _recordingDurationSecs.value = 0
        _amplitude.value = 0
    }
}
