package com.example.domain.spreadsheet

import com.example.domain.flow.CodeFlowManager
import com.example.domain.model.IncomingMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateFirstNameDisambiguationTest {

    private val csvWithMultipleMarias = """
        Congregação ID,690-273-770,,
        PIN da congregação,87825641,,
        Todos os grupos - Todos,,,
        Sobrenome,Primeiro nome,PIN,Telefone
        Dias,Averton,6047-6044,35991210466
        Oliveira,Maria,7341-2943,35 9152-0730
        Valério,Maria,6190-0468,35 9964-8273
        Fernandes,Maria,5520-9961,-
        Silva,Maria,8242-8767,35 8883-4937
    """.trimIndent()

    @Test
    fun `nao adivinha quando primeiro nome esta repetido na planilha e lista nomes completos`() {
        val result = SpreadsheetLookupService.parseAndSearch(
            csvText = csvWithMultipleMarias,
            senderName = "Averton Dias",
            messageText = "qual o pin da Maria",
            idColumn = "B",
            resultColumn = "C, B"
        )

        assertFalse(result.found)
        assertTrue(result.isAmbiguous)
        assertEquals(4, result.ambiguousCandidates.size)

        val formatted = SpreadsheetLookupService.formatDisambiguationMessage(result.ambiguousCandidates)
        assertTrue(formatted.contains("Encontrei mais de uma pessoa com esse nome:"))
        assertTrue(formatted.contains("1 - Maria Oliveira"))
        assertTrue(formatted.contains("2 - Maria Valério"))
        assertTrue(formatted.contains("3 - Maria Fernandes"))
        assertTrue(formatted.contains("4 - Maria Silva"))
        assertTrue(formatted.contains("Digite o número correspondente à pessoa desejada."))
    }

    @Test
    fun `retorna diretamente quando nome completo com sobrenome e informado`() {
        val result = SpreadsheetLookupService.parseAndSearch(
            csvText = csvWithMultipleMarias,
            senderName = "Averton Dias",
            messageText = "qual o pin da Maria Fernandes",
            idColumn = "B",
            resultColumn = "C, B"
        )

        assertTrue(result.found)
        assertFalse(result.isAmbiguous)
        assertEquals("Maria Fernandes", result.fullName)
        assertEquals("5520-9961", result.pin)
    }

    @Test
    fun `codeFlowManager permite escolher numero 3 quando ha varias Marias sem cancelar`() = runBlocking {
        val manager = CodeFlowManager()
        val contact = "35991210466"

        fun msg(text: String) = IncomingMessage(
            id = System.nanoTime().toString(),
            packageName = "com.whatsapp",
            senderName = "Averton Dias",
            senderPhone = contact,
            conversationId = contact,
            text = text,
            timestamp = System.currentTimeMillis()
        )

        manager.handleMessage(msg("meu pin"), contact, csvWithMultipleMarias)
        manager.handleMessage(msg("2"), contact, csvWithMultipleMarias)

        val disambiguationReply = manager.handleMessage(msg("Maria"), contact, csvWithMultipleMarias)
        assertNotNull(disambiguationReply)
        assertTrue(disambiguationReply!!.text.contains("1 - Maria Oliveira"))
        assertTrue(disambiguationReply.text.contains("2 - Maria Valério"))
        assertTrue(disambiguationReply.text.contains("3 - Maria Fernandes"))
        assertTrue(disambiguationReply.text.contains("4 - Maria Silva"))
        assertTrue(disambiguationReply.text.contains("Digite o número correspondente à pessoa desejada."))

        // Escolher opção 3 deve selecionar Maria Fernandes (e NÃO cancelar)
        val choiceReply = manager.handleMessage(msg("3"), contact, csvWithMultipleMarias)
        assertNotNull(choiceReply)
        assertTrue(choiceReply!!.text.contains("Primeiro nome: Maria"))
        assertTrue(choiceReply.text.contains("PIN: 5520-9961"))
        assertNull(manager.getSession(contact))
    }

    @Test
    fun `buildKnowledgeContextForAi alerta sobre primeiro nome repetido sem adivinhar`() = runBlocking {
        val contextBlock = SpreadsheetLookupService.buildKnowledgeContextForAi(
            urls = listOf(csvWithMultipleMarias),
            messageText = "qual o pin da Maria",
            senderName = "Averton Dias"
        )

        assertTrue(contextBlock.contains("ALERTA DE NOME REPETIDO"))
        assertTrue(contextBlock.contains("1 - Maria Oliveira"))
        assertTrue(contextBlock.contains("2 - Maria Valério"))
        assertTrue(contextBlock.contains("3 - Maria Fernandes"))
        assertTrue(contextBlock.contains("4 - Maria Silva"))
        assertTrue(contextBlock.contains("Digite o número correspondente à pessoa desejada."))
    }
}
