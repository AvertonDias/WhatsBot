package com.example.domain.flow

import com.example.domain.model.IncomingMessage
import com.example.domain.model.Reply
import com.example.domain.spreadsheet.MemberRecord
import com.example.domain.spreadsheet.SpreadsheetLookupService
import com.example.utils.TextNormalizer
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class CodeFlowManager(
    private val sessionTimeoutMs: Long = 15 * 60 * 1000L // 15 minutes timeout
) {
    private val sessions = ConcurrentHashMap<String, CodeFlowSession>()

    fun getSession(contactIdentifier: String): CodeFlowSession? {
        val session = sessions[contactIdentifier] ?: return null
        val now = System.currentTimeMillis()
        if (now - session.timestamp > sessionTimeoutMs) {
            sessions.remove(contactIdentifier)
            return null
        }
        return session
    }

    fun startSession(contactIdentifier: String, requesterMember: MemberRecord, customTemplate: String = "") {
        sessions[contactIdentifier] = CodeFlowSession(
            contactIdentifier = contactIdentifier,
            state = FlowState.WaitingDestination(requesterMember),
            customTemplate = customTemplate,
            timestamp = System.currentTimeMillis()
        )
    }

    fun setState(contactIdentifier: String, newState: FlowState, customTemplate: String = "") {
        val existingSession = sessions[contactIdentifier]
        val templateToKeep = if (customTemplate.isNotBlank()) customTemplate else existingSession?.customTemplate ?: ""
        sessions[contactIdentifier] = CodeFlowSession(
            contactIdentifier = contactIdentifier,
            state = newState,
            customTemplate = templateToKeep,
            timestamp = System.currentTimeMillis()
        )
    }

    fun clearSession(contactIdentifier: String) {
        sessions.remove(contactIdentifier)
    }

    fun clearAll() {
        sessions.clear()
    }

    /**
     * Checks if the user triggered the initial "codigo" or "Entrar NW" triggers like "meu pin", "congregation id", etc.
     */
    fun isInitialCodeCommand(text: String): Boolean {
        val cleaned = TextNormalizer.normalize(text).trim().lowercase()
        val exactOrContainsTriggers = listOf(
            "codigo",
            "meu codigo",
            "pegar codigo",
            "solicitar codigo",
            "codigos",
            "pin",
            "meu pin",
            "congregation pin",
            "congregation id",
            "id da congregacao",
            "id congregacao",
            "pin da congregacao",
            "pin congregacao",
            "entrar nw"
        )
        return exactOrContainsTriggers.any { trigger ->
            cleaned == trigger || cleaned.contains(trigger)
        }
    }

    /**
     * Checks for universal exit/cancel commands.
     */
    fun isCancelCommand(text: String): Boolean {
        val cleaned = TextNormalizer.normalize(text).trim().lowercase()
        return cleaned in listOf("cancelar", "sair", "parar", "fim", "finalizar", "cancela", "cancel", "9")
    }

    /**
     * Checks for return to previous menu command.
     */
    fun isBackCommand(text: String): Boolean {
        val cleaned = TextNormalizer.normalize(text).trim().lowercase()
        return cleaned in listOf("0", "zero", "voltar", "retornar", "anterior", "menu anterior")
    }

    /**
     * Checks for universal reset/menu command.
     */
    fun isMenuRestartCommand(text: String): Boolean {
        val cleaned = TextNormalizer.normalize(text).trim().lowercase()
        return cleaned in listOf("menu", "inicio", "voltar ao menu", "recomecar", "reiniciar")
    }

    /**
     * Builds the initial menu greeting for an identified member.
     */
    fun buildInitialMenuText(firstName: String): String {
        return """
            |Olá, $firstName! 👋
            |
            |Essa é uma mensagem automática 🤖
            |
            |Você quer o código para:
            |
            |1 - Para mim
            |2 - Para outra pessoa
            |
            |0 - Voltar (retornar ao menu anterior)
            |9 - Cancelar (encerrar o fluxo)
        """.trimMargin()
    }

    /**
     * Builds the second question prompt asking for the other person's name.
     */
    fun buildAskOtherPersonNameText(): String {
        return """
            |Digite o primeiro nome ou sobrenome da pessoa que você procura.
            |
            |0 - Voltar (retornar ao menu anterior)
            |9 - Cancelar (encerrar o fluxo)
        """.trimMargin()
    }

    companion object {
        const val FOLLOW_UP_HELP_MESSAGE = "Se precisar de ajuda é só falar 👍🏼🤓"
    }

    /**
     * Formats the final code response for a given member.
     * IMPORTANT: Never show the last name (Sobrenome) in the final response unless requested in template.
     */
    fun formatMemberCodeResponse(member: MemberRecord, isSelf: Boolean = true, customTemplate: String = ""): String {
        if (customTemplate.isNotBlank() && !customTemplate.equals("Fluxo interativo de consulta de código", ignoreCase = true)) {
            var result = customTemplate
            result = result.replace("#Primeiro_Nome", member.firstName, ignoreCase = true)
                .replace("#PrimeiroNome", member.firstName, ignoreCase = true)
                .replace("{firstName}", member.firstName, ignoreCase = true)
                .replace("#Sobrenome", member.lastName, ignoreCase = true)
                .replace("{lastName}", member.lastName, ignoreCase = true)
                .replace("#Congregacao_ID", member.congregacaoId, ignoreCase = true)
                .replace("#CongregacaoID", member.congregacaoId, ignoreCase = true)
                .replace("{congregacaoId}", member.congregacaoId, ignoreCase = true)
                .replace("#PIN_Congregacao", member.pinCongregacao, ignoreCase = true)
                .replace("#PINCongregacao", member.pinCongregacao, ignoreCase = true)
                .replace("{pinCongregacao}", member.pinCongregacao, ignoreCase = true)
                .replace("#PIN", member.pin, ignoreCase = true)
                .replace("{pin}", member.pin, ignoreCase = true)
                .replace("#Telefone", member.phone, ignoreCase = true)
                .replace("{phone}", member.phone, ignoreCase = true)
            return result
        }

        return """
            |Em Conecte-se à sua congregação, use as seguintes informações:
            |
            |NOTA: Nessa tela, na parte inferior toque em Selecionar o idioma (Select Language) e escolha Portuguese (Brazil)
            |
            |Selecione América do Sul
            |
            |ID da congregação:
            |
            |${member.congregacaoId}
            |
            |PIN da congregação:
            |
            |${member.pinCongregacao}
            |
            |Primeiro nome: ${member.firstName}
            |PIN: ${member.pin}
        """.trimMargin()
    }

    /**
     * Starts the code flow for a requester if found by phone in column D.
     */
    suspend fun startFlowForRequester(
        message: IncomingMessage,
        contactIdentifier: String,
        spreadsheetUrl: String,
        customTemplate: String = "",
        delayMin: Int = 2,
        delayMax: Int = 4
    ): Reply {
        val allMembers = SpreadsheetLookupService.parseAllMembers(spreadsheetUrl)

        // 1. Identify sender by phone number (column D) if digits are present
        val senderPhone = message.senderPhone
            ?: if (contactIdentifier.filter { it.isDigit() }.length >= 8) contactIdentifier else null

        var identifiedMember: MemberRecord? = null
        if (!senderPhone.isNullOrBlank()) {
            identifiedMember = SpreadsheetLookupService.findMemberByPhone(allMembers, senderPhone)
        }

        // 2. Fallback: Identify sender by contact name when WhatsApp notification displays the saved agenda name
        if (identifiedMember == null) {
            val candidateName = (message.senderName ?: contactIdentifier).trim()
            if (candidateName.isNotBlank() && candidateName.filter { it.isDigit() }.length < 8) {
                val candidateNorm = TextNormalizer.normalize(candidateName)

                // Busca por correspondência exata de Nome Completo ou Primeiro Nome + Sobrenome
                val exactMatches = allMembers.filter { member ->
                    val full1 = TextNormalizer.normalize("${member.firstName} ${member.lastName}").trim()
                    val full2 = TextNormalizer.normalize("${member.lastName} ${member.firstName}").trim()
                    val full3 = TextNormalizer.normalize(member.fullName).trim()
                    candidateNorm.equals(full1, ignoreCase = true) ||
                    candidateNorm.equals(full2, ignoreCase = true) ||
                    candidateNorm.equals(full3, ignoreCase = true)
                }

                if (exactMatches.isNotEmpty()) {
                    identifiedMember = exactMatches.firstOrNull { it.phone.isNotBlank() && it.phone != "-" }
                        ?: exactMatches.firstOrNull()
                } else {
                    val searchMatches = SpreadsheetLookupService.searchMembersByName(allMembers, candidateName)
                    val validPhoneMatches = searchMatches.filter { it.phone.isNotBlank() && it.phone != "-" }
                    if (validPhoneMatches.size == 1) {
                        identifiedMember = validPhoneMatches.first()
                    } else if (searchMatches.size == 1) {
                        identifiedMember = searchMatches.first()
                    }
                }
            }
        }

        // Security check: Member must be found and have a registered phone number in column D
        if (identifiedMember == null || identifiedMember.phone.isBlank() || identifiedMember.phone == "-") {
            val randomDelay = calculateDelay(delayMin, delayMax)
            return Reply(
                text = "Olá! Não encontrei seu número de telefone no cadastro.\nPara continuar, entre em contato com o responsável pelo cadastro.",
                delayMs = randomDelay
            )
        }

        // Start flow session
        startSession(contactIdentifier, identifiedMember, customTemplate)

        val replyText = buildInitialMenuText(identifiedMember.firstName)
        val randomDelay = calculateDelay(delayMin, delayMax)
        return Reply(
            text = replyText,
            delayMs = randomDelay
        )
    }

    private fun calculateDelay(delayMin: Int, delayMax: Int): Long {
        val min = if (delayMin <= 0) 2 else delayMin
        val max = if (delayMax < min) min else delayMax
        return Random.nextLong(min * 1000L, (max * 1000L) + 1L)
    }

    /**
     * Handles an incoming message within an active flow or starts one if matched.
     * Returns a Reply if the flow handled the message, or null if it should be processed normally.
     */
    suspend fun handleMessage(
        message: IncomingMessage,
        contactIdentifier: String,
        spreadsheetUrl: String,
        customTemplate: String = "",
        delayMin: Int = 2,
        delayMax: Int = 4
    ): Reply? {
        val input = message.text.trim()
        val lowerInput = TextNormalizer.normalize(input).trim().lowercase()

        val currentSession = getSession(contactIdentifier)
        val activeTemplate = if (customTemplate.isNotBlank()) customTemplate else currentSession?.customTemplate ?: ""

        // 1. Check for cancel command during active session
        if (currentSession != null && isCancelCommand(lowerInput)) {
            clearSession(contactIdentifier)
            return Reply(
                text = "Operação cancelada. Quando quiser começar novamente, basta enviar uma mensagem.",
                delayMs = calculateDelay(delayMin, delayMax)
            )
        }

        // 2. Check for menu restart command
        if (currentSession != null && isMenuRestartCommand(lowerInput)) {
            val requester = when (val st = currentSession.state) {
                is FlowState.WaitingDestination -> st.requesterMember
                is FlowState.WaitingOtherPersonName -> st.requesterMember
                is FlowState.WaitingPersonChoice -> st.requesterMember
                else -> null
            }
            if (requester != null) {
                startSession(contactIdentifier, requester, activeTemplate)
                return Reply(
                    text = buildInitialMenuText(requester.firstName),
                    delayMs = calculateDelay(delayMin, delayMax)
                )
            }
        }

        // 3. Process active state
        if (currentSession != null) {
            when (val state = currentSession.state) {
                is FlowState.WaitingDestination -> {
                    val cleanChoice = lowerInput.replace("opcao", "").replace("opção", "").trim()
                    when {
                        cleanChoice in listOf("1", "um", "eu", "para mim", "meu", "pra mim") -> {
                            // Option 1: Para mim
                            clearSession(contactIdentifier)
                            val replyText = formatMemberCodeResponse(state.requesterMember, isSelf = true, customTemplate = activeTemplate)
                            return Reply(
                                text = replyText,
                                delayMs = calculateDelay(delayMin, delayMax),
                                followUpText = FOLLOW_UP_HELP_MESSAGE
                            )
                        }
                        cleanChoice in listOf("2", "dois", "outra pessoa", "outra", "pra outra pessoa") -> {
                            // Option 2: Para outra pessoa
                            setState(contactIdentifier, FlowState.WaitingOtherPersonName(state.requesterMember), activeTemplate)
                            return Reply(
                                text = buildAskOtherPersonNameText(),
                                delayMs = calculateDelay(delayMin, delayMax)
                            )
                        }
                        isBackCommand(cleanChoice) -> {
                            // Option 0: Voltar (no menu inicial, encerra o atendimento)
                            clearSession(contactIdentifier)
                            return Reply(
                                text = "Operação cancelada. Quando quiser começar novamente, basta enviar uma mensagem.",
                                delayMs = calculateDelay(delayMin, delayMax)
                            )
                        }
                        cleanChoice in listOf("3", "tres", "três", "9", "nove") || isCancelCommand(cleanChoice) -> {
                            // Option 9 (ou 3): Cancelar
                            clearSession(contactIdentifier)
                            return Reply(
                                text = "Operação cancelada. Quando quiser começar novamente, basta enviar uma mensagem.",
                                delayMs = calculateDelay(delayMin, delayMax)
                            )
                        }
                        else -> {
                            return Reply(
                                text = "⚠️ Opção não reconhecida.\n\nPor favor, responda:\n*1* — Para mim\n*2* — Para outra pessoa\n*0* — Voltar (retornar ao menu anterior)\n*9* — Cancelar (encerrar o fluxo)",
                                delayMs = calculateDelay(delayMin, delayMax)
                            )
                        }
                    }
                }

                is FlowState.WaitingOtherPersonName -> {
                    val cleanInput = lowerInput.replace("opcao", "").replace("opção", "").trim()

                    // Return to previous menu
                    if (isBackCommand(cleanInput)) {
                        setState(contactIdentifier, FlowState.WaitingDestination(state.requesterMember), activeTemplate)
                        return Reply(
                            text = buildInitialMenuText(state.requesterMember.firstName),
                            delayMs = calculateDelay(delayMin, delayMax)
                        )
                    }

                    // Cancel
                    if (cleanInput in listOf("9", "nove", "3", "tres", "três") || isCancelCommand(cleanInput)) {
                        clearSession(contactIdentifier)
                        return Reply(
                            text = "Operação cancelada. Quando quiser começar novamente, basta enviar uma mensagem.",
                            delayMs = calculateDelay(delayMin, delayMax)
                        )
                    }

                    val searchName = input.trim()
                    if (searchName.length < 2) {
                        return Reply(
                            text = "Por favor, digite ao menos o primeiro nome ou sobrenome da pessoa que você procura.\n\n0 - Voltar (retornar ao menu anterior)\n9 - Cancelar (encerrar o fluxo)",
                            delayMs = calculateDelay(delayMin, delayMax)
                        )
                    }

                    val allMembers = SpreadsheetLookupService.parseAllMembers(spreadsheetUrl)
                    val matchedList = SpreadsheetLookupService.searchMembersByName(allMembers, searchName)

                    when {
                        matchedList.isEmpty() -> {
                            return Reply(
                                text = "Não encontrei ninguém com o nome \"$searchName\" na planilha.\n\nPor favor, tente digitar o primeiro nome ou sobrenome:\n\n0 - Voltar (retornar ao menu anterior)\n9 - Cancelar (encerrar o fluxo)",
                                delayMs = calculateDelay(delayMin, delayMax)
                            )
                        }
                        matchedList.size == 1 -> {
                            // Exactly one person found
                            clearSession(contactIdentifier)
                            val replyText = formatMemberCodeResponse(matchedList.first(), isSelf = false, customTemplate = activeTemplate)
                            return Reply(
                                text = replyText,
                                delayMs = calculateDelay(delayMin, delayMax),
                                followUpText = FOLLOW_UP_HELP_MESSAGE
                            )
                        }
                        else -> {
                            // Multiple persons found (homonyms)
                            val listedCandidates = matchedList.take(25)
                            setState(
                                contactIdentifier,
                                FlowState.WaitingPersonChoice(
                                    requesterMember = state.requesterMember,
                                    matchedCandidates = listedCandidates
                                ),
                                activeTemplate
                            )
                            val optionsList = listedCandidates.mapIndexed { index, member ->
                                "${index + 1} - ${member.fullName}"
                            }.joinToString("\n")
                            val cancelHint = if (listedCandidates.size >= 9) {
                                "cancelar - Cancelar (encerrar o fluxo)"
                            } else {
                                "9 - Cancelar (encerrar o fluxo)"
                            }

                            val replyText = "Encontrei mais de uma pessoa com esse nome:\n\n$optionsList\n\nDigite o número correspondente à pessoa desejada.\n\n0 - Voltar (retornar ao menu anterior)\n$cancelHint"
                            return Reply(text = replyText, delayMs = calculateDelay(delayMin, delayMax))
                        }
                    }
                }

                is FlowState.WaitingPersonChoice -> {
                    val cleanInput = lowerInput.replace("opcao", "").replace("opção", "").trim()

                    // Return to previous question (asking for name)
                    if (isBackCommand(cleanInput)) {
                        setState(contactIdentifier, FlowState.WaitingOtherPersonName(state.requesterMember), activeTemplate)
                        return Reply(
                            text = buildAskOtherPersonNameText(),
                            delayMs = calculateDelay(delayMin, delayMax)
                        )
                    }

                    val candidates = state.matchedCandidates.take(25)
                    val choiceNumber = input.filter { it.isDigit() }.toIntOrNull()
                    val isWordCancel = cleanInput in listOf("cancelar", "sair", "parar", "fim", "finalizar", "cancela", "cancel")
                    val isNumericCancel = (cleanInput == "9" || cleanInput == "nove") && candidates.size < 9

                    // Cancel (nunca cancelar ao digitar "3" ou um número válido da lista)
                    if (isWordCancel || isNumericCancel) {
                        clearSession(contactIdentifier)
                        return Reply(
                            text = "Operação cancelada. Quando quiser começar novamente, basta enviar uma mensagem.",
                            delayMs = calculateDelay(delayMin, delayMax)
                        )
                    }

                    if (choiceNumber != null && choiceNumber in 1..candidates.size) {
                        val chosenMember = candidates[choiceNumber - 1]
                        clearSession(contactIdentifier)
                        val replyText = formatMemberCodeResponse(chosenMember, isSelf = false, customTemplate = activeTemplate)
                        return Reply(
                            text = replyText,
                            delayMs = calculateDelay(delayMin, delayMax),
                            followUpText = FOLLOW_UP_HELP_MESSAGE
                        )
                    } else {
                        val optionsList = candidates.mapIndexed { index, member ->
                            "${index + 1} - ${member.fullName}"
                        }.joinToString("\n")
                        val cancelHint = if (candidates.size >= 9) {
                            "cancelar - Cancelar (encerrar o fluxo)"
                        } else {
                            "9 - Cancelar (encerrar o fluxo)"
                        }
                        return Reply(
                            text = "⚠️ Opção inválida. Digite o número correspondente à pessoa desejada:\n\n$optionsList\n\n0 - Voltar (retornar ao menu anterior)\n$cancelHint",
                            delayMs = calculateDelay(delayMin, delayMax)
                        )
                    }
                }

                else -> {
                    clearSession(contactIdentifier)
                }
            }
        }

        // 4. If not in active state, check if initial code command was received directly
        if (isInitialCodeCommand(input)) {
            return startFlowForRequester(message, contactIdentifier, spreadsheetUrl, activeTemplate, delayMin, delayMax)
        }

        return null
    }
}
