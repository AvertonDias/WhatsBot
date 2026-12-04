package com.example.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import com.example.data.repository.SettingsRepository
import com.example.domain.tuya.TuyaCloudClient
import com.example.domain.tuya.TuyaResult
import com.example.domain.tuya.TuyaSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class BatteryStatusInfo(
    val level: Int = -1,
    val isCharging: Boolean = false,
    val plugType: String = "Desconhecido"
)

class BatteryTuyaManager(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val tuyaClient: TuyaCloudClient = TuyaCloudClient(),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default)
) {

    private val _currentBatteryStatus = MutableStateFlow(BatteryStatusInfo())
    val currentBatteryStatus: StateFlow<BatteryStatusInfo> = _currentBatteryStatus.asStateFlow()

    private val actionMutex = Mutex()
    private var isReceiverRegistered = false
    private var lastTurnOnAttemptTime = 0L
    private var lastTurnOffAttemptTime = 0L

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1

                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL

                val chargePlug = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
                val plugType = when (chargePlug) {
                    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                    BatteryManager.BATTERY_PLUGGED_AC -> "Carregador de Parede (AC)"
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Carregador Sem Fio"
                    else -> if (isCharging) "Conectado à energia" else "Bateria"
                }

                val info = BatteryStatusInfo(
                    level = batteryPct,
                    isCharging = isCharging,
                    plugType = plugType
                )
                _currentBatteryStatus.value = info

                evaluateAutomation(info)
            }
        }
    }

    fun start() {
        if (!isReceiverRegistered) {
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            context.registerReceiver(batteryReceiver, filter)
            isReceiverRegistered = true
            Log.i("BatteryTuyaManager", "Monitor de bateria Tuya iniciado.")
        }
    }

    fun stop() {
        if (isReceiverRegistered) {
            try {
                context.unregisterReceiver(batteryReceiver)
            } catch (e: Exception) {
                Log.w("BatteryTuyaManager", "Erro ao desregistrar receiver", e)
            }
            isReceiverRegistered = false
        }
    }

    private fun evaluateAutomation(info: BatteryStatusInfo) {
        if (info.level <= 0) return

        scope.launch {
            val settings = settingsRepository.tuyaSettings.first()
            if (!settings.enabled || !settings.isConfigured) return@launch

            val now = System.currentTimeMillis()

            // CASO 1: Bateria baixa (<= minBatteryLevel) e NÃO está carregando -> LIGAR TOMADA (se habilitado)
            if (settings.enableAutoTurnOn && info.level <= settings.minBatteryLevel && !info.isCharging) {
                // Previne disparos repetitivos (cooldown de 2 minutos)
                if (now - lastTurnOnAttemptTime > 120_000L) {
                    lastTurnOnAttemptTime = now
                    executeTuyaPowerChange(settings, turnOn = true, info.level)
                }
            }

            // CASO 2: Bateria cheia/desejada (>= maxBatteryLevel) e ESTÁ carregando -> DESLIGAR TOMADA (se habilitado)
            if (settings.enableAutoTurnOff && info.level >= settings.maxBatteryLevel && info.isCharging) {
                // Previne disparos repetitivos (cooldown de 2 minutos)
                if (now - lastTurnOffAttemptTime > 120_000L) {
                    lastTurnOffAttemptTime = now
                    executeTuyaPowerChange(settings, turnOn = false, info.level)
                }
            }
        }
    }

    suspend fun executeManualToggle(turnOn: Boolean): TuyaResult<Boolean> {
        val settings = settingsRepository.tuyaSettings.first()
        return executeTuyaPowerChange(settings, turnOn, _currentBatteryStatus.value.level, isManual = true)
    }

    suspend fun testConnection(): TuyaResult<Boolean?> {
        val settings = settingsRepository.tuyaSettings.first()
        return tuyaClient.getDeviceStatus(settings)
    }

    private suspend fun executeTuyaPowerChange(
        settings: TuyaSettings,
        turnOn: Boolean,
        batteryLevel: Int,
        isManual: Boolean = false
    ): TuyaResult<Boolean> = actionMutex.withLock {
        val actionName = if (turnOn) "Ligar Tomada" else "Desligar Tomada"
        val triggerReason = if (isManual) "Manual pelo usuário" else "Bateria em $batteryLevel%"
        Log.i("BatteryTuyaManager", "Disparando $actionName (Motivo: $triggerReason)...")

        val result = tuyaClient.setPower(settings, turnOn)
        when (result) {
            is TuyaResult.Success -> {
                val record = "$actionName ($triggerReason) em ${java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}"
                settingsRepository.recordTuyaAction(record, null)
                Log.i("BatteryTuyaManager", "Sucesso: $record")
            }
            is TuyaResult.Error -> {
                val errorMsg = "Falha ao $actionName: ${result.error}"
                settingsRepository.recordTuyaAction("Erro: $actionName ($triggerReason)", errorMsg)
                Log.e("BatteryTuyaManager", errorMsg)
            }
        }
        result
    }
}
