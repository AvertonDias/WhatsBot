package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.domain.auth.AuthUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed class SyncResult {
    data class Success(val message: String, val count: Int = 0) : SyncResult()
    data class Error(val message: String) : SyncResult()
}

class FirestoreSyncRepository(
    private val context: Context,
    private val ruleRepository: RuleRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository
) {
    private val firestore: FirebaseFirestore? by lazy {
        try {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Upload local rules and settings to user's private Firestore document.
     */
    suspend fun backupToCloud(user: AuthUser? = null): SyncResult = withContext(Dispatchers.IO) {
        val currentUser = user ?: authRepository.getCurrentUser()
            ?: return@withContext SyncResult.Error("Faça login para salvar na nuvem do Firebase.")
        val db = firestore ?: return@withContext SyncResult.Error("Firebase Firestore não inicializado.")

        try {
            val rules = ruleRepository.getAllRulesSync()
            val rulesJson = ruleRepository.exportRulesToJson()
            val tuya = settingsRepository.getTuyaSettingsSync()
            val inactivity = settingsRepository.getInactivitySettingsSync()

            val backupData = mutableMapOf<String, Any>()
            backupData["uid"] = currentUser.uid
            backupData["email"] = currentUser.email ?: ""
            backupData["rulesJson"] = rulesJson
            backupData["rulesCount"] = rules.size
            backupData["updatedAt"] = System.currentTimeMillis()

            // Backup Tuya Smart Plug Settings
            val tuyaMap: Map<String, Any> = mapOf(
                "enabled" to tuya.enabled,
                "useBackendProxy" to tuya.useBackendProxy,
                "backendUrl" to tuya.backendUrl,
                "backendAuthToken" to tuya.backendAuthToken,
                "clientId" to tuya.clientId,
                "clientSecret" to tuya.clientSecret,
                "deviceId" to tuya.deviceId,
                "region" to tuya.region,
                "enableAutoTurnOn" to tuya.enableAutoTurnOn,
                "minBatteryLevel" to tuya.minBatteryLevel,
                "enableAutoTurnOff" to tuya.enableAutoTurnOff,
                "maxBatteryLevel" to tuya.maxBatteryLevel
            )
            backupData["tuyaSettings"] = tuyaMap

            // Backup Inactivity Settings
            val inactivityMap: Map<String, Any> = mapOf(
                "enabled" to inactivity.enabled,
                "checkTimeMinutes" to inactivity.checkTimeMinutes,
                "checkMessage" to inactivity.checkMessage,
                "closeTimeMinutes" to inactivity.closeTimeMinutes,
                "closeMessage" to inactivity.closeMessage
            )
            backupData["inactivitySettings"] = inactivityMap

            // Backup AI Assistant Settings & Knowledge Spreadsheets
            val aiSettings = settingsRepository.getAiAssistantSettingsSync()
            val aiMap: Map<String, Any> = mapOf(
                "aiTriggersEnabled" to aiSettings.aiTriggersEnabled,
                "enhanceTextRulesWithAi" to aiSettings.enhanceTextRulesWithAi,
                "autoReplyOnNoMatch" to aiSettings.autoReplyOnNoMatch,
                "includeRulesContext" to aiSettings.includeRulesContext,
                "replyInGroups" to aiSettings.replyInGroups,
                "tone" to aiSettings.tone.name,
                "systemPrompt" to aiSettings.systemPrompt,
                "addAiSignature" to aiSettings.addAiSignature,
                "knowledgeSpreadsheetUrls" to aiSettings.knowledgeSpreadsheetUrls,
                "assistantName" to aiSettings.assistantName,
                "ownerName" to aiSettings.ownerName,
                "greetingEnabled" to aiSettings.greetingEnabled,
                "greetingTemplate" to aiSettings.greetingTemplate,
                "greetOnlyOnFirstContact" to aiSettings.greetOnlyOnFirstContact,
                "greetingInactivityHours" to aiSettings.greetingInactivityHours,
                "handoffEnabled" to aiSettings.handoffEnabled,
                "handoffMessage" to aiSettings.handoffMessage,
                "handoffHumanKeywords" to aiSettings.handoffHumanKeywords,
                "handoffAutoResumeHours" to aiSettings.handoffAutoResumeHours,
                "handoffNotifyOnTransfer" to aiSettings.handoffNotifyOnTransfer
            )
            backupData["aiSettings"] = aiMap

            kotlinx.coroutines.withTimeout(15000L) {
                db.collection("user_backups")
                    .document(currentUser.uid)
                    .set(backupData, SetOptions.merge())
                    .await()
            }

            SyncResult.Success("Backup de ${rules.size} regras salvo na nuvem com sucesso!", count = rules.size)
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            SyncResult.Error("Tempo limite esgotado ao conectar ao Firestore. Verifique as regras do Firebase ou sua conexão com a internet.")
        } catch (e: Exception) {
            SyncResult.Error("Falha ao salvar no Firebase: ${e.localizedMessage ?: e.message}")
        }
    }

    /**
     * Download and restore rules from user's private Firestore document into local Room DB.
     */
    suspend fun restoreFromCloud(user: AuthUser? = null): SyncResult = withContext(Dispatchers.IO) {
        val currentUser = user ?: authRepository.getCurrentUser()
            ?: return@withContext SyncResult.Error("Faça login para restaurar da nuvem do Firebase.")
        val db = firestore ?: return@withContext SyncResult.Error("Firebase Firestore não inicializado.")

        try {
            val doc = kotlinx.coroutines.withTimeout(15000L) {
                db.collection("user_backups")
                    .document(currentUser.uid)
                    .get()
                    .await()
            }

            if (!doc.exists()) {
                return@withContext SyncResult.Error("Nenhum backup encontrado na sua conta do Firebase.")
            }

            val rulesJson = doc.getString("rulesJson")
            if (rulesJson.isNullOrBlank()) {
                return@withContext SyncResult.Error("O backup na nuvem não contém regras válidas.")
            }

            val importResult = ruleRepository.importRulesFromJson(rulesJson)
            val importedCount = importResult.getOrThrow()

            // Restore Tuya Settings if present in cloud backup
            @Suppress("UNCHECKED_CAST")
            val tuyaMap = doc.get("tuyaSettings") as? Map<String, Any>
            if (tuyaMap != null) {
                val tuyaEnabled = tuyaMap["enabled"] as? Boolean ?: false
                val useBackendProxy = tuyaMap["useBackendProxy"] as? Boolean ?: false
                val backendUrl = tuyaMap["backendUrl"] as? String ?: ""
                val backendAuthToken = tuyaMap["backendAuthToken"] as? String ?: ""
                val clientId = tuyaMap["clientId"] as? String ?: ""
                val clientSecret = tuyaMap["clientSecret"] as? String ?: ""
                val deviceId = tuyaMap["deviceId"] as? String ?: ""
                val region = tuyaMap["region"] as? String ?: "us"
                val enableAutoTurnOn = tuyaMap["enableAutoTurnOn"] as? Boolean ?: true
                val minBattery = (tuyaMap["minBatteryLevel"] as? Number)?.toInt() ?: 20
                val enableAutoTurnOff = tuyaMap["enableAutoTurnOff"] as? Boolean ?: true
                val maxBattery = (tuyaMap["maxBatteryLevel"] as? Number)?.toInt() ?: 85

                settingsRepository.updateTuyaSettings(
                    enabled = tuyaEnabled,
                    clientId = clientId,
                    clientSecret = clientSecret,
                    deviceId = deviceId,
                    region = region,
                    enableAutoTurnOn = enableAutoTurnOn,
                    minBattery = minBattery,
                    enableAutoTurnOff = enableAutoTurnOff,
                    maxBattery = maxBattery,
                    useBackendProxy = useBackendProxy,
                    backendUrl = backendUrl,
                    backendAuthToken = backendAuthToken
                )
            }

            // Restore Inactivity Settings if present in cloud backup
            @Suppress("UNCHECKED_CAST")
            val inactivityMap = doc.get("inactivitySettings") as? Map<String, Any>
            if (inactivityMap != null) {
                val inactEnabled = inactivityMap["enabled"] as? Boolean ?: true
                val checkTime = (inactivityMap["checkTimeMinutes"] as? Number)?.toInt() ?: 2
                val checkMsg = inactivityMap["checkMessage"] as? String ?: com.example.domain.model.InactivitySettings.DEFAULT_CHECK_MESSAGE
                val closeTime = (inactivityMap["closeTimeMinutes"] as? Number)?.toInt() ?: 3
                val closeMsg = inactivityMap["closeMessage"] as? String ?: com.example.domain.model.InactivitySettings.DEFAULT_CLOSE_MESSAGE

                settingsRepository.updateInactivitySettings(
                    enabled = inactEnabled,
                    checkTimeMinutes = checkTime,
                    checkMessage = checkMsg,
                    closeTimeMinutes = closeTime,
                    closeMessage = closeMsg
                )
            }

            // Restore AI Settings if present in cloud backup
            @Suppress("UNCHECKED_CAST")
            val aiMap = doc.get("aiSettings") as? Map<String, Any>
            if (aiMap != null) {
                val toneName = aiMap["tone"] as? String ?: com.example.domain.ai.AiTone.FRIENDLY.name
                val tone = try {
                    com.example.domain.ai.AiTone.valueOf(toneName)
                } catch (_: Exception) {
                    com.example.domain.ai.AiTone.FRIENDLY
                }
                @Suppress("UNCHECKED_CAST")
                val sheets = (aiMap["knowledgeSpreadsheetUrls"] as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.distinct()
                    ?: emptyList()

                @Suppress("UNCHECKED_CAST")
                val handoffKeywords = (aiMap["handoffHumanKeywords"] as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.distinct()
                    ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_HANDOFF_KEYWORDS

                settingsRepository.updateAiAssistantSettings(
                    com.example.domain.ai.AiAssistantSettings(
                        aiTriggersEnabled = aiMap["aiTriggersEnabled"] as? Boolean ?: true,
                        enhanceTextRulesWithAi = aiMap["enhanceTextRulesWithAi"] as? Boolean ?: false,
                        autoReplyOnNoMatch = aiMap["autoReplyOnNoMatch"] as? Boolean ?: false,
                        includeRulesContext = aiMap["includeRulesContext"] as? Boolean ?: true,
                        replyInGroups = aiMap["replyInGroups"] as? Boolean ?: false,
                        tone = tone,
                        systemPrompt = (aiMap["systemPrompt"] as? String)?.ifBlank { null }
                            ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_SYSTEM_PROMPT,
                        addAiSignature = aiMap["addAiSignature"] as? Boolean ?: false,
                        knowledgeSpreadsheetUrls = sheets,
                        assistantName = (aiMap["assistantName"] as? String)?.ifBlank { null }
                            ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_ASSISTANT_NAME,
                        ownerName = (aiMap["ownerName"] as? String)?.ifBlank { null }
                            ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_OWNER_NAME,
                        greetingEnabled = aiMap["greetingEnabled"] as? Boolean ?: true,
                        greetingTemplate = (aiMap["greetingTemplate"] as? String)?.ifBlank { null }
                            ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_GREETING_TEMPLATE,
                        greetOnlyOnFirstContact = aiMap["greetOnlyOnFirstContact"] as? Boolean ?: true,
                        greetingInactivityHours = (aiMap["greetingInactivityHours"] as? Number)?.toInt() ?: 24,
                        handoffEnabled = aiMap["handoffEnabled"] as? Boolean ?: true,
                        handoffMessage = (aiMap["handoffMessage"] as? String)?.ifBlank { null }
                            ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE,
                        handoffHumanKeywords = handoffKeywords,
                        handoffAutoResumeHours = (aiMap["handoffAutoResumeHours"] as? Number)?.toInt() ?: 24,
                        handoffNotifyOnTransfer = aiMap["handoffNotifyOnTransfer"] as? Boolean ?: true
                    )
                )
            }

            SyncResult.Success("$importedCount regras e configurações restauradas da nuvem com sucesso!", count = importedCount)
        } catch (e: Exception) {
            SyncResult.Error("Falha ao restaurar do Firebase: ${e.localizedMessage ?: e.message}")
        }
    }
}
