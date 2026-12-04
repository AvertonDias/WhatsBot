package com.example.automation

import com.example.domain.model.IncomingMessage
import com.example.domain.model.Reply
import com.example.domain.model.SendResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ReplyScheduler(
    private val replySender: ReplySender,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.Default)
) {

    /**
     * Schedules a reply with specified delay and invokes onComplete callback with SendResult.
     */
    fun scheduleReply(
        message: IncomingMessage,
        reply: Reply,
        onComplete: suspend (SendResult) -> Unit
    ) {
        coroutineScope.launch {
            if (reply.delayMs > 0) {
                delay(reply.delayMs)
            }
            val result = replySender.sendReply(message, reply)
            onComplete(result)
        }
    }
}
