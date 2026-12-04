package com.example.connection.multidevice

enum class MultiDeviceStatus {
    DISCONNECTED,
    CONNECTING,
    WAITING_PAIRING_CODE,
    CONNECTED,
    ERROR
}

data class MultiDeviceState(
    val status: MultiDeviceStatus = MultiDeviceStatus.DISCONNECTED,
    val isConnected: Boolean = false,
    val isRequestingPairingCode: Boolean = false,
    val connectedPhoneNumber: String? = null,
    val activePairingCode: String? = null,
    val qrCodeBase64: String? = null,
    val instanceName: String = "WhatsBot",
    val apiUrl: String = "",
    val profileName: String? = null,
    val statusMessage: String = "Desconectado",
    val lastError: String? = null,
    val isTestingSend: Boolean = false,
    val lastTestSendResult: String? = null,
    val transcribedAudiosCount: Int = 0,
    val messagesReceivedCount: Int = 0,
    val repliesSentCount: Int = 0,
    val recentTranscriptions: List<AudioTranscriptionLogItem> = emptyList()
)

data class AudioTranscriptionLogItem(
    val id: String,
    val senderName: String,
    val contactId: String,
    val timestamp: Long,
    val transcribedText: String,
    val replySent: String? = null,
    val isSuccess: Boolean = true
)
