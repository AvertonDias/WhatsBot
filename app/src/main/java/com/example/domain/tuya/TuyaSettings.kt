package com.example.domain.tuya

data class TuyaSettings(
    val enabled: Boolean = false,
    val useBackendProxy: Boolean = false, // Se true, envia comandos para o backend seguro sem precisar de clientSecret no Android
    val backendUrl: String = "", // URL do endpoint seguro (ex: https://us-central1-meu-projeto.cloudfunctions.net/tuyaPowerToggle)
    val backendAuthToken: String = "", // Token opcional de autorização do backend (Bearer ou API Key)
    val clientId: String = "",
    val clientSecret: String = "",
    val deviceId: String = "",
    val region: String = "us", // us, eu, cn, in
    val enableAutoTurnOn: Boolean = true, // Ativar gatilho de ligar automaticamente
    val minBatteryLevel: Int = 20, // Ligar tomada quando bateria <= minBatteryLevel
    val enableAutoTurnOff: Boolean = true, // Ativar gatilho de desligar automaticamente
    val maxBatteryLevel: Int = 85, // Desligar tomada quando bateria >= maxBatteryLevel
    val lastAction: String? = null,
    val lastActionTimestamp: Long = 0L,
    val lastError: String? = null
) {
    val endpoint: String
        get() = when (region.lowercase()) {
            "eu" -> "https://openapi.tuyaeu.com"
            "cn" -> "https://openapi.tuyacn.com"
            "in" -> "https://openapi.tuyain.com"
            else -> "https://openapi.tuyaus.com" // Americas
        }

    val isConfigured: Boolean
        get() = if (useBackendProxy) {
            backendUrl.isNotBlank() && deviceId.isNotBlank()
        } else {
            clientId.isNotBlank() && clientSecret.isNotBlank() && deviceId.isNotBlank()
        }
}
