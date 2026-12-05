package com.example.utils

import android.content.Context
import com.example.domain.model.IncomingMessage

object VariableResolver {

    /**
     * Supported variables list with metadata for display in the UI.
     */
    data class VariableInfo(
        val tag: String,
        val label: String,
        val description: String,
        val category: String, // "Contato", "Data", "Hora", "Outros"
        val example: String
    )

    val supportedVariables = listOf(
        // Contato
        VariableInfo("#Nome", "Nome completo", "Nome completo do remetente", "Contato", "João da Silva"),
        VariableInfo("#Primeiro_Nome", "Primeiro nome", "Apenas o primeiro nome do remetente", "Contato", "João"),
        VariableInfo("#Sobrenome", "Sobrenome", "Sobrenome ou nomes restantes", "Contato", "Silva"),
        VariableInfo("#Nome_Assistente", "Nome da assistente", "Nome configurado para a assistente virtual", "Assistente", "Alice"),
        VariableInfo("#Nome_Responsavel", "Nome do responsável", "Nome configurado para o responsável humano", "Assistente", "Ton"),
        VariableInfo("{telefone}", "Telefone", "Número de telefone do remetente", "Contato", "+55 11 99999-0000"),

        // Data
        VariableInfo("#Data", "Data atual", "Data no formato DD/MM/AAAA", "Data", "18/09/2026"),
        VariableInfo("#Dia_Semana", "Dia da semana", "Nome do dia da semana", "Data", "Sexta-feira"),
        VariableInfo("#Dia", "Dia do mês", "Dia do mês (1 a 31)", "Data", "18"),
        VariableInfo("#Mes", "Mês", "Nome do mês atual", "Data", "Setembro"),
        VariableInfo("#Ano", "Ano", "Ano atual com 4 dígitos", "Data", "2026"),

        // Horário
        VariableInfo("#Hora", "Hora (24h)", "Horário formato 24 horas (HH:mm)", "Hora", "14:30"),
        VariableInfo("#Hora_12H", "Hora (12h)", "Horário formato 12 horas (hh:mm AM/PM)", "Hora", "02:30 PM"),
        VariableInfo("#Minuto", "Minuto", "Minuto atual (00 a 59)", "Hora", "30"),
        VariableInfo("#Periodo", "AM / PM", "Indicador de período AM ou PM", "Hora", "PM"),

        // Mensagem & Dispositivo
        VariableInfo("#Bateria", "Bateria", "Nível de bateria atual do celular", "Outros", "85%"),
        VariableInfo("#Mensagem", "Mensagem recebida", "Texto da mensagem enviada pelo remetente", "Outros", "Olá"),
        VariableInfo("#Quebra_Linha", "Quebra de linha", "Pula uma linha no texto", "Outros", "(nova linha)"),

        // Planilha / PIN / Resultados
        VariableInfo("#Resultado", "Resultado da Planilha", "Resultado configurado da consulta na planilha", "Planilha", "Confirmado"),
        VariableInfo("#Resultado_1", "1º Resultado", "Primeira coluna de resultado da consulta", "Planilha", "Valor 1"),
        VariableInfo("#Resultado_2", "2º Resultado", "Segunda coluna de resultado da consulta", "Planilha", "Valor 2"),
        VariableInfo("#Coluna_A", "Coluna A", "Valor da coluna A da linha correspondente", "Planilha", "Dado A"),
        VariableInfo("#Coluna_B", "Coluna B", "Valor da coluna B da linha correspondente", "Planilha", "Dado B"),
        VariableInfo("#Coluna_C", "Coluna C", "Valor da coluna C da linha correspondente", "Planilha", "Dado C"),
        VariableInfo("#Coluna_D", "Coluna D", "Valor da coluna D da linha correspondente", "Planilha", "Dado D"),
        VariableInfo("#PIN", "PIN Individual", "PIN do membro consultado na planilha", "Planilha", "6047-6044"),
        VariableInfo("#Congregacao_ID", "ID da Congregação", "Código ID da Congregação da planilha", "Planilha", "690-273-770"),
        VariableInfo("#PIN_Congregacao", "PIN da Congregação", "PIN geral da Congregação da planilha", "Planilha", "87825641")
    )

    /**
     * Resolves all variables in template in Portuguese, English, and legacy tokens.
     */
    fun resolve(
        template: String,
        message: IncomingMessage,
        nowTimestamp: Long = System.currentTimeMillis(),
        context: Context? = null,
        spreadsheetResult: com.example.domain.spreadsheet.SpreadsheetLookupResult? = null,
        assistantName: String? = null,
        ownerName: String? = null
    ): String {
        val fullName = if (!spreadsheetResult?.fullName.isNullOrBlank()) {
            spreadsheetResult!!.fullName!!
        } else {
            message.senderName?.trim() ?: ""
        }
        val (derivedFirst, derivedLast) = splitName(fullName)
        val firstName = if (!spreadsheetResult?.firstName.isNullOrBlank()) {
            spreadsheetResult!!.firstName!!
        } else {
            derivedFirst
        }
        val lastName = if (!spreadsheetResult?.lastName.isNullOrBlank()) {
            spreadsheetResult!!.lastName!!
        } else {
            derivedLast
        }
        val phone = message.senderPhone?.trim() ?: ""

        val battery = BatteryUtils.getBatteryLevel(context)

        val date = DateUtils.formatDate(nowTimestamp)
        val time24H = DateUtils.formatTime24H(nowTimestamp)
        val time12H = DateUtils.formatTime12H(nowTimestamp)
        val amPm = DateUtils.formatAmPm(nowTimestamp)

        val dayOfWeekNormal = DateUtils.getDayOfWeekName(nowTimestamp)
        val dayOfWeekUpper = dayOfWeekNormal.uppercase()
        val dayOfWeekLower = dayOfWeekNormal.lowercase()

        val dayOfMonth = DateUtils.formatDayOfMonth(nowTimestamp)
        val dayOfYear = DateUtils.formatDayOfYear(nowTimestamp)
        val monthName = DateUtils.formatMonthName(nowTimestamp)
        val monthNumber = DateUtils.formatMonthNumber(nowTimestamp)
        val year = DateUtils.formatYear(nowTimestamp)

        val hour12 = DateUtils.formatHour12(nowTimestamp)
        val hour24 = DateUtils.formatHour24(nowTimestamp)
        val minute = DateUtils.formatMinute(nowTimestamp)
        val rawMessage = message.text

        val pin = spreadsheetResult?.pin ?: "Não localizado"
        val resultVal = spreadsheetResult?.resultValue ?: pin
        val congregacaoId = spreadsheetResult?.congregacaoId ?: "690-273-770"
        val pinCongregacao = spreadsheetResult?.pinCongregacao ?: "8782-5641"

        var result = template

        // STEP 1: Specific Multi-Result Variables FIRST (e.g. #Resultado_1, #Resultado_2, etc.)
        // This MUST precede #Resultado so that #Resultado doesn't match the prefix!
        val multiRes = spreadsheetResult?.multipleResults ?: emptyList()
        val res1 = multiRes.getOrNull(0) ?: (if (firstName.isNotBlank()) firstName else resultVal)
        val res2 = multiRes.getOrNull(1) ?: (if (pin.isNotBlank()) pin else resultVal)

        result = result
            .replace(Regex("#Resultado_1\\b", RegexOption.IGNORE_CASE), res1)
            .replace(Regex("#Resultado1\\b", RegexOption.IGNORE_CASE), res1)
            .replace(Regex("\\{resultado_1\\}", RegexOption.IGNORE_CASE), res1)
            .replace(Regex("\\{resultado1\\}", RegexOption.IGNORE_CASE), res1)
            .replace(Regex("#Resultado_2\\b", RegexOption.IGNORE_CASE), res2)
            .replace(Regex("#Resultado2\\b", RegexOption.IGNORE_CASE), res2)
            .replace(Regex("\\{resultado_2\\}", RegexOption.IGNORE_CASE), res2)
            .replace(Regex("\\{resultado2\\}", RegexOption.IGNORE_CASE), res2)

        if (multiRes.size > 2) {
            multiRes.forEachIndexed { idx, v ->
                val num = idx + 1
                result = result
                    .replace(Regex("#Resultado_$num\\b", RegexOption.IGNORE_CASE), v)
                    .replace(Regex("#Resultado$num\\b", RegexOption.IGNORE_CASE), v)
                    .replace(Regex("\\{resultado_$num\\}", RegexOption.IGNORE_CASE), v)
                    .replace(Regex("\\{resultado$num\\}", RegexOption.IGNORE_CASE), v)
            }
        }

        // STEP 2: General #Resultado (only when NOT followed by underscore or digit)
        result = result
            .replace(Regex("#Resultado(?![_\\d])", RegexOption.IGNORE_CASE), resultVal)
            .replace(Regex("\\{resultado(?![_\\d])\\}", RegexOption.IGNORE_CASE), resultVal)
            .replace(Regex("#Valor(?![_\\d])", RegexOption.IGNORE_CASE), resultVal)

        // STEP 3: Specific PIN and Congregação variables
        result = result
            .replace(Regex("#PIN_Congregacao\\b", RegexOption.IGNORE_CASE), pinCongregacao)
            .replace(Regex("#PIN_CONGREGACAO\\b", RegexOption.IGNORE_CASE), pinCongregacao)
            .replace(Regex("\\{pin_congrega[cç][aã]o\\}", RegexOption.IGNORE_CASE), pinCongregacao)
            .replace(Regex("\\{pin_congregacao\\}", RegexOption.IGNORE_CASE), pinCongregacao)
            .replace(Regex("#Congregacao_ID\\b", RegexOption.IGNORE_CASE), congregacaoId)
            .replace(Regex("#CONGREGACAO_ID\\b", RegexOption.IGNORE_CASE), congregacaoId)
            .replace(Regex("\\{congrega[cç][aã]o_id\\}", RegexOption.IGNORE_CASE), congregacaoId)
            .replace(Regex("\\{congregacao_id\\}", RegexOption.IGNORE_CASE), congregacaoId)
            .replace(Regex("#PIN(?![_a-zA-Z0-9])"), pin)
            .replace(Regex("#pin\\b", RegexOption.IGNORE_CASE), pin)
            .replace(Regex("#Meu_PIN\\b", RegexOption.IGNORE_CASE), pin)
            .replace(Regex("#ID\\b", RegexOption.IGNORE_CASE), pin)
            .replace(Regex("\\{pin(?![_a-zA-Z0-9])\\}", RegexOption.IGNORE_CASE), pin)

        // STEP 4: Column Letter variables (e.g. #Coluna_A, #Coluna_B, #Coluna_C, #Col_A, {coluna_b})
        spreadsheetResult?.columnValues?.forEach { (letter, cellValue) ->
            if (letter.isNotBlank()) {
                result = result
                    .replace(Regex("#Coluna_$letter\\b", RegexOption.IGNORE_CASE), cellValue)
                    .replace(Regex("#Coluna$letter\\b", RegexOption.IGNORE_CASE), cellValue)
                    .replace(Regex("#Col_$letter\\b", RegexOption.IGNORE_CASE), cellValue)
                    .replace(Regex("#Col$letter\\b", RegexOption.IGNORE_CASE), cellValue)
                    .replace(Regex("\\{coluna_$letter\\}", RegexOption.IGNORE_CASE), cellValue)
                    .replace(Regex("\\{coluna$letter\\}", RegexOption.IGNORE_CASE), cellValue)
                    .replace(Regex("\\{col_$letter\\}", RegexOption.IGNORE_CASE), cellValue)
            }
        }

        // STEP 5: Dynamic Spreadsheet Column variables by Header name (e.g. #Sobrenome, #PIN, #Status)
        // GUARD: Only replace if cleanKey is a valid identifier with length >= 2 to never replace "#" or "{}"
        spreadsheetResult?.matchedRow?.forEach { (columnName, cellValue) ->
            val cleanKey = columnName.trim().replace(Regex("\\s+"), "_")
            if (cleanKey.length >= 2 && cleanKey.matches(Regex("[a-zA-Z0-9_]+"))) {
                result = result
                    .replace(Regex("#$cleanKey\\b", RegexOption.IGNORE_CASE), cellValue)
                    .replace(Regex("\\{$cleanKey\\}", RegexOption.IGNORE_CASE), cellValue)
            }
        }

        // STEP 6: Primary Contact Variables (Multi-word tokens first, then single token)
        result = result
            .replace(Regex("#Primeiro_Nome\\b", RegexOption.IGNORE_CASE), firstName)
            .replace(Regex("#PrimeiroNome\\b", RegexOption.IGNORE_CASE), firstName)
            .replace(Regex("#F_NAME\\b", RegexOption.IGNORE_CASE), firstName)
            .replace(Regex("#SenderFirstName\\b", RegexOption.IGNORE_CASE), firstName)
            .replace(Regex("\\{primeiro_nome\\}", RegexOption.IGNORE_CASE), firstName)
            .replace(Regex("#Nome_Completo\\b", RegexOption.IGNORE_CASE), fullName)
            .replace(Regex("#NomeCompleto\\b", RegexOption.IGNORE_CASE), fullName)
            .replace(Regex("#FULL_NAME\\b", RegexOption.IGNORE_CASE), fullName)
            .replace(Regex("#SENDER_NAME\\b", RegexOption.IGNORE_CASE), fullName)
            .replace(Regex("#SenderName\\b", RegexOption.IGNORE_CASE), fullName)
            .replace(Regex("#Sobrenome\\b", RegexOption.IGNORE_CASE), lastName)
            .replace(Regex("#L_NAME\\b", RegexOption.IGNORE_CASE), lastName)
            .replace(Regex("#SenderLastName\\b", RegexOption.IGNORE_CASE), lastName)
            .replace(Regex("\\{sobrenome\\}", RegexOption.IGNORE_CASE), lastName)
            // #Nome only when not part of #Primeiro_Nome or #Nome_Completo
            .replace(Regex("#Nome(?![_a-zA-Z0-9])", RegexOption.IGNORE_CASE), fullName)
            .replace(Regex("\\{nome(?![_a-zA-Z0-9])\\}", RegexOption.IGNORE_CASE), fullName)
            .replace(Regex("#Telefone\\b", RegexOption.IGNORE_CASE), phone)
            .replace(Regex("#SENDER_NUMBER\\b", RegexOption.IGNORE_CASE), phone)
            .replace(Regex("\\{telefone\\}", RegexOption.IGNORE_CASE), phone)

        val resolvedAssistant = assistantName?.trim()?.takeIf { it.isNotBlank() }
            ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_ASSISTANT_NAME
        val resolvedOwner = ownerName?.trim()?.takeIf { it.isNotBlank() }
            ?: com.example.domain.ai.AiAssistantSettings.DEFAULT_OWNER_NAME

        result = result
            .replace(Regex("#Nome_Assistente\\b", RegexOption.IGNORE_CASE), resolvedAssistant)
            .replace(Regex("#NomeAssistente\\b", RegexOption.IGNORE_CASE), resolvedAssistant)
            .replace(Regex("\\{nome_assistente\\}", RegexOption.IGNORE_CASE), resolvedAssistant)
            .replace(Regex("#Nome_Responsavel\\b", RegexOption.IGNORE_CASE), resolvedOwner)
            .replace(Regex("#NomeResponsavel\\b", RegexOption.IGNORE_CASE), resolvedOwner)
            .replace(Regex("\\{nome_responsavel\\}", RegexOption.IGNORE_CASE), resolvedOwner)

        // STEP 7: Device, Date & Time Variables
        result = result
            .replace(Regex("#Bateria\\b", RegexOption.IGNORE_CASE), battery)
            .replace(Regex("#Nivel_Bateria\\b", RegexOption.IGNORE_CASE), battery)
            .replace(Regex("#BATTERY\\b", RegexOption.IGNORE_CASE), battery)
            .replace(Regex("#BatteryLevel\\b", RegexOption.IGNORE_CASE), battery)
            .replace(Regex("#Data\\b", RegexOption.IGNORE_CASE), date)
            .replace(Regex("#Date\\b", RegexOption.IGNORE_CASE), date)
            .replace(Regex("#Date_MM/DD/YYYY\\b", RegexOption.IGNORE_CASE), date)
            .replace(Regex("#Date_DD/MM/YYYY\\b", RegexOption.IGNORE_CASE), date)
            .replace(Regex("#Date_YYYY/MM/DD\\b", RegexOption.IGNORE_CASE), date)
            .replace(Regex("\\{data\\}", RegexOption.IGNORE_CASE), date)
            .replace("#DAY_OF_WEEK", dayOfWeekUpper)
            .replace("#day_of_week", dayOfWeekLower)
            .replace(Regex("#Dia_Semana\\b", RegexOption.IGNORE_CASE), dayOfWeekNormal)
            .replace(Regex("#Dia_Da_Semana\\b", RegexOption.IGNORE_CASE), dayOfWeekNormal)
            .replace(Regex("\\{dia_semana\\}", RegexOption.IGNORE_CASE), dayOfWeekNormal)
            .replace(Regex("#Dia\\b", RegexOption.IGNORE_CASE), dayOfMonth)
            .replace(Regex("#DAY_OF_MONTH\\b", RegexOption.IGNORE_CASE), dayOfMonth)
            .replace(Regex("#DAY\\b", RegexOption.IGNORE_CASE), dayOfMonth)
            .replace(Regex("#Mes\\b", RegexOption.IGNORE_CASE), monthName)
            .replace(Regex("#Numero_Mes\\b", RegexOption.IGNORE_CASE), monthNumber)
            .replace(Regex("#MONTH\\b", RegexOption.IGNORE_CASE), monthName)
            .replace(Regex("#Ano\\b", RegexOption.IGNORE_CASE), year)
            .replace(Regex("#YEAR\\b", RegexOption.IGNORE_CASE), year)
            .replace(Regex("#Hora_24H\\b", RegexOption.IGNORE_CASE), time24H)
            .replace(Regex("#Hora_12H\\b", RegexOption.IGNORE_CASE), time12H)
            .replace(Regex("#Time_24H\\b", RegexOption.IGNORE_CASE), time24H)
            .replace(Regex("#Time_12H\\b", RegexOption.IGNORE_CASE), time12H)
            .replace(Regex("#Hora(?![_a-zA-Z0-9])", RegexOption.IGNORE_CASE), time24H)
            .replace(Regex("\\{hora(?![_a-zA-Z0-9])\\}", RegexOption.IGNORE_CASE), time24H)
            .replace(Regex("#Minuto\\b", RegexOption.IGNORE_CASE), minute)
            .replace(Regex("#MINUTE\\b", RegexOption.IGNORE_CASE), minute)
            .replace(Regex("#Periodo\\b", RegexOption.IGNORE_CASE), amPm)
            .replace(Regex("#AM_PM\\b", RegexOption.IGNORE_CASE), amPm)
            .replace(Regex("#Mensagem_Recebida\\b", RegexOption.IGNORE_CASE), rawMessage)
            .replace(Regex("#Mensagem\\b", RegexOption.IGNORE_CASE), rawMessage)
            .replace(Regex("#MESSAGE\\b", RegexOption.IGNORE_CASE), rawMessage)
            .replace(Regex("#Quebra_Linha\\b", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("#Nova_Linha\\b", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("#NEW_LINE\\b", RegexOption.IGNORE_CASE), "\n")

        // STEP 8: Custom user tags / etiquetas (e.g. #link_da_reuniao, #id_pin, #aplicativo_campo)
        if (context != null) {
            try {
                val app = context.applicationContext as? com.example.WhatsBotApp
                val tags = app?.customTagRepository?.getAllTags()
                tags?.forEach { ct ->
                    val tagPattern = ct.tag.trim()
                    if (tagPattern.isNotBlank()) {
                        result = result.replace(Regex(Regex.escape(tagPattern) + "\\b", RegexOption.IGNORE_CASE), ct.message)
                        val cleanWithoutHash = tagPattern.removePrefix("#")
                        result = result.replace(Regex("\\{" + Regex.escape(cleanWithoutHash) + "\\}", RegexOption.IGNORE_CASE), ct.message)
                    }
                }
            } catch (_: Exception) {}
        }

        return result.trim()
    }

    private fun splitName(fullName: String): Pair<String, String> {
        if (fullName.isBlank()) return Pair("", "")
        val parts = fullName.trim().split(Regex("\\s+"))
        val first = parts.firstOrNull() ?: ""
        val last = if (parts.size > 1) {
            parts.subList(1, parts.size).joinToString(" ")
        } else {
            ""
        }
        return Pair(first, last)
    }

    private fun replaceCaseInsensitive(text: String, target: String, replacement: String): String {
        return text.replace(Regex(Regex.escape(target), RegexOption.IGNORE_CASE), replacement)
    }

    /**
     * Formata a saudação substituindo #Primeiro_Nome (se legível), #Nome_Assistente e #Nome_Responsavel.
     * Quando não há primeiro nome legível, remove ", #Primeiro_Nome" para produzir "Olá! ...".
     */
    fun formatGreeting(
        template: String,
        message: IncomingMessage,
        assistantName: String,
        ownerName: String,
        resolvedFirstName: String?,
        nowTimestamp: Long = System.currentTimeMillis(),
        context: Context? = null
    ): String {
        val cleanFirst = resolvedFirstName?.trim().orEmpty()
        val effectiveTemplate = if (cleanFirst.isBlank()) {
            template
                .replace(Regex(",\\s*(?:#Primeiro_Nome|#PrimeiroNome|\\{primeiro_nome\\})\\b", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*(?:#Primeiro_Nome|#PrimeiroNome|\\{primeiro_nome\\})\\b\\s*,?", RegexOption.IGNORE_CASE), "")
                .replace(Regex("Ol[áa]\\s+!", RegexOption.IGNORE_CASE), "Olá!")
                .replace(Regex(" {2,}"), " ")
        } else {
            template
        }

        val spreadsheetNameOverride = if (cleanFirst.isNotBlank()) {
            com.example.domain.spreadsheet.SpreadsheetLookupResult(
                found = true,
                firstName = cleanFirst,
                fullName = cleanFirst
            )
        } else {
            null
        }

        return resolve(
            template = effectiveTemplate,
            message = message,
            nowTimestamp = nowTimestamp,
            context = context,
            spreadsheetResult = spreadsheetNameOverride,
            assistantName = assistantName,
            ownerName = ownerName
        )
    }
}
