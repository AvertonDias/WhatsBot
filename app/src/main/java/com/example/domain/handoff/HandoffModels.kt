package com.example.domain.handoff

enum class HandoffReason(val label: String) {
    PEDIDO_EXPLICITO("Pedido explícito"),
    SEM_RESPOSTA("Bot não soube responder");

    companion object {
        fun fromString(raw: String?): HandoffReason {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SEM_RESPOSTA
        }
    }
}

data class HandoffSession(
    val contactIdentifier: String,
    val displayName: String,
    val conversationKey: String,
    val startedAtMs: Long,
    val lastMessageAtMs: Long,
    val reason: HandoffReason,
    val lastMessageSnippet: String
)
