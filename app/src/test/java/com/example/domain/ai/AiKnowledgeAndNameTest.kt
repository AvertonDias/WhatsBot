package com.example.domain.ai

import com.example.domain.spreadsheet.SpreadsheetLookupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiKnowledgeAndNameTest {

    @Test
    fun resolveGoogleSheetsCsvUrl_preservesGidAndExportsCsv() {
        val url = "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz/edit?gid=123456789#gid=123456789"
        val resolved = SpreadsheetLookupService.resolveGoogleSheetsCsvUrl(url)
        assertEquals(
            "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz/export?format=csv&gid=123456789",
            resolved
        )
    }

    @Test
    fun buildKnowledgeContextForAi_combinesMultipleCsvSpreadsheetsAndPrioritizesMatches() = runBlocking {
        val faqCsv1 = """
            Pergunta,Resposta
            Horário da reunião,"Quarta-feira às 19h30 e Domingo às 10h00"
            Endereço,"Rua das Flores, 120 - Centro"
        """.trimIndent()

        val faqCsv2 = """
            Tópico,Informação Principal
            Território,"Solicite os cartões com o responsável pelo território aos sábados"
            Limpeza,"Grupo 2 responsável pela limpeza desta semana"
        """.trimIndent()

        val context = SpreadsheetLookupService.buildKnowledgeContextForAi(
            urls = listOf(faqCsv1, faqCsv2),
            messageText = "Qual o horário da reunião?",
            senderName = "Maria"
        )

        assertTrue(context.contains("Planilha 1"))
        assertTrue(context.contains("Planilha 2"))
        assertTrue(context.contains("Quarta-feira às 19h30"))
        assertTrue(context.contains("Grupo 2 responsável pela limpeza"))
    }

    @Test
    fun resolvePersonNameFromSpreadsheets_resolvesPhoneFromConfiguredCsv() = runBlocking {
        val directoryCsv = """
            Nome,Telefone,Observação
            Ana Paula Souza,5535991210466,Publicadora
            Carlos Mendes,5535988776655,Ancião
        """.trimIndent()

        val resolved = SpreadsheetLookupService.resolvePersonNameFromSpreadsheets(
            senderName = "35991210466",
            senderPhone = "5535991210466",
            urls = listOf(directoryCsv)
        )

        assertEquals("Ana Paula Souza", resolved)
    }

    @Test
    fun buildKnowledgeContextForAi_parsesMultilineQuotedCellsFromGoogleSheets() = runBlocking {
        val multilineCsv = """
            "Quando alguem pedir o link da reuniao","Quando pedir o PIN"
            "Este é o link do Zoom

            Quinta-feira 19:30
            Sábado 19:00","Olá #Primeiro_Nome!

            ID da congregação: #Congregacao_ID"
        """.trimIndent()

        val status = SpreadsheetLookupService.inspectKnowledgeSpreadsheets(listOf(multilineCsv)).first()
        assertTrue(status.success)
        assertEquals(1, status.rowCount)
        assertEquals(2, status.headers.size)

        val context = SpreadsheetLookupService.buildKnowledgeContextForAi(
            urls = listOf(multilineCsv),
            messageText = "Qual o link do zoom?",
            senderName = "Maria"
        )
        assertTrue(context.contains("Quinta-feira 19:30"))
        assertTrue(context.contains("Sábado 19:00"))
    }

    @Test
    fun defaultSystemPrompt_forbidsCallingPeopleCliente() {
        val prompt = AiAssistantSettings.DEFAULT_SYSTEM_PROMPT.lowercase()
        assertTrue(prompt.contains("nunca chame a pessoa de \"cliente\""))
        assertTrue(prompt.contains("nome real"))
        assertFalse(prompt.contains("prezado cliente"))
    }
}
