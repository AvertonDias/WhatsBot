package com.example.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.concurrent.thread

class HttpRequestParserTest {

    @Test
    fun `parses POST request with multi-byte UTF-8 Portuguese payload without waiting for EOF`() {
        val jsonBody = """
            {
              "message": "Olá! Qual o horário da reunião de hoje? Preciso da congregação e PIN ✨",
              "senderName": "João Conceição",
              "draftSettings": {
                "systemPrompt": "Você é o assistente de atendimento automático no WhatsApp. Seja simpático, claro e objetivo."
              }
            }
        """.trimIndent()

        val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
        // Confirm byte count strictly exceeds Java Char count (this triggered the old BufferedReader hang/reset)
        assertTrue(bodyBytes.size > jsonBody.length)

        val rawHeaders = (
            "POST /api/ai/test HTTP/1.1\r\n" +
                "Host: 192.168.18.54:9999\r\n" +
                "Content-Type: application/json\r\n" +
                "X-Auth-Token: abc-123\r\n" +
                "Content-Length: ${bodyBytes.size}\r\n" +
                "\r\n"
            ).toByteArray(Charsets.ISO_8859_1)

        // Use an unclosed PipedInputStream so any attempt to read past Content-Length would block/fail
        val pipedOut = PipedOutputStream()
        val pipedIn = PipedInputStream(pipedOut, 16 * 1024)

        val writerThread = thread {
            pipedOut.write(rawHeaders)
            pipedOut.write(bodyBytes)
            pipedOut.flush()
            // Intentionally keep pipedOut open briefly like a browser HTTP keep-alive socket waiting for response
            Thread.sleep(250)
            pipedOut.close()
        }

        val startMs = System.currentTimeMillis()
        val parsed = HttpRequestParser.parse(pipedIn)
        val elapsedMs = System.currentTimeMillis() - startMs

        writerThread.join(2000)

        assertNotNull(parsed)
        assertEquals("POST", parsed!!.method)
        assertEquals("/api/ai/test", parsed.cleanPath)
        assertEquals("/api/ai/test", parsed.rawPath)
        assertEquals("abc-123", parsed.headers["x-auth-token"])
        assertEquals(jsonBody, parsed.body)
        // Must return immediately once Content-Length bytes arrive, NOT wait 250ms for stream close
        assertTrue("Parser took ${elapsedMs}ms instead of returning immediately on Content-Length", elapsedMs < 200)
    }

    @Test
    fun `parses chunked transfer encoding with UTF-8 accents`() {
        val part1 = """{"message":"Olá, """
        val part2 = """configuração concluída ✨"}"""
        val b1 = part1.toByteArray(Charsets.UTF_8)
        val b2 = part2.toByteArray(Charsets.UTF_8)

        val requestBytes = buildList<Byte> {
            addAll("POST /api/ai/test HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n".toByteArray(Charsets.ISO_8859_1).toList())
            addAll("${b1.size.toString(16)}\r\n".toByteArray(Charsets.ISO_8859_1).toList())
            addAll(b1.toList())
            addAll("\r\n".toByteArray(Charsets.ISO_8859_1).toList())
            addAll("${b2.size.toString(16)}\r\n".toByteArray(Charsets.ISO_8859_1).toList())
            addAll(b2.toList())
            addAll("\r\n0\r\n\r\n".toByteArray(Charsets.ISO_8859_1).toList())
        }.toByteArray()

        val parsed = HttpRequestParser.parse(ByteArrayInputStream(requestBytes))
        assertNotNull(parsed)
        assertEquals("POST", parsed!!.method)
        assertEquals(part1 + part2, parsed.body)
    }

    @Test
    fun `separates query string into rawPath while keeping cleanPath`() {
        val raw = "GET /api/reports?type=INDIVIDUAL&dateFilter=true HTTP/1.1\r\nHost: localhost\r\n\r\n"
        val parsed = HttpRequestParser.parse(ByteArrayInputStream(raw.toByteArray(Charsets.ISO_8859_1)))
        assertNotNull(parsed)
        assertEquals("GET", parsed!!.method)
        assertEquals("/api/reports", parsed.cleanPath)
        assertEquals("/api/reports?type=INDIVIDUAL&dateFilter=true", parsed.rawPath)
        assertEquals("", parsed.body)
    }

    @Test
    fun `returns null on empty stream`() {
        assertNull(HttpRequestParser.parse(ByteArrayInputStream(ByteArray(0))))
    }
}
