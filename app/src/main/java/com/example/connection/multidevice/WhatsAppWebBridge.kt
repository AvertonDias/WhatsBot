package com.example.connection.multidevice

import android.webkit.JavascriptInterface

class WhatsAppWebBridge(
    private val onStatusChangedListener: (status: String, details: String) -> Unit,
    private val onPairingCodeListener: (code: String) -> Unit,
    private val onTextMessageListener: (id: String, contactId: String, senderName: String, text: String, isGroup: Boolean) -> Unit,
    private val onAudioMessageListener: (id: String, contactId: String, senderName: String, audioBase64: String, mimeType: String, isGroup: Boolean) -> Unit,
    private val onLogListener: (tag: String, msg: String) -> Unit
) {

    @JavascriptInterface
    fun onStatusChanged(status: String, details: String) {
        onStatusChangedListener(status, details)
    }

    @JavascriptInterface
    fun onPairingCodeReceived(code: String) {
        onPairingCodeListener(code)
    }

    @JavascriptInterface
    fun onTextMessage(id: String, contactId: String, senderName: String, text: String, isGroup: Boolean) {
        onTextMessageListener(id, contactId, senderName, text, isGroup)
    }

    @JavascriptInterface
    fun onAudioMessage(id: String, contactId: String, senderName: String, audioBase64: String, mimeType: String, isGroup: Boolean) {
        onAudioMessageListener(id, contactId, senderName, audioBase64, mimeType, isGroup)
    }

    @JavascriptInterface
    fun onLog(tag: String, msg: String) {
        onLogListener(tag, msg)
    }
}
