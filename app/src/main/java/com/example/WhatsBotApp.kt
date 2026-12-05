package com.example

import android.app.Application
import com.example.automation.NotificationReplySender
import com.example.automation.ReplyScheduler
import com.example.connection.NotificationMessageReceiver
import com.example.data.database.AppDatabase
import com.example.data.repository.ContactRepository
import com.example.data.repository.MessageRepository
import com.example.data.repository.RuleRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.audio.AudioTranscriptionService
import com.example.domain.audio.GeminiAudioTranscriptionService
import com.example.domain.audio.WhatsAppVoiceNoteResolver
import com.example.domain.engine.AntiLoopEngine
import com.example.domain.engine.MessageEngine
import com.example.domain.engine.ResponseEngine
import com.example.domain.engine.RuleEngine
import com.example.domain.engine.ScheduleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WhatsBotApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { AppDatabase.getInstance(this) }

    val ruleRepository by lazy {
        RuleRepository(database.ruleDao(), database.patternDao())
    }

    val messageRepository by lazy {
        MessageRepository(database.messageDao(), database.automationLogDao())
    }

    val contactRepository by lazy {
        ContactRepository(database.contactDao())
    }

    val settingsRepository by lazy {
        SettingsRepository(this)
    }

    val authRepository by lazy {
        com.example.data.repository.AuthRepository(this)
    }

    val firestoreSyncRepository by lazy {
        com.example.data.repository.FirestoreSyncRepository(
            context = this,
            ruleRepository = ruleRepository,
            settingsRepository = settingsRepository,
            authRepository = authRepository
        )
    }

    val customTagRepository by lazy {
        com.example.data.repository.CustomTagRepository(this)
    }

    val audioTranscriptionService: AudioTranscriptionService by lazy {
        GeminiAudioTranscriptionService()
    }

    val voiceNoteResolver: WhatsAppVoiceNoteResolver by lazy {
        WhatsAppVoiceNoteResolver()
    }

    val aiReplyService: com.example.domain.ai.AiReplyService by lazy {
        com.example.domain.ai.AiReplyService()
    }

    val handoffManager: com.example.domain.handoff.HandoffManager by lazy {
        com.example.domain.handoff.HandoffManager(settingsRepository)
    }

    val webServerManager by lazy {
        com.example.web.WebServerManager(this)
    }

    val antiLoopEngine by lazy { AntiLoopEngine() }
    val scheduleEngine by lazy { ScheduleEngine() }
    val ruleEngine by lazy { RuleEngine(scheduleEngine) }
    val responseEngine by lazy { ResponseEngine(this) }

    val notificationReplySender by lazy { NotificationReplySender(this) }

    val multiDeviceManager: com.example.connection.multidevice.MultiDeviceManager by lazy {
        com.example.connection.multidevice.MultiDeviceManager(
            context = this,
            audioTranscriptionService = audioTranscriptionService,
            messageRepository = messageRepository,
            settingsRepository = settingsRepository,
            scope = applicationScope,
            messageEngineProvider = { messageEngine }
        )
    }

    val multiDeviceReplySender by lazy {
        com.example.connection.multidevice.MultiDeviceReplySender(
            notificationReplySender = notificationReplySender,
            multiDeviceManager = multiDeviceManager
        )
    }

    val replyScheduler by lazy { ReplyScheduler(multiDeviceReplySender, applicationScope) }

    val notificationMessageReceiver by lazy { NotificationMessageReceiver() }

    val messageEngine by lazy {
        MessageEngine(
            ruleRepository = ruleRepository,
            messageRepository = messageRepository,
            contactRepository = contactRepository,
            settingsRepository = settingsRepository,
            antiLoopEngine = antiLoopEngine,
            ruleEngine = ruleEngine,
            responseEngine = responseEngine,
            replyScheduler = replyScheduler,
            audioTranscriptionService = audioTranscriptionService,
            aiReplyService = aiReplyService,
            voiceNoteResolver = voiceNoteResolver,
            context = this,
            handoffManager = handoffManager
        )
    }

    val batteryTuyaManager by lazy {
        com.example.automation.BatteryTuyaManager(
            context = this,
            settingsRepository = settingsRepository,
            scope = applicationScope
        )
    }

    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected = _isServiceConnected.asStateFlow()

    fun setServiceConnected(connected: Boolean) {
        _isServiceConnected.value = connected
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Connect the NotificationMessageReceiver to the MessageEngine
        notificationMessageReceiver.startListening { message ->
            messageEngine.processMessage(message)
        }

        // Start Tuya Battery Monitor
        batteryTuyaManager.start()

        // Clean up any historical system notifications, duplicate entries, and load/purge persisted handoffs
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                messageRepository.cleanupSystemAndDuplicateMessages()
            } catch (_: Exception) {}
            try {
                val aiCfg = settingsRepository.getAiAssistantSettingsSync()
                handoffManager.loadPersistedSessions(autoResumeHours = aiCfg.handoffAutoResumeHours)
            } catch (_: Exception) {}
        }
    }

    companion object {
        lateinit var instance: WhatsBotApp
            private set
    }
}
