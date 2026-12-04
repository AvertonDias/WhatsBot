package com.example.domain.flow

import com.example.domain.model.IncomingMessage
import com.example.domain.spreadsheet.MemberRecord
import com.example.domain.spreadsheet.SpreadsheetLookupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CodeFlowTest {

    private lateinit var codeFlowManager: CodeFlowManager
    private val testCsv = """
        Congregação ID,ABC123,,
        PIN da congregação,789456,,
        Todos os grupos - Todos,,,
        Sobrenome,Primeiro nome,PIN,Telefone
        Silva,João,1234,5535999999999
        Santos,Maria,5678,5535988888888
        Oliveira,João,9012,5535977777777
    """.trimIndent()

    @Before
    fun setUp() {
        codeFlowManager = CodeFlowManager()
    }

    @Test
    fun testParseMembers() {
        val members = SpreadsheetLookupService.parseMembersFromCsv(testCsv)
        assertEquals(3, members.size)

        val member1 = members[0]
        assertEquals("João", member1.firstName)
        assertEquals("Silva", member1.lastName)
        assertEquals("1234", member1.pin)
        assertEquals("5535999999999", member1.phone)
        assertEquals("ABC123", member1.congregacaoId)
        assertEquals("789456", member1.pinCongregacao)
    }

    @Test
    fun testFindMemberByPhone() {
        val members = SpreadsheetLookupService.parseMembersFromCsv(testCsv)

        // Matching with 55
        val foundWith55 = SpreadsheetLookupService.findMemberByPhone(members, "5535999999999")
        assertNotNull(foundWith55)
        assertEquals("João", foundWith55?.firstName)

        // Matching without 55
        val foundWithout55 = SpreadsheetLookupService.findMemberByPhone(members, "35999999999")
        assertNotNull(foundWithout55)
        assertEquals("Silva", foundWithout55?.lastName)
    }

    @Test
    fun testEntrarNwTriggersRecognition() {
        assertTrue(codeFlowManager.isInitialCodeCommand("meu pin"))
        assertTrue(codeFlowManager.isInitialCodeCommand("Congregation pin"))
        assertTrue(codeFlowManager.isInitialCodeCommand("congregation id"))
        assertTrue(codeFlowManager.isInitialCodeCommand("id da congregação"))
        assertTrue(codeFlowManager.isInitialCodeCommand("id congregação"))
        assertTrue(codeFlowManager.isInitialCodeCommand("pin da congregação"))
        assertTrue(codeFlowManager.isInitialCodeCommand("pin congregação"))
        assertTrue(codeFlowManager.isInitialCodeCommand("codigo"))
    }

    @Test
    fun testUnregisteredPhoneNumberSecurityRejection() = runBlocking {
        val unregisteredContact = "5511999990000"
        val msg = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Estranho",
            senderPhone = unregisteredContact,
            conversationId = unregisteredContact,
            text = "meu pin",
            timestamp = System.currentTimeMillis()
        )
        val reply = codeFlowManager.handleMessage(msg, unregisteredContact, testCsv)
        assertNotNull(reply)
        assertTrue(reply!!.text.contains("Não encontrei seu número de telefone no cadastro"))
        assertNull(codeFlowManager.getSession(unregisteredContact))
    }

    @Test
    fun testOption1SelfCodeWithoutLastName() = runBlocking {
        val contact = "5535999999999"

        // 1. Initial trigger command ("meu pin")
        val msg1 = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "meu pin",
            timestamp = System.currentTimeMillis()
        )
        val reply1 = codeFlowManager.handleMessage(msg1, contact, testCsv)
        assertNotNull(reply1)
        assertTrue(reply1!!.text.contains("Olá, João! 👋"))
        assertTrue(reply1.text.contains("1 - Para mim"))
        assertTrue(reply1.text.contains("2 - Para outra pessoa"))
        assertTrue(reply1.text.contains("0 - Voltar"))
        assertTrue(reply1.text.contains("9 - Cancelar"))
        assertFalse(reply1.text.contains("Silva")) // No last name in greeting

        // 2. Select option 1 (Para mim)
        val msg2 = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "1",
            timestamp = System.currentTimeMillis()
        )
        val reply2 = codeFlowManager.handleMessage(msg2, contact, testCsv)
        assertNotNull(reply2)
        assertTrue(reply2!!.text.contains("Em Conecte-se à sua congregação, use as seguintes informações:"))
        assertTrue(reply2.text.contains("ABC123"))
        assertTrue(reply2.text.contains("789456"))
        assertTrue(reply2.text.contains("Primeiro nome: João"))
        assertTrue(reply2.text.contains("PIN: 1234"))
        assertFalse(reply2.text.contains("Silva")) // No last name in final response

        // Session should be cleared after finishing
        assertNull(codeFlowManager.getSession(contact))
    }

    @Test
    fun testOption2OtherPersonSingleResult() = runBlocking {
        val contact = "5535999999999" // João

        // 1. Start flow
        val msg1 = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "pin da congregação",
            timestamp = System.currentTimeMillis()
        )
        codeFlowManager.handleMessage(msg1, contact, testCsv)

        // 2. Select option 2 (Para outra pessoa)
        val msg2 = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "2",
            timestamp = System.currentTimeMillis()
        )
        val reply2 = codeFlowManager.handleMessage(msg2, contact, testCsv)
        assertNotNull(reply2)
        assertTrue(reply2!!.text.contains("Digite o primeiro nome ou sobrenome da pessoa que você procura."))
        assertTrue(reply2.text.contains("0 - Voltar"))
        assertTrue(reply2.text.contains("9 - Cancelar"))

        // 3. Search for "Maria" (Single result)
        val msg3 = IncomingMessage(
            id = "3",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "Maria",
            timestamp = System.currentTimeMillis()
        )
        val reply3 = codeFlowManager.handleMessage(msg3, contact, testCsv)
        assertNotNull(reply3)
        assertTrue(reply3!!.text.contains("Primeiro nome: Maria"))
        assertTrue(reply3.text.contains("PIN: 5678"))
        assertTrue(reply3.text.contains("ABC123"))
        assertFalse(reply3.text.contains("Santos")) // No last name in final response

        assertNull(codeFlowManager.getSession(contact))
    }

    @Test
    fun testOption2OtherPersonMultipleResultsAndChoice() = runBlocking {
        val contact = "5535988888888" // Maria

        // 1. Initial command
        val msg1 = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Maria",
            senderPhone = contact,
            conversationId = contact,
            text = "congregation id",
            timestamp = System.currentTimeMillis()
        )
        val reply1 = codeFlowManager.handleMessage(msg1, contact, testCsv)
        assertNotNull(reply1)
        assertTrue(reply1!!.text.contains("Olá, Maria!"))

        // 2. Select option 2 (Para outra pessoa)
        val msg2 = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "Maria",
            senderPhone = contact,
            conversationId = contact,
            text = "2",
            timestamp = System.currentTimeMillis()
        )
        val reply2 = codeFlowManager.handleMessage(msg2, contact, testCsv)
        assertNotNull(reply2)
        assertTrue(reply2!!.text.contains("Digite o primeiro nome ou sobrenome da pessoa que você procura."))
        assertTrue(reply2.text.contains("0 - Voltar"))
        assertTrue(reply2.text.contains("9 - Cancelar"))

        // 3. Search for "João" (two results: João Silva and João Oliveira)
        val msg3 = IncomingMessage(
            id = "3",
            packageName = "com.whatsapp",
            senderName = "Maria",
            senderPhone = contact,
            conversationId = contact,
            text = "João",
            timestamp = System.currentTimeMillis()
        )
        val reply3 = codeFlowManager.handleMessage(msg3, contact, testCsv)
        assertNotNull(reply3)
        assertTrue(reply3!!.text.contains("Encontrei mais de uma pessoa com esse nome:"))
        assertTrue(reply3.text.contains("1 - João Silva"))
        assertTrue(reply3.text.contains("2 - João Oliveira"))
        assertTrue(reply3.text.contains("0 - Voltar"))
        assertTrue(reply3.text.contains("9 - Cancelar"))

        // 4. Choose option 2 (João Oliveira)
        val msg4 = IncomingMessage(
            id = "4",
            packageName = "com.whatsapp",
            senderName = "Maria",
            senderPhone = contact,
            conversationId = contact,
            text = "2",
            timestamp = System.currentTimeMillis()
        )
        val reply4 = codeFlowManager.handleMessage(msg4, contact, testCsv)
        assertNotNull(reply4)
        assertTrue(reply4!!.text.contains("Primeiro nome: João"))
        assertTrue(reply4.text.contains("PIN: 9012"))
        assertFalse(reply4.text.contains("Oliveira")) // No last name in final response

        assertNull(codeFlowManager.getSession(contact))
    }

    @Test
    fun testNavigationBackFromOtherPersonNameToInitialMenu() = runBlocking {
        val contact = "5535999999999"

        // 1. Start flow
        val msg1 = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "meu pin",
            timestamp = System.currentTimeMillis()
        )
        codeFlowManager.handleMessage(msg1, contact, testCsv)

        // 2. Select option 2 (Para outra pessoa)
        val msg2 = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "2",
            timestamp = System.currentTimeMillis()
        )
        codeFlowManager.handleMessage(msg2, contact, testCsv)

        // 3. User types "0" to go back to initial menu
        val backMsg = IncomingMessage(
            id = "3",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "0",
            timestamp = System.currentTimeMillis()
        )
        val backReply = codeFlowManager.handleMessage(backMsg, contact, testCsv)
        assertNotNull(backReply)
        assertTrue(backReply!!.text.contains("Olá, João! 👋"))
        assertTrue(backReply.text.contains("1 - Para mim"))
        assertTrue(backReply.text.contains("0 - Voltar"))
        assertTrue(backReply.text.contains("9 - Cancelar"))
    }

    @Test
    fun testNavigationCancelWithOption9() = runBlocking {
        val contact = "5535999999999"

        // 1. Start flow
        val msg1 = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "meu pin",
            timestamp = System.currentTimeMillis()
        )
        codeFlowManager.handleMessage(msg1, contact, testCsv)
        assertNotNull(codeFlowManager.getSession(contact))

        // 2. Cancel with "9"
        val cancelMsg = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "9",
            timestamp = System.currentTimeMillis()
        )
        val cancelReply = codeFlowManager.handleMessage(cancelMsg, contact, testCsv)
        assertNotNull(cancelReply)
        assertTrue(cancelReply!!.text.contains("Operação cancelada"))
        assertNull(codeFlowManager.getSession(contact))
    }

    @Test
    fun testCancellationAndRestart() = runBlocking {
        val contact = "5535999999999"

        // 1. Start flow
        val msg1 = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "id da congregação",
            timestamp = System.currentTimeMillis()
        )
        codeFlowManager.handleMessage(msg1, contact, testCsv)
        assertNotNull(codeFlowManager.getSession(contact))

        // 2. Cancel
        val cancelMsg = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "João",
            senderPhone = contact,
            conversationId = contact,
            text = "cancelar",
            timestamp = System.currentTimeMillis()
        )
        val cancelReply = codeFlowManager.handleMessage(cancelMsg, contact, testCsv)
        assertNotNull(cancelReply)
        assertTrue(cancelReply!!.text.contains("Operação cancelada"))
        assertNull(codeFlowManager.getSession(contact))
    }
}
