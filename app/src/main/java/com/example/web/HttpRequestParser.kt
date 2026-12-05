package com.example.web

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

data class ParsedHttpRequest(
    val method: String,
    val rawPath: String,
    val cleanPath: String,
    val headers: Map<String, String>,
    val body: String
)

/**
 * Byte-accurate HTTP/1.x request parser.
 *
 * Uses raw byte counts for Content-Length (and chunked bodies) rather than
 * character counts so multi-byte UTF-8 payloads (Portuguese accents, emojis, etc.)
 * never block waiting for extra characters that will never arrive.
 */
object HttpRequestParser {

    private const val MAX_HEADER_BYTES = 64 * 1024
    private const val MAX_BODY_BYTES = 4 * 1024 * 1024

    fun parse(inputStream: InputStream): ParsedHttpRequest? {
        val buffered = inputStream as? BufferedInputStream ?: BufferedInputStream(inputStream)

        val requestLine = readLineIso8859(buffered) ?: return null
        if (requestLine.isBlank()) return null

        val parts = requestLine.trim().split(Regex("\\s+"))
        if (parts.size < 2) return null

        val method = parts[0].uppercase()
        val rawPath = parts[1]
        val cleanPath = rawPath.substringBefore("?")

        val headers = mutableMapOf<String, String>()
        var totalHeaderBytes = requestLine.length + 2
        while (true) {
            val line = readLineIso8859(buffered) ?: break
            if (line.isEmpty()) break
            totalHeaderBytes += line.length + 2
            if (totalHeaderBytes > MAX_HEADER_BYTES) {
                throw IllegalArgumentException("HTTP headers exceed $MAX_HEADER_BYTES bytes")
            }
            val colonIdx = line.indexOf(':')
            if (colonIdx > 0) {
                val key = line.substring(0, colonIdx).trim().lowercase()
                val value = line.substring(colonIdx + 1).trim()
                headers[key] = value
            }
        }

        val transferEncoding = headers["transfer-encoding"]?.lowercase().orEmpty()
        val contentLength = headers["content-length"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0

        val bodyBytes = when {
            "chunked" in transferEncoding -> readChunkedBody(buffered)
            contentLength > 0 -> {
                if (contentLength > MAX_BODY_BYTES) {
                    throw IllegalArgumentException("HTTP body exceeds $MAX_BODY_BYTES bytes")
                }
                readExactBytes(buffered, contentLength)
            }
            else -> ByteArray(0)
        }

        val body = if (bodyBytes.isNotEmpty()) {
            String(bodyBytes, Charsets.UTF_8)
        } else {
            ""
        }

        return ParsedHttpRequest(
            method = method,
            rawPath = rawPath,
            cleanPath = cleanPath,
            headers = headers,
            body = body
        )
    }

    private fun readLineIso8859(input: InputStream): String? {
        val baos = ByteArrayOutputStream(128)
        var anyRead = false
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (anyRead || baos.size() > 0) {
                    String(baos.toByteArray(), Charsets.ISO_8859_1)
                } else {
                    null
                }
            }
            anyRead = true
            if (b == '\n'.code) {
                break
            }
            if (b != '\r'.code) {
                baos.write(b)
                if (baos.size() > MAX_HEADER_BYTES) {
                    throw IllegalArgumentException("HTTP header line too long")
                }
            }
        }
        return String(baos.toByteArray(), Charsets.ISO_8859_1)
    }

    private fun readExactBytes(input: InputStream, expectedLength: Int): ByteArray {
        val buffer = ByteArray(expectedLength)
        var totalRead = 0
        while (totalRead < expectedLength) {
            val count = input.read(buffer, totalRead, expectedLength - totalRead)
            if (count == -1) break
            totalRead += count
        }
        return if (totalRead == expectedLength) buffer else buffer.copyOf(totalRead)
    }

    private fun readChunkedBody(input: InputStream): ByteArray {
        val result = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readLineIso8859(input) ?: break
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (chunkSize <= 0) {
                // Consume optional trailing headers until blank line
                while (true) {
                    val trailer = readLineIso8859(input) ?: break
                    if (trailer.isEmpty()) break
                }
                break
            }
            if (result.size() + chunkSize > MAX_BODY_BYTES) {
                throw IllegalArgumentException("Chunked HTTP body exceeds $MAX_BODY_BYTES bytes")
            }
            val chunk = readExactBytes(input, chunkSize)
            result.write(chunk)
            // Consume CRLF after chunk payload
            readLineIso8859(input)
        }
        return result.toByteArray()
    }
}
