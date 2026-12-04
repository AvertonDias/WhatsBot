package com.example.domain.model

data class InactivitySettings(
    val enabled: Boolean = true,
    val checkTimeMinutes: Int = 2,
    val checkMessage: String = "Você ainda está aí? 🤔\n\nSe quiser continuar, é só responder. Ou envie *cancelar* para encerrar.",
    val closeTimeMinutes: Int = 3,
    val closeMessage: String = "Atendimento cancelado por inatividade. Quando precisar de algo, é só chamar! 👋"
) {
    val totalCloseMinutes: Int
        get() = checkTimeMinutes + closeTimeMinutes

    companion object {
        const val DEFAULT_CHECK_MESSAGE = "Você ainda está aí? 🤔\n\nSe quiser continuar, é só responder. Ou envie *cancelar* para encerrar."
        const val DEFAULT_CLOSE_MESSAGE = "Atendimento cancelado por inatividade. Quando precisar de algo, é só chamar! 👋"
    }
}
