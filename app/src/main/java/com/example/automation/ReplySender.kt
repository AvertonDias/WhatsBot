package com.example.automation

import com.example.domain.model.IncomingMessage
import com.example.domain.model.Reply
import com.example.domain.model.SendResult

interface ReplySender {
    suspend fun sendReply(
        message: IncomingMessage,
        reply: Reply
    ): SendResult
}
