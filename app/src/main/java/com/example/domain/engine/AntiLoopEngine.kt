package com.example.domain.engine

import com.example.domain.model.IncomingMessage
import com.example.utils.TextNormalizer
import java.util.concurrent.ConcurrentHashMap

class AntiLoopEngine {

    // messageId or hash -> timestamp
    private val processedMessageHashes = ConcurrentHashMap<String, Long>()

    // contactIdentifier -> list of reply timestamps
    private val contactReplyTimestamps = ConcurrentHashMap<String, MutableList<Long>>()

    // Recent bot reply texts -> timestamps to prevent self-trigger loop
    private val recentSentReplies = ConcurrentHashMap<String, Long>()

    /**
     * Checks if this message was already received within the deduplication window.
     * Returns true if it's a duplicate and should be dropped.
     */
    fun isDuplicateMessage(
        message: IncomingMessage,
        deduplicationSeconds: Int = 30,
        nowTimestamp: Long = System.currentTimeMillis()
    ): Boolean {
        cleanupOldHashes(nowTimestamp, deduplicationSeconds * 1000L)

        val normalized = TextNormalizer.normalize(message.text)
        val sender = message.senderName ?: "unknown"
        val conv = message.conversationId ?: "unknown"
        val hash = "${sender}_${conv}_$normalized"

        val lastSeen = processedMessageHashes[hash]
        if (lastSeen != null && (nowTimestamp - lastSeen) < deduplicationSeconds * 1000L) {
            return true
        }

        processedMessageHashes[hash] = nowTimestamp
        return false
    }

    /**
     * Checks if the message content matches a reply recently sent by the bot (echo prevention).
     */
    fun isEchoFromBot(
        text: String,
        nowTimestamp: Long = System.currentTimeMillis(),
        windowMs: Long = 15_000L
    ): Boolean {
        val normalized = TextNormalizer.normalize(text)
        val sentTime = recentSentReplies[normalized] ?: return false
        return (nowTimestamp - sentTime) < windowMs
    }

    /**
     * Records a sent reply text to prevent echo loops.
     */
    fun recordSentReply(text: String, nowTimestamp: Long = System.currentTimeMillis()) {
        val normalized = TextNormalizer.normalize(text)
        recentSentReplies[normalized] = nowTimestamp
    }

    /**
     * Checks if the contact has exceeded the maximum allowed replies per time window.
     * Returns true if reply is allowed, false if limit was reached.
     */
    fun canReplyToContact(
        contactIdentifier: String,
        maxReplies: Int,
        windowMinutes: Int,
        nowTimestamp: Long = System.currentTimeMillis()
    ): Boolean {
        val windowMs = windowMinutes * 60 * 1000L
        val timestamps = contactReplyTimestamps.getOrPut(contactIdentifier) { mutableListOf() }

        synchronized(timestamps) {
            // Prune timestamps outside the window
            timestamps.removeAll { nowTimestamp - it > windowMs }

            return timestamps.size < maxReplies
        }
    }

    /**
     * Records a reply sent to a contact.
     */
    fun recordReplySentToContact(
        contactIdentifier: String,
        nowTimestamp: Long = System.currentTimeMillis()
    ) {
        val timestamps = contactReplyTimestamps.getOrPut(contactIdentifier) { mutableListOf() }
        synchronized(timestamps) {
            timestamps.add(nowTimestamp)
        }
    }

    private fun cleanupOldHashes(now: Long, maxAgeMs: Long) {
        val iterator = processedMessageHashes.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value > maxAgeMs) {
                iterator.remove()
            }
        }
        val echoIterator = recentSentReplies.entries.iterator()
        while (echoIterator.hasNext()) {
            val entry = echoIterator.next()
            if (now - entry.value > 60_000L) {
                echoIterator.remove()
            }
        }
    }

    fun clearAll() {
        processedMessageHashes.clear()
        contactReplyTimestamps.clear()
        recentSentReplies.clear()
    }
}
