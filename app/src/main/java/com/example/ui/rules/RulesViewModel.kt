package com.example.ui.rules

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.domain.ai.AiUiState
import com.example.domain.ai.RuleAiAssistAction
import com.example.domain.model.AutomationRule
import com.example.domain.model.MatchType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RulesViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhatsBotApp
    private val ruleRepository = app.ruleRepository

    init {
        viewModelScope.launch {
            // 0. Deduplicar regras com nomes ou padrões idênticos
            val currentRules = ruleRepository.getAllRulesSync()
            val groupedByName = currentRules.groupBy { it.name.trim().lowercase() }
            groupedByName.forEach { (_, group) ->
                if (group.size > 1) {
                    // Manter a regra mais recentemente atualizada ou com maior ID e remover as cópias duplicadas
                    val sorted = group.sortedByDescending { it.updatedAt }
                    val mainRule = sorted.first()
                    sorted.drop(1).forEach { duplicate ->
                        ruleRepository.deleteRule(duplicate.id)
                    }
                }
            }

            // Recarregar a lista limpa após a remoção de duplicatas
            val allRules = ruleRepository.getAllRulesSync()

            // 1. Remover regras antigas de Saudação ou Menu genérico
            allRules.filter {
                it.name.equals("Saudação", ignoreCase = true) ||
                it.name.equals("Saudacao", ignoreCase = true) ||
                it.name.equals("Menu de Atendimento", ignoreCase = true) ||
                it.name.equals("Menu de Informações", ignoreCase = true)
            }.forEach { oldRule ->
                ruleRepository.deleteRule(oldRule.id)
            }

            // 2. Garantir Regra Link da reunião com Zoom e horários reais
            val reuniaoRule = allRules.find { it.name.contains("Reunião", ignoreCase = true) || it.name.contains("Reuniao", ignoreCase = true) }
            if (reuniaoRule == null) {
                ruleRepository.saveRule(
                    AutomationRule(
                        name = "Link da reunião",
                        enabled = true,
                        priority = 80,
                        matchType = MatchType.CONTAINS,
                        patterns = com.example.domain.model.DefaultRulesTemplate.REUNIAO_PATTERNS.toMutableList(),
                        responseType = "TEXT",
                        responseText = com.example.domain.model.DefaultRulesTemplate.REUNIAO_DEFAULT_TEMPLATE,
                        delayMin = 2,
                        delayMax = 4,
                        applyToGroups = false,
                        applyToPrivate = true,
                        scheduleEnabled = false
                    )
                )
            } else {
                val missingPatterns = com.example.domain.model.DefaultRulesTemplate.REUNIAO_PATTERNS.filter { pattern ->
                    reuniaoRule.patterns.none { it.equals(pattern, ignoreCase = true) }
                }
                val needsUpdateText = reuniaoRule.responseText.contains("123456789") ||
                        !reuniaoRule.responseText.contains("86489322287")
                val updatedPatterns = (reuniaoRule.patterns + missingPatterns).distinct().toMutableList()
                val newText = if (needsUpdateText) com.example.domain.model.DefaultRulesTemplate.REUNIAO_DEFAULT_TEMPLATE else reuniaoRule.responseText
                ruleRepository.saveRule(
                    reuniaoRule.copy(
                        name = "Link da reunião",
                        priority = 80,
                        patterns = updatedPatterns,
                        responseText = newText
                    )
                )
            }

            // 3. Garantir Regra Link do congresso com links ao vivo e gravado
            val congressoRule = allRules.find { it.name.contains("Congresso", ignoreCase = true) }
            if (congressoRule == null) {
                ruleRepository.saveRule(
                    AutomationRule(
                        name = "Link do congresso",
                        enabled = true,
                        priority = 51,
                        matchType = MatchType.CONTAINS,
                        patterns = com.example.domain.model.DefaultRulesTemplate.CONGRESSO_PATTERNS.toMutableList(),
                        responseType = "TEXT",
                        responseText = com.example.domain.model.DefaultRulesTemplate.CONGRESSO_DEFAULT_TEMPLATE,
                        delayMin = 2,
                        delayMax = 4,
                        applyToGroups = false,
                        applyToPrivate = true,
                        scheduleEnabled = false
                    )
                )
            } else {
                val missingPatterns = com.example.domain.model.DefaultRulesTemplate.CONGRESSO_PATTERNS.filter { pattern ->
                    congressoRule.patterns.none { it.equals(pattern, ignoreCase = true) }
                }
                val needsUpdateText = !congressoRule.responseText.contains("4979-2395-1649-8552")
                val updatedPatterns = (congressoRule.patterns + missingPatterns).distinct().toMutableList()
                val newText = if (needsUpdateText) com.example.domain.model.DefaultRulesTemplate.CONGRESSO_DEFAULT_TEMPLATE else congressoRule.responseText
                ruleRepository.saveRule(
                    congressoRule.copy(
                        name = "Link do congresso",
                        priority = 51,
                        patterns = updatedPatterns,
                        responseText = newText
                    )
                )
            }

            // 4. Garantir Regra Link da assembleia
            val assembleiaRule = allRules.find { it.name.contains("Assembleia", ignoreCase = true) || it.name.contains("Assembléia", ignoreCase = true) }
            if (assembleiaRule == null) {
                ruleRepository.saveRule(
                    AutomationRule(
                        name = "Link da assembleia",
                        enabled = true,
                        priority = 51,
                        matchType = MatchType.CONTAINS,
                        patterns = com.example.domain.model.DefaultRulesTemplate.ASSEMBLEIA_PATTERNS.toMutableList(),
                        responseType = "TEXT",
                        responseText = com.example.domain.model.DefaultRulesTemplate.ASSEMBLEIA_DEFAULT_TEMPLATE,
                        delayMin = 2,
                        delayMax = 4,
                        applyToGroups = false,
                        applyToPrivate = true,
                        scheduleEnabled = false
                    )
                )
            } else {
                val missingPatterns = com.example.domain.model.DefaultRulesTemplate.ASSEMBLEIA_PATTERNS.filter { pattern ->
                    assembleiaRule.patterns.none { it.equals(pattern, ignoreCase = true) }
                }
                val needsUpdateText = !assembleiaRule.responseText.contains("2386-9726-2800-6989")
                val updatedPatterns = (assembleiaRule.patterns + missingPatterns).distinct().toMutableList()
                val newText = if (needsUpdateText) com.example.domain.model.DefaultRulesTemplate.ASSEMBLEIA_DEFAULT_TEMPLATE else assembleiaRule.responseText
                ruleRepository.saveRule(
                    assembleiaRule.copy(
                        name = "Link da assembleia",
                        priority = 51,
                        patterns = updatedPatterns,
                        responseText = newText
                    )
                )
            }

            // 5. Garantir Regra Aplicativos para o salão (no lugar de Menu de Atendimento)
            val appsRule = allRules.find {
                it.name.contains("Aplicativo", ignoreCase = true) ||
                it.name.contains("Salão", ignoreCase = true) ||
                it.name.contains("Salao", ignoreCase = true)
            }
            if (appsRule == null) {
                ruleRepository.saveRule(
                    AutomationRule(
                        name = "Aplicativos para o salão",
                        enabled = true,
                        priority = 30,
                        matchType = MatchType.CONTAINS,
                        patterns = com.example.domain.model.DefaultRulesTemplate.APLICATIVOS_PATTERNS.toMutableList(),
                        responseType = "TEXT",
                        responseText = com.example.domain.model.DefaultRulesTemplate.APLICATIVOS_DEFAULT_TEMPLATE,
                        delayMin = 2,
                        delayMax = 4,
                        applyToGroups = false,
                        applyToPrivate = true,
                        scheduleEnabled = false
                    )
                )
            } else {
                val missingPatterns = com.example.domain.model.DefaultRulesTemplate.APLICATIVOS_PATTERNS.filter { pattern ->
                    appsRule.patterns.none { it.equals(pattern, ignoreCase = true) }
                }
                val needsUpdateText = !appsRule.responseText.contains("mensagem automática") || !appsRule.responseText.contains("Nw Publisher")
                val updatedPatterns = (appsRule.patterns + missingPatterns).distinct().toMutableList()
                val newText = if (needsUpdateText) com.example.domain.model.DefaultRulesTemplate.APLICATIVOS_DEFAULT_TEMPLATE else appsRule.responseText
                ruleRepository.saveRule(
                    appsRule.copy(
                        name = "Aplicativos para o salão",
                        priority = 30,
                        patterns = updatedPatterns,
                        responseText = newText
                    )
                )
            }

            // 6. Garantir regra Entrar NW atualizada com a planilha
            allRules.forEach { rule ->
                val isEntrarNw = rule.name.contains("Entrar NW", ignoreCase = true) || rule.name.contains("Fluxo de Código", ignoreCase = true)
                if (isEntrarNw) {
                    val needTypeUpdate = rule.responseType != "FLOW" || rule.responseText.isBlank() || rule.responseText == "Fluxo interativo de consulta de código"
                    val needUrlUpdate = rule.spreadsheetUrl.isBlank()
                    if (needTypeUpdate || needUrlUpdate) {
                        val updated = rule.copy(
                            responseType = "FLOW",
                            responseText = if (rule.responseText.isNotBlank() && rule.responseText != "Fluxo interativo de consulta de código") rule.responseText else com.example.domain.model.DefaultRulesTemplate.ENTRAR_NW_DEFAULT_TEMPLATE,
                            connectToSpreadsheet = true,
                            spreadsheetUrl = if (rule.spreadsheetUrl.isNotBlank()) rule.spreadsheetUrl else com.example.domain.spreadsheet.SpreadsheetLookupService.DEFAULT_SPREADSHEET_URL
                        )
                        ruleRepository.saveRule(updated)
                    }
                }
            }
        }
    }

    val rules: StateFlow<List<AutomationRule>> = ruleRepository.getAllRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentEditingRule = MutableStateFlow<AutomationRule?>(null)
    val currentEditingRule = _currentEditingRule.asStateFlow()

    private val _aiAssistState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiAssistState: StateFlow<AiUiState> = _aiAssistState.asStateFlow()
    private var aiAssistJob: Job? = null

    fun assistRuleReply(
        action: RuleAiAssistAction,
        userInstruction: String,
        currentResponseText: String,
        ruleName: String,
        patterns: List<String>
    ) {
        if (action == RuleAiAssistAction.GENERATE && userInstruction.isBlank() && ruleName.isBlank() && patterns.isEmpty()) {
            _aiAssistState.value = AiUiState.Error("Descreva o objetivo da resposta ou dê um nome para a regra antes de gerar.")
            return
        }
        if (action != RuleAiAssistAction.GENERATE && currentResponseText.isBlank() && userInstruction.isBlank()) {
            _aiAssistState.value = AiUiState.Error("Escreva um texto base na regra ou adicione uma instrução para a IA melhorar.")
            return
        }
        aiAssistJob?.cancel()
        aiAssistJob = viewModelScope.launch {
            app.aiReplyService.streamRuleDraft(
                action = action,
                userInstruction = userInstruction,
                currentResponseText = currentResponseText,
                ruleName = ruleName,
                patterns = patterns
            ).collect { state ->
                _aiAssistState.value = state
            }
        }
    }

    fun resetAiAssistState() {
        aiAssistJob?.cancel()
        _aiAssistState.value = AiUiState.Idle
    }

    fun loadRuleForEdit(ruleId: Long) {
        viewModelScope.launch {
            if (ruleId <= 0L) {
                // New Rule template
                _currentEditingRule.value = AutomationRule(
                    id = 0L,
                    name = "",
                    enabled = true,
                    priority = 10,
                    matchType = MatchType.CONTAINS,
                    patterns = mutableListOf(),
                    responseType = "TEXT",
                    responseText = "",
                    delayMin = 2,
                    delayMax = 4,
                    applyToGroups = false,
                    applyToPrivate = true,
                    scheduleEnabled = false,
                    startTime = "08:00",
                    endTime = "18:00"
                )
            } else {
                val rule = ruleRepository.getRuleById(ruleId)
                _currentEditingRule.value = rule
            }
        }
    }

    fun toggleRuleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            ruleRepository.setRuleEnabled(id, enabled)
        }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch {
            ruleRepository.deleteRule(id)
        }
    }

    fun duplicateRule(id: Long) {
        viewModelScope.launch {
            ruleRepository.duplicateRule(id)
        }
    }

    fun saveRule(rule: AutomationRule, onSaved: () -> Unit) {
        viewModelScope.launch {
            ruleRepository.saveRule(rule)
            onSaved()
        }
    }
}
