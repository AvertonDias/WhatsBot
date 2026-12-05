package com.example.domain.ai

enum class AiTone(val label: String, val instruction: String) {
    FRIENDLY("Amigável", "Use um tom acolhedor, simpático, natural e cordial, como um atendimento humano prestativo."),
    PROFESSIONAL("Profissional", "Use um tom profissional, claro, objetivo e educado."),
    DIRECT("Direto", "Seja conciso e vá direto ao ponto, em frases curtas fáceis de ler no WhatsApp."),
    FORMAL("Formal", "Use linguagem formal, respeitosa e bem estruturada.")
}

data class AiAssistantSettings(
    val aiTriggersEnabled: Boolean = true,
    val enhanceTextRulesWithAi: Boolean = false,
    val autoReplyOnNoMatch: Boolean = false,
    val includeRulesContext: Boolean = true,
    val replyInGroups: Boolean = false,
    val tone: AiTone = AiTone.FRIENDLY,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val addAiSignature: Boolean = false,
    val knowledgeSpreadsheetUrls: List<String> = emptyList(),
    // Identidade personalizável (usada por variáveis na saudação e na transferência)
    val assistantName: String = DEFAULT_ASSISTANT_NAME,
    val ownerName: String = DEFAULT_OWNER_NAME,
    // Parte 2a — Saudação no primeiro contato
    val greetingEnabled: Boolean = true,
    val greetingTemplate: String = DEFAULT_GREETING_TEMPLATE,
    val greetOnlyOnFirstContact: Boolean = true,
    val greetingInactivityHours: Int = 24,
    // Parte 1 — Transferência para atendimento humano
    val handoffEnabled: Boolean = true,
    val handoffMessage: String = DEFAULT_HANDOFF_MESSAGE,
    val handoffHumanKeywords: List<String> = DEFAULT_HANDOFF_KEYWORDS,
    val handoffAutoResumeHours: Int = 24,
    val handoffNotifyOnTransfer: Boolean = true
) {
    companion object {
        const val DEFAULT_ASSISTANT_NAME = "Alice"
        const val DEFAULT_OWNER_NAME = "Ton"

        const val DEFAULT_SYSTEM_PROMPT =
            "Você é o assistente virtual do WhatsBot no WhatsApp. Ajude quem enviou a mensagem com educação, clareza e objetividade em português do Brasil. NUNCA chame a pessoa de \"cliente\" — sempre dirija-se a ela pelo nome real dela (quando disponível). Quando houver regras, planilhas de respostas principais ou informações configuradas no bot relacionadas à dúvida, use-as para responder corretamente. Se não tiver certeza sobre algum dado específico, informe com transparência e ofereça ajuda."

        const val DEFAULT_GREETING_TEMPLATE =
            "Olá, #Primeiro_Nome! Sou a #Nome_Assistente, assistente virtual do #Nome_Responsavel 🤖 Que bom ter você por aqui! Posso ajudar com o link da reunião, o PIN da congregação, os aplicativos e outras informações. Me conta: o que você precisa?"

        const val DEFAULT_HANDOFF_MESSAGE =
            "Vou passar a sua conversa para o #Nome_Responsavel, ele já vai te atender por aqui. 👍"

        val DEFAULT_HANDOFF_KEYWORDS = listOf(
            "falar com o ton",
            "quero falar com uma pessoa",
            "falar com uma pessoa",
            "falar com humano",
            "falar com atendente",
            "chama o ton",
            "cadê o ton",
            "preciso falar com alguém",
            "atendimento humano",
            "fala comigo"
        )
    }
}
