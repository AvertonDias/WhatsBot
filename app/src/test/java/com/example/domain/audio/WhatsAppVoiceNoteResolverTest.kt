package com.example.domain.audio

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WhatsAppVoiceNoteResolverTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `encontra arquivo opus mais recente recursivamente e ignora outros formatos`() = runBlocking {
        val whatsappDir = tempFolder.newFolder("WhatsAppVoiceNotes")
        val weekSubDir = File(whatsappDir, "202649").apply { mkdirs() }
        val now = System.currentTimeMillis()

        // Arquivo antigo fora da tolerância de 30s
        val oldFile = File(weekSubDir, "PTT-old.opus").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(now - 90_000L)
        }

        // Arquivo .jpg recente que deve ser ignorado
        File(weekSubDir, "IMG-recent.jpg").apply {
            writeBytes(byteArrayOf(4, 5, 6))
            setLastModified(now)
        }

        // Áudio recente válido dentro de subpasta
        val recentOpus = File(weekSubDir, "PTT-recent.opus").apply {
            writeBytes(byteArrayOf(7, 8, 9, 10))
            setLastModified(now - 5_000L)
        }

        val resolver = WhatsAppVoiceNoteResolver(
            voiceNotesDirs = listOf(whatsappDir),
            pollIntervalMs = 50L
        )

        val resolved = resolver.findLatestVoiceNote(sinceEpochMs = now, timeoutMs = 1_000L)

        assertNotNull(resolved)
        assertEquals(recentOpus.canonicalPath, resolved?.canonicalPath)
        assertTrue(resolver.isAlreadyProcessed(recentOpus))
        assertTrue(oldFile.exists())
    }

    @Test
    fun `nao retorna o mesmo arquivo de voz duas vezes`() = runBlocking {
        val whatsappDir = tempFolder.newFolder("WhatsAppVoiceNotesDedup")
        val now = System.currentTimeMillis()

        val firstOpus = File(whatsappDir, "PTT-1.opus").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
            setLastModified(now)
        }

        val resolver = WhatsAppVoiceNoteResolver(
            voiceNotesDirs = listOf(whatsappDir),
            pollIntervalMs = 50L
        )

        val firstResult = resolver.findLatestVoiceNote(sinceEpochMs = now, timeoutMs = 500L)
        assertEquals(firstOpus.canonicalPath, firstResult?.canonicalPath)

        // Segunda busca sem novos arquivos deve retornar null
        val secondResult = resolver.findLatestVoiceNote(sinceEpochMs = now, timeoutMs = 200L)
        assertNull(secondResult)
    }

    @Test
    fun `aguarda arquivo parar de crescer antes de retornar`() = runBlocking {
        val whatsappDir = tempFolder.newFolder("WhatsAppVoiceNotesGrowing")
        val now = System.currentTimeMillis()
        val growingFile = File(whatsappDir, "PTT-downloading.opus").apply {
            writeBytes(ByteArray(100) { 1 })
            setLastModified(now)
        }

        val resolver = WhatsAppVoiceNoteResolver(
            voiceNotesDirs = listOf(whatsappDir),
            pollIntervalMs = 80L
        )

        val deferred = async {
            resolver.findLatestVoiceNote(sinceEpochMs = now, timeoutMs = 2_000L)
        }

        // Simula crescimento durante o download
        delay(50L)
        growingFile.appendBytes(ByteArray(150) { 2 })
        growingFile.setLastModified(System.currentTimeMillis())

        val result = deferred.await()
        assertNotNull(result)
        assertEquals(250L, result?.length())
    }

    @Test
    fun `retorna null sem falhar quando pasta nao existe ou prazo expira`() = runBlocking {
        val missingDir = File(tempFolder.root, "Inexistente/WhatsApp Voice Notes")
        val resolver = WhatsAppVoiceNoteResolver(
            voiceNotesDirs = listOf(missingDir),
            pollIntervalMs = 40L
        )

        val result = resolver.findLatestVoiceNote(
            sinceEpochMs = System.currentTimeMillis(),
            timeoutMs = 120L
        )

        assertNull(result)
    }
}
