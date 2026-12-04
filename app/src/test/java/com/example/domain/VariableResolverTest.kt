package com.example.domain

import com.example.domain.model.IncomingMessage
import com.example.utils.VariableResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class VariableResolverTest {

    @Test
    fun `test resolve nome variable`() {
        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Mariana Silva",
            conversationId = "Mariana Silva",
            text = "Oi",
            timestamp = System.currentTimeMillis()
        )

        val template = "Olá {nome}, tudo bem?"
        val resolved = VariableResolver.resolve(template, message)

        assertEquals("Olá Mariana Silva, tudo bem?", resolved)
    }

    @Test
    fun `test resolve date and time variables`() {
        val calendar = Calendar.getInstance()
        calendar.set(2025, Calendar.MAY, 10, 14, 30, 0)
        val testTimestamp = calendar.timeInMillis

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Lucas",
            conversationId = "Lucas",
            text = "Horário?",
            timestamp = testTimestamp
        )

        val template = "Recebido às {hora} em {data}"
        val resolved = VariableResolver.resolve(template, message, nowTimestamp = testTimestamp)

        assertTrue(resolved.contains("14:30"))
        assertTrue(resolved.contains("10/05/2025"))
    }

    @Test
    fun `test resolve sender name variations`() {
        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Carlos Eduardo Santos",
            conversationId = "Carlos",
            text = "Oi",
            timestamp = System.currentTimeMillis()
        )

        val template = "Olá #SenderFirstName #SenderLastName! Completo: #SenderName"
        val resolved = VariableResolver.resolve(template, message)

        assertEquals("Olá Carlos Eduardo Santos! Completo: Carlos Eduardo Santos", resolved)
    }

    @Test
    fun `test resolve time and calendar tags`() {
        val calendar = Calendar.getInstance()
        // Month is 0-indexed in Calendar: 8 = September, 18th day, year 2026, 14:45
        calendar.set(2026, Calendar.SEPTEMBER, 18, 14, 45, 0)
        val testTimestamp = calendar.timeInMillis

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Ana",
            conversationId = "Ana",
            text = "Status?",
            timestamp = testTimestamp
        )

        val template = "#Date #Time_24H #Hour_24:#MINUTE #AM_PM #YEAR #MONTH_NUMBER"
        val resolved = VariableResolver.resolve(template, message, nowTimestamp = testTimestamp)

        assertTrue(resolved.contains("18/09/2026"))
        assertTrue(resolved.contains("14:45"))
        assertTrue(resolved.contains("14:45"))
        assertTrue(resolved.contains("PM"))
        assertTrue(resolved.contains("2026"))
        assertTrue(resolved.contains("9"))
    }

    @Test
    fun `test resolve day of week variations`() {
        val calendar = Calendar.getInstance()
        calendar.set(2026, Calendar.SEPTEMBER, 18, 12, 0, 0) // Friday
        val testTimestamp = calendar.timeInMillis

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Ana",
            conversationId = "Ana",
            text = "Dia?",
            timestamp = testTimestamp
        )

        val upper = VariableResolver.resolve("Hoje é #DAY_OF_WEEK", message, nowTimestamp = testTimestamp)
        val lower = VariableResolver.resolve("Hoje é #day_of_week", message, nowTimestamp = testTimestamp)

        assertTrue(upper.contains("SEXTA-FEIRA"))
        assertTrue(lower.contains("sexta-feira"))
    }

    @Test
    fun `test resolve portuguese variable tags`() {
        val calendar = Calendar.getInstance()
        calendar.set(2026, Calendar.SEPTEMBER, 18, 14, 30, 0)
        val testTimestamp = calendar.timeInMillis

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Maria Clara Silva",
            senderPhone = "+5511999998888",
            conversationId = "Maria Clara Silva",
            text = "Quanto custa o serviço?",
            timestamp = testTimestamp
        )

        val template = "Olá #Primeiro_Nome (#Sobrenome)! Seu telefone é {telefone}. Você disse: '#Mensagem'. Data: #Data (#Dia_Semana), Hora: #Hora (#Minuto min)."
        val resolved = VariableResolver.resolve(template, message, nowTimestamp = testTimestamp)

        assertTrue(resolved.contains("Olá Maria"))
        assertTrue(resolved.contains("(Clara Silva)"))
        assertTrue(resolved.contains("Seu telefone é +5511999998888"))
        assertTrue(resolved.contains("Você disse: 'Quanto custa o serviço?'"))
        assertTrue(resolved.contains("Data: 18/09/2026"))
        assertTrue(resolved.contains("Hora: 14:30"))
        assertTrue(resolved.contains("30 min"))
    }

    @Test
    fun `test resolve spreadsheet multi-results and user template without corruption`() {
        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Averton",
            senderPhone = "+5511999990000",
            conversationId = "Averton",
            text = "meu pin",
            timestamp = System.currentTimeMillis()
        )

        val lookupResult = com.example.domain.spreadsheet.SpreadsheetLookupResult(
            found = true,
            firstName = "Averton",
            lastName = "Dias",
            fullName = "Averton Dias",
            pin = "6047-6044",
            congregacaoId = "690-273-770",
            pinCongregacao = "8782-5641",
            resultValue = "Averton, 6047-6044",
            multipleResults = listOf("Averton", "6047-6044"),
            columnValues = mapOf("A" to "Dias", "B" to "Averton", "C" to "6047-6044"),
            matchedRow = mapOf("Sobrenome" to "Dias", "Primeiro nome" to "Averton", "PIN" to "6047-6044", "" to "6047-6044")
        )

        val template = """
            Olá #Primeiro_Nome!

            ID da congregação:
            #Congregacao_ID

            PIN da congregação:
            #PIN_Congregacao

            Primeiro nome: #Resultado_1
            PIN:  #Resultado_2
        """.trimIndent()

        val resolved = VariableResolver.resolve(template, message, spreadsheetResult = lookupResult)

        // Verify #Primeiro_Nome is not corrupted by PIN prefix
        assertTrue(resolved.contains("Olá Averton!"))
        assertTrue(!resolved.contains("6047-6044Primeiro_Nome"))

        // Verify #Resultado_1 is not corrupted to 6047-6044_1
        assertTrue(resolved.contains("Primeiro nome: Averton"))
        assertTrue(!resolved.contains("6047-6044_1"))

        // Verify #Resultado_2 is resolved
        assertTrue(resolved.contains("PIN:  6047-6044"))
        assertTrue(!resolved.contains("6047-6044_2"))

        // Verify congregation variables
        assertTrue(resolved.contains("690-273-770"))
        assertTrue(resolved.contains("8782-5641"))
    }
}
