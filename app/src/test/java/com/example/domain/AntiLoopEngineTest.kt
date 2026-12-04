package com.example.domain

import com.example.domain.engine.AntiLoopEngine
import com.example.domain.model.IncomingMessage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiLoopEngineTest {

    @Test
    fun `test echo prevention detects identical text previously sent by bot`() {
        val antiLoop = AntiLoopEngine()

        val botReply = "Olá! Como posso ajudar você hoje?"
        antiLoop.recordSentReply(botReply)

        assertTrue(antiLoop.isEchoFromBot(botReply))
        assertTrue(antiLoop.isEchoFromBot("ola como posso ajudar voce hoje"))
        assertFalse(antiLoop.isEchoFromBot("Mensagem diferente do usuário"))
    }

    @Test
    fun `test deduplication window prevents duplicate message`() {
        val antiLoop = AntiLoopEngine()

        val message1 = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Pedro",
            conversationId = "Pedro",
            text = "Olá",
            timestamp = 10000L
        )

        // First time not duplicate
        assertFalse(antiLoop.isDuplicateMessage(message1, deduplicationSeconds = 30, nowTimestamp = 10000L))

        val message2 = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "Pedro",
            conversationId = "Pedro",
            text = "Olá",
            timestamp = 15000L
        )

        // Second time within 30 seconds -> DUPLICATE
        assertTrue(antiLoop.isDuplicateMessage(message2, deduplicationSeconds = 30, nowTimestamp = 15000L))
    }

    @Test
    fun `test rate limit per contact`() {
        val antiLoop = AntiLoopEngine()
        val contact = "5511999998888"

        // Max 3 replies per 60 minutes
        for (i in 1..3) {
            assertTrue(antiLoop.canReplyToContact(contact, maxReplies = 3, windowMinutes = 60))
            antiLoop.recordReplySentToContact(contact, nowTimestamp = System.currentTimeMillis())
        }

        // 4th reply is blocked
        assertFalse(antiLoop.canReplyToContact(contact, maxReplies = 3, windowMinutes = 60))
    }
}
