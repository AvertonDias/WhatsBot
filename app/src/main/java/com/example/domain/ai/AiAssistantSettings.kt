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
    val knowledgeSpreadsheetUrls: List<String> = emptyList()
) {
    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "Você é o assistente virtual do WhatsBot no WhatsApp. Ajude quem enviou a mensagem com educação, clareza e objetividade em português do Brasil. NUNCA chame a pessoa de \"cliente\" — sempre dirija-se a ela pelo nome real dela (quando disponível). Quando houver regras, planilhas de respostas principais ou informações configuradas no bot relacionadas à dúvida, use-as para responder corretamente. Se não tiver certeza sobre algum dado específico, informe com transparência e ofereça ajuda."
    }
}
