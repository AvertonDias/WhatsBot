package com.example.domain.engine

import com.example.domain.model.AutomationRule
import com.example.domain.model.IncomingMessage
import com.example.domain.model.MenuDefinition
import com.example.domain.model.Reply
import com.example.domain.spreadsheet.SpreadsheetLookupResult
import com.example.domain.spreadsheet.SpreadsheetLookupService
import com.example.utils.VariableResolver
import kotlin.random.Random

class ResponseEngine(private val context: android.content.Context? = null) {

    /**
     * Generates a Reply object from a matched AutomationRule and IncomingMessage.
     */
    suspend fun generateReply(
        rule: AutomationRule,
        message: IncomingMessage,
        nowTimestamp: Long = System.currentTimeMillis()
    ): Reply {
        val isMenu = rule.responseType.equals("MENU", ignoreCase = true)

        val spreadsheetResult = if (!isMenu) {
            val requiresSpreadsheet = rule.connectToSpreadsheet ||
                rule.responseText.contains("#PIN", ignoreCase = true) ||
                rule.responseText.contains("{pin}", ignoreCase = true) ||
                rule.responseText.contains("#Resultado", ignoreCase = true) ||
                rule.responseText.contains("{resultado}", ignoreCase = true) ||
                rule.responseText.contains("#Coluna", ignoreCase = true) ||
                rule.responseText.contains("Congregacao", ignoreCase = true)

            if (requiresSpreadsheet) {
                SpreadsheetLookupService.lookupMember(
                    message = message,
                    urlOrContent = rule.spreadsheetUrl,
                    idColumn = rule.spreadsheetIdColumn,
                    resultColumn = rule.spreadsheetResultColumn
                )
            } else {
                null
            }
        } else {
            null
        }

        if (spreadsheetResult != null && spreadsheetResult.isAmbiguous && spreadsheetResult.ambiguousCandidates.isNotEmpty()) {
            val delaySeconds = calculateDelaySeconds(rule.delayMin, rule.delayMax)
            return Reply(
                text = SpreadsheetLookupService.formatDisambiguationMessage(spreadsheetResult.ambiguousCandidates),
                delayMs = delaySeconds * 1000L,
                pendingDisambiguationCandidates = spreadsheetResult.ambiguousCandidates
            )
        }

        return resolveForResult(rule, message, spreadsheetResult, nowTimestamp)
    }

    /**
     * Resolve o template da regra para um candidato escolhido após desambiguação.
     */
    fun resolveForChosenCandidate(
        rule: AutomationRule,
        originalMessage: IncomingMessage,
        chosenResult: SpreadsheetLookupResult,
        nowTimestamp: Long = System.currentTimeMillis()
    ): Reply {
        return resolveForResult(rule, originalMessage, chosenResult, nowTimestamp)
    }

    private fun resolveForResult(
        rule: AutomationRule,
        message: IncomingMessage,
        spreadsheetResult: SpreadsheetLookupResult?,
        nowTimestamp: Long
    ): Reply {
        val isMenu = rule.responseType.equals("MENU", ignoreCase = true)
        val template = if (isMenu) {
            val menu = MenuDefinition.fromJson(rule.menuData.ifBlank { rule.responseText })
            menu.formatForWhatsApp()
        } else {
            val requiresSpreadsheet = rule.connectToSpreadsheet ||
                rule.responseText.contains("#PIN", ignoreCase = true) ||
                rule.responseText.contains("{pin}", ignoreCase = true) ||
                rule.responseText.contains("#Resultado", ignoreCase = true) ||
                rule.responseText.contains("{resultado}", ignoreCase = true) ||
                rule.responseText.contains("#Coluna", ignoreCase = true) ||
                rule.responseText.contains("Congregacao", ignoreCase = true)

            val baseTemplate = if (rule.responseText.isNotBlank()) {
                rule.responseText
            } else if (requiresSpreadsheet) {
                if (spreadsheetResult != null && spreadsheetResult.found) {
                    if (spreadsheetResult.resultValue != null && spreadsheetResult.resultValue != spreadsheetResult.pin) {
                        "Olá #Primeiro_Nome! 👋\nResultado da consulta:\n*#Resultado*"
                    } else {
                        "Olá #Primeiro_Nome! 👋\nSeu PIN individual é: *#PIN*\n\n🏛️ Congregação ID: *#Congregacao_ID*\n🔑 PIN da Congregação: *#PIN_Congregacao*"
                    }
                } else {
                    "Olá #Primeiro_Nome! Não encontramos nenhum registro correspondente na planilha. Por favor, verifique os dados informados."
                }
            } else {
                "Olá #Primeiro_Nome, recebemos sua mensagem!"
            }

            if (requiresSpreadsheet && spreadsheetResult != null && !spreadsheetResult.found && rule.responseText.contains("#PIN")) {
                "Olá #Primeiro_Nome! Não localizei o seu PIN na lista da congregação. Por favor, verifique se o seu nome está correto no WhatsApp ou contate o responsável."
            } else {
                baseTemplate
            }
        }

        val resolvedText = VariableResolver.resolve(
            template = template,
            message = message,
            nowTimestamp = nowTimestamp,
            context = context,
            spreadsheetResult = spreadsheetResult
        )

        val delaySeconds = calculateDelaySeconds(rule.delayMin, rule.delayMax)
        val delayMs = delaySeconds * 1000L

        return Reply(
            text = resolvedText,
            delayMs = delayMs
        )
    }

    fun calculateDelaySeconds(min: Int, max: Int): Int {
        if (min <= 0 && max <= 0) return 0
        if (min >= max) return min
        return Random.nextInt(min, max + 1)
    }
}
