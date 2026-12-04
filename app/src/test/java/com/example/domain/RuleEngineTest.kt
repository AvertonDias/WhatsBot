package com.example.domain

import com.example.domain.engine.RuleEngine
import com.example.domain.model.AutomationRule
import com.example.domain.model.IncomingMessage
import com.example.domain.model.MatchType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {

    private val ruleEngine = RuleEngine()

    @Test
    fun `test CONTAINS match with text normalization`() {
        val rule = AutomationRule(
            id = 1L,
            name = "Saudação",
            priority = 10,
            matchType = MatchType.CONTAINS,
            patterns = listOf("oi", "ola", "bom dia"),
            responseText = "Olá! Como posso ajudar?"
        )

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Carlos",
            conversationId = "Carlos",
            text = "Olá, tudo bem?",
            timestamp = System.currentTimeMillis()
        )

        val result = ruleEngine.findMatchingRule(message, listOf(rule))
        assertTrue(result.matched)
        assertNotNull(result.rule)
        assertEquals("Saudação", result.rule?.name)
    }

    @Test
    fun `test EXACT match type`() {
        val rule = AutomationRule(
            id = 1L,
            name = "Menu",
            priority = 50,
            matchType = MatchType.EXACT,
            patterns = listOf("menu", "opcoes"),
            responseText = "1 - Suporte\n2 - Vendas"
        )

        val matchingMessage = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Ana",
            conversationId = "Ana",
            text = "Menu",
            timestamp = System.currentTimeMillis()
        )

        val nonMatchingMessage = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "Ana",
            conversationId = "Ana",
            text = "Quero ver o menu",
            timestamp = System.currentTimeMillis()
        )

        assertTrue(ruleEngine.findMatchingRule(matchingMessage, listOf(rule)).matched)
        assertFalse(ruleEngine.findMatchingRule(nonMatchingMessage, listOf(rule)).matched)
    }

    @Test
    fun `test priority ordering where higher priority wins`() {
        val lowPriorityRule = AutomationRule(
            id = 1L,
            name = "Geral",
            priority = 10,
            matchType = MatchType.CONTAINS,
            patterns = listOf("ajuda"),
            responseText = "Resposta geral"
        )

        val highPriorityRule = AutomationRule(
            id = 2L,
            name = "Suporte Urgente",
            priority = 90,
            matchType = MatchType.CONTAINS,
            patterns = listOf("ajuda"),
            responseText = "Resposta urgente"
        )

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Marcos",
            conversationId = "Marcos",
            text = "Preciso de ajuda urgente",
            timestamp = System.currentTimeMillis()
        )

        val result = ruleEngine.findMatchingRule(message, listOf(lowPriorityRule, highPriorityRule))
        assertTrue(result.matched)
        assertEquals("Suporte Urgente", result.rule?.name)
    }

    @Test
    fun `test group restriction skips rule when message is from group`() {
        val privateOnlyRule = AutomationRule(
            id = 1L,
            name = "Apenas Privado",
            priority = 50,
            matchType = MatchType.CONTAINS,
            patterns = listOf("preco"),
            responseText = "R$ 99,00",
            applyToPrivate = true,
            applyToGroups = false
        )

        val groupMessage = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Lucas",
            conversationId = "Grupo de Vendas",
            text = "Qual o preco?",
            timestamp = System.currentTimeMillis(),
            isGroup = true
        )

        val result = ruleEngine.findMatchingRule(groupMessage, listOf(privateOnlyRule))
        assertFalse(result.matched)
        assertNull(result.rule)
    }

    @Test
    fun `test regex pattern matching`() {
        val regexRule = AutomationRule(
            id = 1L,
            name = "Código Pedido",
            priority = 50,
            matchType = MatchType.REGEX,
            patterns = listOf("#[0-9]{4,6}"),
            responseText = "Consultando seu pedido..."
        )

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Renata",
            conversationId = "Renata",
            text = "O status do pedido #12345 por favor",
            timestamp = System.currentTimeMillis()
        )

        val result = ruleEngine.findMatchingRule(message, listOf(regexRule))
        assertTrue(result.matched)
    }

    @Test
    fun `test ALL match type responds to any message`() {
        val allRule = AutomationRule(
            id = 1L,
            name = "Catch All",
            priority = 1,
            matchType = MatchType.ALL,
            patterns = emptyList(),
            responseText = "Recebemos sua mensagem!"
        )

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Roberto",
            conversationId = "Roberto",
            text = "Qualquer coisa aleatória aqui",
            timestamp = System.currentTimeMillis()
        )

        val result = ruleEngine.findMatchingRule(message, listOf(allRule))
        assertTrue(result.matched)
        assertEquals("Catch All", result.rule?.name)
    }

    @Test
    fun `test SIMILARITY match type with typo`() {
        val similarityRule = AutomationRule(
            id = 1L,
            name = "Cardápio",
            priority = 50,
            matchType = MatchType.SIMILARITY,
            patterns = listOf("cardapio"),
            responseText = "Segue o cardápio..."
        )

        // Typing "cardapil" or "cardapo" with 1 typo
        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Cliente",
            conversationId = "Cliente",
            text = "cardapo",
            timestamp = System.currentTimeMillis()
        )

        val result = ruleEngine.findMatchingRule(message, listOf(similarityRule))
        assertTrue(result.matched)
    }

    @Test
    fun `test PATTERN_MATCH wildcard matching`() {
        val wildcardRule = AutomationRule(
            id = 1L,
            name = "Cupom",
            priority = 50,
            matchType = MatchType.PATTERN_MATCH,
            patterns = listOf("cupom-*"),
            responseText = "Cupom aplicado!"
        )

        val message = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Cliente",
            conversationId = "Cliente",
            text = "cupom-natal2026",
            timestamp = System.currentTimeMillis()
        )

        val result = ruleEngine.findMatchingRule(message, listOf(wildcardRule))
        assertTrue(result.matched)
    }

    @Test
    fun `test CONTAINS_WORD matches whole word only`() {
        val wordRule = AutomationRule(
            id = 1L,
            name = "Palavra Chave",
            priority = 50,
            matchType = MatchType.CONTAINS_WORD,
            patterns = listOf("sol"),
            responseText = "Dia ensolarado!"
        )

        val matchMessage = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Ana",
            conversationId = "Ana",
            text = "Hoje tem sol lá fora",
            timestamp = System.currentTimeMillis()
        )

        val nonMatchMessage = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "Ana",
            conversationId = "Ana",
            text = "Estou com sono e solidão", // contains "sol" inside "solidão"
            timestamp = System.currentTimeMillis()
        )

        assertTrue(ruleEngine.findMatchingRule(matchMessage, listOf(wordRule)).matched)
        assertFalse(ruleEngine.findMatchingRule(nonMatchMessage, listOf(wordRule)).matched)
    }

    @Test
    fun `test NOT_MATCH matches when term is absent`() {
        val notMatchRule = AutomationRule(
            id = 1L,
            name = "Não Cancelar",
            priority = 50,
            matchType = MatchType.NOT_MATCH,
            patterns = listOf("cancelar", "sair"),
            responseText = "Continuando atendimento normal"
        )

        val matchMessage = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Bia",
            conversationId = "Bia",
            text = "Quero tirar uma dúvida de cobrança",
            timestamp = System.currentTimeMillis()
        )

        val cancelMessage = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "Bia",
            conversationId = "Bia",
            text = "Quero cancelar meu plano",
            timestamp = System.currentTimeMillis()
        )

        assertTrue(ruleEngine.findMatchingRule(matchMessage, listOf(notMatchRule)).matched)
        assertFalse(ruleEngine.findMatchingRule(cancelMessage, listOf(notMatchRule)).matched)
    }

    @Test
    fun `test recipient target filtering for individuals groups and both`() {
        val individualRule = AutomationRule(
            id = 1L,
            name = "Só Indivíduo",
            priority = 50,
            matchType = MatchType.CONTAINS,
            patterns = listOf("teste"),
            responseText = "Oi indivíduo",
            recipientTarget = "INDIVIDUALS"
        )

        val groupMessage = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Carlos",
            conversationId = "Grupo Família",
            text = "teste",
            timestamp = System.currentTimeMillis(),
            isGroup = true
        )

        val privateMessage = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "Carlos",
            conversationId = "Carlos",
            text = "teste",
            timestamp = System.currentTimeMillis(),
            isGroup = false
        )

        assertFalse(ruleEngine.findMatchingRule(groupMessage, listOf(individualRule)).matched)
        assertTrue(ruleEngine.findMatchingRule(privateMessage, listOf(individualRule)).matched)
    }

    @Test
    fun `test specific contacts whitelist and ignored contacts blacklist`() {
        val whitelistRule = AutomationRule(
            id = 1L,
            name = "Clientes VIP",
            priority = 50,
            matchType = MatchType.CONTAINS,
            patterns = listOf("ola"),
            responseText = "Atendimento VIP",
            recipientTarget = "BOTH",
            specificContactsType = "CONTAINS",
            specificContacts = "VIP, Dra. Julia, Suporte",
            ignoredContactsType = "CONTAINS",
            ignoredContacts = "Spam, Bot"
        )

        val vipMessage = IncomingMessage(
            id = "1",
            packageName = "com.whatsapp",
            senderName = "Dra. Julia Santos",
            conversationId = "Dra. Julia Santos",
            text = "Olá, preciso de informações",
            timestamp = System.currentTimeMillis()
        )

        val normalMessage = IncomingMessage(
            id = "2",
            packageName = "com.whatsapp",
            senderName = "Marcos Silva",
            conversationId = "Marcos Silva",
            text = "Olá, preciso de informações",
            timestamp = System.currentTimeMillis()
        )

        val spamVipMessage = IncomingMessage(
            id = "3",
            packageName = "com.whatsapp",
            senderName = "Dra. Julia (Spam)",
            conversationId = "Dra. Julia (Spam)",
            text = "Olá, preciso de informações",
            timestamp = System.currentTimeMillis()
        )

        assertTrue(ruleEngine.findMatchingRule(vipMessage, listOf(whitelistRule)).matched)
        assertFalse(ruleEngine.findMatchingRule(normalMessage, listOf(whitelistRule)).matched)
        assertFalse(ruleEngine.findMatchingRule(spamVipMessage, listOf(whitelistRule)).matched)
    }
}

