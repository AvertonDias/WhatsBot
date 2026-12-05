package com.example.domain.spreadsheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpreadsheetNameExtractionTest {

    @Test
    fun `extrai nome UTF-8 de Content-Disposition do Google Sheets removendo sufixo Pagina1`() {
        val header = """attachment; filename="PIN de todos do NW - Pagina1.csv"; filename*=UTF-8''PIN%20de%20todos%20do%20NW%20-%20P%C3%A1gina1.csv"""
        val name = SpreadsheetLookupService.parseSpreadsheetNameFromContentDisposition(header)
        assertEquals("PIN de todos do NW", name)
    }

    @Test
    fun `preserva nome de aba personalizada no Content-Disposition`() {
        val header = """attachment; filename="Regras - Atendimento Geral.csv""""
        val name = SpreadsheetLookupService.parseSpreadsheetNameFromContentDisposition(header)
        assertEquals("Regras - Atendimento Geral", name)
    }

    @Test
    fun `ignora nome generico de arquivo export`() {
        val header = """attachment; filename="export.csv""""
        assertNull(SpreadsheetLookupService.parseSpreadsheetNameFromContentDisposition(header))
    }

    @Test
    fun `extrai titulo da pagina HTML do Google Sheets`() {
        val htmlPt = "<html><head><title>Regras Principais - Planilhas Google</title></head></html>"
        val htmlEn = "<html><head><title>PIN de todos do NW - Google Sheets</title></head></html>"
        val genericHtml = "<html><head><title>Google Sheets</title></head></html>"

        assertEquals("Regras Principais", SpreadsheetLookupService.parseTitleFromHtml(htmlPt))
        assertEquals("PIN de todos do NW", SpreadsheetLookupService.parseTitleFromHtml(htmlEn))
        assertNull(SpreadsheetLookupService.parseTitleFromHtml(genericHtml))
    }

    @Test
    fun `extrai nome do arquivo em URL direta de CSV`() {
        val csvUrl = "https://exemplo.com/dados/Respostas%20Principais.csv?v=1"
        val googleExportUrl = "https://docs.google.com/spreadsheets/d/abc123/export?format=csv"

        assertEquals("Respostas Principais", SpreadsheetLookupService.extractFilenameFromUrl(csvUrl))
        assertNull(SpreadsheetLookupService.extractFilenameFromUrl(googleExportUrl))
    }
}
