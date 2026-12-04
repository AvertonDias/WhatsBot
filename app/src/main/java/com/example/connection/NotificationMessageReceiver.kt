package com.example.connection

import com.example.domain.model.IncomingMessage

class NotificationMessageReceiver : MessageReceiver {

    private var messageListener: (suspend (IncomingMessage) -> Unit)? = null

    override fun startListening(onMessageReceived: suspend (IncomingMessage) -> Unit) {
        this.messageListener = onMessageReceived
    }

    override fun stopListening() {
        this.messageListener = null
    }

    suspend fun dispatchIncomingMessage(message: IncomingMessage) {
        messageListener?.invoke(message)
    }
}
