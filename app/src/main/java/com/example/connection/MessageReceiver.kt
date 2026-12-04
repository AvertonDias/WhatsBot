package com.example.connection

import com.example.domain.model.IncomingMessage

interface MessageReceiver {
    fun startListening(onMessageReceived: suspend (IncomingMessage) -> Unit)
    fun stopListening()
}
