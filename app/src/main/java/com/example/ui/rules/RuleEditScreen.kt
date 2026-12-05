package com.example.ui.rules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.ui.graphics.Color
import com.example.domain.model.MenuDefinition
import com.example.domain.model.MenuOption
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.example.ui.components.CustomOptionSelectorModal
import com.example.ui.components.CustomSelectorField
import com.example.ui.components.SelectorOption
import com.example.utils.VariableResolver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AutomationRule
import com.example.domain.model.MatchType
import com.example.ui.theme.StatusRed
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditScreen(
    ruleId: Long,
    viewModel: RulesViewModel,
    onNavigateBack: () -> Unit
) {
    val editingRule by viewModel.currentEditingRule.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf("") }
    var matchType by remember { mutableStateOf(MatchType.CONTAINS) }
    var patterns by remember { mutableStateOf(listOf<String>()) }
    var newPatternInput by remember { mutableStateOf("") }
    var responseText by remember { mutableStateOf("") }
    var responseTextFieldValue by remember {
        mutableStateOf(TextFieldValue(responseText))
    }
    var responseType by remember { mutableStateOf("TEXT") }
    var menuDefinition by remember {
        mutableStateOf(
            MenuDefinition(
                header = "Menu de Atendimento",
                options = listOf(
                    MenuOption(
                        number = "1",
                        title = "Falar com Atendimento",
                        description = "Horário comercial",
                        responseText = "Olá! Um de nossos atendentes irá te responder em instantes."
                    ),
                    MenuOption(
                        number = "2",
                        title = "Horário de Funcionamento",
                        description = "Seg a Sex",
                        responseText = "Nosso horário de funcionamento é de Segunda a Sexta, das 08h às 18h."
                    )
                ),
                footer = "Escolha uma opção digitando o número desejado:",
                invalidOptionMessage = "⚠️ Opção inválida! Por favor, digite o número correspondente à opção do menu."
            )
        )
    }
    var delayMin by remember { mutableIntStateOf(2) }
    var delayMax by remember { mutableIntStateOf(4) }
    
    // "Responder a": "INDIVIDUALS", "GROUPS", "BOTH"
    var recipientTarget by remember { mutableStateOf("INDIVIDUALS") }
    
    // "Nome de contatos ou grupos específicos": "CONTAINS" vs "EQUALS"
    var specificContactsType by remember { mutableStateOf("CONTAINS") }
    var specificContacts by remember { mutableStateOf("") }

    // "Ignorar nomes de contatos ou grupos": "CONTAINS" vs "EQUALS"
    var ignoredContactsType by remember { mutableStateOf("CONTAINS") }
    var ignoredContacts by remember { mutableStateOf("") }

    // "Resposta com planilha": Conectar à planilha
    var connectToSpreadsheet by remember { mutableStateOf(false) }
    var spreadsheetUrl by remember { mutableStateOf("") }
    var spreadsheetMappings by remember {
        mutableStateOf(
            listOf(
                com.example.domain.spreadsheet.SpreadsheetMapping("B", "C, B")
            )
        )
    }
    var availableHeaders by remember { mutableStateOf(listOf("Sobrenome", "Primeiro nome", "PIN")) }

    var priority by remember { mutableFloatStateOf(10f) }
    var scheduleEnabled by remember { mutableStateOf(false) }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("18:00") }
    var selectedVariableCategory by remember { mutableStateOf("Todas") }
    var showMatchTypeModal by remember { mutableStateOf(false) }
    var showAiAssistDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val aiAssistState by viewModel.aiAssistState.collectAsStateWithLifecycle()

    val insertVariableAtCursor: (String) -> Unit = { tag ->
        val currentVal = responseTextFieldValue
        val text = currentVal.text
        val selection = currentVal.selection
        val start = selection.min.coerceIn(0, text.length)
        val end = selection.max.coerceIn(0, text.length)

        val prefix = if (start > 0 && text[start - 1] != ' ' && text[start - 1] != '\n') " " else ""
        val suffix = if (end < text.length && text[end] != ' ' && text[end] != '\n') " " else " "
        val replacement = "$prefix$tag$suffix"

        val newText = text.replaceRange(start, end, replacement)
        val newCursorPos = start + replacement.length

        responseTextFieldValue = TextFieldValue(
            text = newText,
            selection = TextRange(newCursorPos)
        )
        responseText = newText
        errorMessage = null
    }

    LaunchedEffect(ruleId) {
        viewModel.loadRuleForEdit(ruleId)
    }

    fun autoDetectColumns(headers: List<String>) {
        if (headers.isNotEmpty()) {
            val idCol = headers.firstOrNull { 
                val norm = it.lowercase()
                norm.contains("id") || norm.contains("pin") || norm.contains("matricula") || norm.contains("codigo") || norm.contains("chave") || norm.contains("nome")
            } ?: headers.first()

            val resCol = headers.firstOrNull { 
                val norm = it.lowercase()
                norm.contains("resultado") || norm.contains("valor") || norm.contains("status") || norm.contains("curso") || norm.contains("telefone") || norm.contains("email") || (headers.size > 2 && it == headers.last())
            } ?: headers.lastOrNull() ?: headers.first()

            spreadsheetMappings = listOf(
                com.example.domain.spreadsheet.SpreadsheetMapping(idCol, resCol)
            )
        }
    }

    LaunchedEffect(spreadsheetUrl, connectToSpreadsheet) {
        if (connectToSpreadsheet) {
            try {
                val headers = com.example.domain.spreadsheet.SpreadsheetLookupService.getHeaders(spreadsheetUrl)
                if (headers.isNotEmpty()) {
                    availableHeaders = headers
                    autoDetectColumns(headers)
                }
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    LaunchedEffect(editingRule) {
        editingRule?.let { rule ->
            name = rule.name
            matchType = rule.matchType
            patterns = rule.patterns

            val isFlow = rule.responseType.equals("FLOW", ignoreCase = true) ||
                rule.name.contains("Entrar NW", ignoreCase = true) ||
                rule.name.contains("Fluxo de Código", ignoreCase = true)

            responseType = if (isFlow) "FLOW" else rule.responseType

            val defaultFlowTemplate = com.example.domain.model.DefaultRulesTemplate.ENTRAR_NW_DEFAULT_TEMPLATE

            val effectiveResponseText = if (isFlow && (rule.responseText.isBlank() || rule.responseText == "Fluxo interativo de consulta de código")) {
                defaultFlowTemplate
            } else {
                rule.responseText
            }

            responseText = effectiveResponseText
            responseTextFieldValue = TextFieldValue(
                text = effectiveResponseText,
                selection = TextRange(effectiveResponseText.length)
            )

            if (rule.responseType.equals("MENU", ignoreCase = true)) {
                val def = MenuDefinition.fromJson(rule.menuData.ifBlank { rule.responseText })
                menuDefinition = def
            }
            delayMin = rule.delayMin
            delayMax = rule.delayMax
            recipientTarget = rule.recipientTarget
            specificContactsType = rule.specificContactsType
            specificContacts = rule.specificContacts
            ignoredContactsType = rule.ignoredContactsType
            ignoredContacts = rule.ignoredContacts
            connectToSpreadsheet = if (isFlow) true else rule.connectToSpreadsheet
            spreadsheetUrl = rule.spreadsheetUrl
            spreadsheetMappings = com.example.domain.spreadsheet.SpreadsheetLookupService.parseMappings(
                rule.spreadsheetIdColumn,
                rule.spreadsheetResultColumn
            )
            priority = rule.priority.toFloat()
            scheduleEnabled = rule.scheduleEnabled
            startTime = rule.startTime ?: "08:00"
            endTime = rule.endTime ?: "18:00"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (ruleId <= 0L) "Nova Regra" else "Editar Regra",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Error banner if validation failed
            errorMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(StatusRed.copy(alpha = 0.15f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = msg,
                        color = StatusRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Rule Name
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Nome da Regra") },
                placeholder = { Text("Ex: Boas-vindas, Horário de Atendimento...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_name_input"),
                singleLine = true
            )

            // Match Type Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Tipo de Correspondência",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Escolha como a mensagem recebida deve ser avaliada:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val matchTypeOptions = remember {
                        MatchType.entries.map { type ->
                            SelectorOption(
                                value = type,
                                title = type.label,
                                description = type.description,
                                badge = if (!type.requiresPatterns) "Catch-all" else null
                            )
                        }
                    }

                    CustomSelectorField(
                        label = "Quando a mensagem...",
                        selectedValue = matchType,
                        options = matchTypeOptions,
                        onClick = { showMatchTypeModal = true },
                        supportingText = matchType.description,
                        testTag = "rule_match_type_dropdown"
                    )

                    if (showMatchTypeModal) {
                        CustomOptionSelectorModal(
                            title = "Tipo de Correspondência",
                            subtitle = "Escolha como a mensagem recebida deve ser avaliada",
                            options = matchTypeOptions,
                            selectedValue = matchType,
                            onOptionSelected = { selected ->
                                matchType = selected
                                showMatchTypeModal = false
                            },
                            onDismissRequest = { showMatchTypeModal = false }
                        )
                    }
                }
            }

            // Patterns Section
            if (matchType.requiresPatterns) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Padrões de correspondência",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = when (matchType) {
                                MatchType.PATTERN_MATCH -> "Use asterisco (*) para qualquer sequência e (?) para um caractere (ex: bom * dia)."
                                MatchType.NOT_MATCH -> "Mensagens contendo esses termos NÃO ativarão a resposta."
                                MatchType.CONTAINS_WORD -> "A palavra deve estar inteira e isolada."
                                MatchType.SIMILARITY -> "Tolerante a pequenos erros de ortografia e digitação."
                                else -> "Adicione as palavras ou frases que ativarão esta regra."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newPatternInput,
                                onValueChange = { newPatternInput = it },
                                placeholder = {
                                    Text(
                                        when (matchType) {
                                            MatchType.PATTERN_MATCH -> "Ex: bom * dia"
                                            MatchType.REGEX -> "Ex: ^(oi|ol[aá])\\b"
                                            else -> "Ex: oi, olá, bom dia"
                                        }
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("new_pattern_input"),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newPatternInput.isNotBlank()) {
                                        patterns = patterns + newPatternInput.trim()
                                        newPatternInput = ""
                                        errorMessage = null
                                    }
                                },
                                modifier = Modifier.testTag("add_pattern_button")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = "Adicionar")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (patterns.isEmpty()) {
                            Text(
                                text = "Nenhum padrão adicionado ainda.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                patterns.forEach { pattern ->
                                    InputChip(
                                        selected = false,
                                        onClick = {},
                                        label = { Text(pattern) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { patterns = patterns - pattern },
                                                modifier = Modifier.size(16.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remover padrão"
                                                )
                                            }
                                        },
                                        colors = InputChipDefaults.inputChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (matchType == MatchType.ALL) {
                                "O modo \"Todos\" responde automaticamente a qualquer mensagem recebida sem precisar de padrões específicos."
                            } else {
                                "O modo \"Mensagem de boas-vindas\" é ativado como saudação padrão."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Response Mode & Configuration Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Tipo de Resposta",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Escolha se o bot responde com texto fixo, menu interativo, fluxo de código ou com IA ao ativar o gatilho:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = responseType == "TEXT",
                            onClick = { responseType = "TEXT" },
                            label = { Text("💬 Texto", fontSize = 11.sp) },
                            modifier = Modifier.testTag("response_type_text")
                        )
                        FilterChip(
                            selected = responseType == "MENU",
                            onClick = { responseType = "MENU" },
                            label = { Text("📋 Menu", fontSize = 11.sp) },
                            modifier = Modifier.testTag("response_type_menu")
                        )
                        FilterChip(
                            selected = responseType == "FLOW",
                            onClick = {
                                responseType = "FLOW"
                                connectToSpreadsheet = true
                                val defaultFlowTemplate = com.example.domain.model.DefaultRulesTemplate.ENTRAR_NW_DEFAULT_TEMPLATE
                                if (responseText.isBlank() || responseText == "Fluxo interativo de consulta de código") {
                                    responseText = defaultFlowTemplate
                                    responseTextFieldValue = TextFieldValue(text = defaultFlowTemplate, selection = TextRange(defaultFlowTemplate.length))
                                }
                            },
                            label = { Text("🔑 Entrar NW", fontSize = 11.sp) },
                            modifier = Modifier.testTag("response_type_flow")
                        )
                        FilterChip(
                            selected = responseType == "AI",
                            onClick = { responseType = "AI" },
                            label = { Text("✨ IA (Gemini)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("response_type_ai")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (responseType == "FLOW") {
                        val insertVariable: (String) -> Unit = insertVariableAtCursor

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "🔑 Fluxo Interativo de Consulta de Código (Entrar NW / Planilha)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Quando ativada, esta regra valida o remetente na Coluna D da planilha, exibe o menu (1-Para mim / 2-Para outra pessoa) e responde com a mensagem abaixo totalmente personalizada.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Modelo da Resposta do Código",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Toque nos chips abaixo para inserir variáveis dinâmicas:",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        viewModel.resetAiAssistState()
                                        showAiAssistDialog = true
                                    },
                                    modifier = Modifier.testTag("ai_assist_flow_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("IA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                TextButton(
                                    onClick = {
                                        val tpl = com.example.domain.model.DefaultRulesTemplate.ENTRAR_NW_DEFAULT_TEMPLATE
                                        responseText = tpl
                                        responseTextFieldValue = TextFieldValue(text = tpl, selection = TextRange(tpl.length))
                                    },
                                    modifier = Modifier.testTag("restore_default_template_button")
                                ) {
                                    Text("Restaurar Padrão", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val flowVariables = listOf(
                            Pair("Primeiro Nome", "#Primeiro_Nome"),
                            Pair("ID Congregação", "#Congregacao_ID"),
                            Pair("PIN Congregação", "#PIN_Congregacao"),
                            Pair("PIN Membro", "#PIN"),
                            Pair("Sobrenome", "#Sobrenome"),
                            Pair("Telefone", "#Telefone")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            flowVariables.forEach { (lbl, tag) ->
                                AssistChip(
                                    onClick = { insertVariable(tag) },
                                    label = {
                                        Column {
                                            Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                tag,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("var_chip_$tag")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = responseTextFieldValue,
                            onValueChange = {
                                responseTextFieldValue = it
                                responseText = it.text
                                errorMessage = null
                            },
                            placeholder = { Text("Digite o modelo de resposta...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("flow_response_input")
                        )
                    } else if (responseType == "TEXT") {
                        val insertVariable: (String) -> Unit = insertVariableAtCursor

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Resposta Automática",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Toque nos botões abaixo para inserir variáveis na mensagem:",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AssistChip(
                                onClick = {
                                    viewModel.resetAiAssistState()
                                    showAiAssistDialog = true
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Ajudar com IA",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                modifier = Modifier.testTag("ai_assist_rule_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Horizontal Category Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Todas", "Contato", "Data", "Hora", "Outros").forEach { category ->
                                FilterChip(
                                    selected = selectedVariableCategory == category,
                                    onClick = { selectedVariableCategory = category },
                                    label = { Text(category, fontSize = 11.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Horizontal Scrollable List of Variable Chips
                        val currentCategoryVariables = remember(selectedVariableCategory) {
                            if (selectedVariableCategory == "Todas") {
                                VariableResolver.supportedVariables
                            } else {
                                VariableResolver.supportedVariables.filter {
                                    it.category.equals(selectedVariableCategory, ignoreCase = true)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            currentCategoryVariables.forEach { v ->
                                AssistChip(
                                    onClick = { insertVariable(v.tag) },
                                    label = {
                                        Column {
                                            Text(v.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                v.tag,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("var_chip_${v.tag}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = responseTextFieldValue,
                            onValueChange = {
                                responseTextFieldValue = it
                                responseText = it.text
                                errorMessage = null
                            },
                            placeholder = { Text("Ex: Olá #Primeiro_Nome! Como posso ajudar?") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .testTag("rule_response_input")
                        )
                    } else if (responseType == "AI") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "✨ Resposta Dinâmica com IA (Apenas com Gatilho)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "A IA (Gemini) só será acionada quando uma mensagem ativar os padrões/gatilhos desta regra. Escreva abaixo as instruções do que ela deve responder (opcional).",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 16.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Instruções da IA neste gatilho (opcional)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = {
                                    viewModel.resetAiAssistState()
                                    showAiAssistDialog = true
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Ajudar com IA",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                modifier = Modifier.testTag("ai_assist_rule_prompt_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = responseTextFieldValue,
                            onValueChange = {
                                responseTextFieldValue = it
                                responseText = it.text
                                errorMessage = null
                            },
                            placeholder = {
                                Text("Ex: Cumprimente #Primeiro_Nome pelo nome, explique nossos valores e pergunte como pode ajudar.")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .testTag("rule_ai_instruction_input")
                        )
                    } else {
                        // VISUAL TREE MENU BUILDER
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(560.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF4F6F8))
                        ) {
                            com.example.ui.components.VisualMenuTreeEditor(
                                rootMenu = menuDefinition,
                                onMenuChanged = { updatedMenu ->
                                    menuDefinition = updatedMenu
                                    errorMessage = null
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = menuDefinition.invalidOptionMessage,
                            onValueChange = { menuDefinition = menuDefinition.copy(invalidOptionMessage = it) },
                            label = { Text("Aviso de Opção Inválida") },
                            placeholder = { Text("Ex: ⚠️ Opção inválida! Digite o número da opção.") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("menu_invalid_msg_input")
                        )
                    }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Live WhatsApp Preview
                        val livePreviewText = when {
                            responseType.equals("MENU", ignoreCase = true) -> {
                                menuDefinition.formatForWhatsApp().ifBlank { "Nenhuma opção de menu configurada." }
                            }
                            responseType.equals("FLOW", ignoreCase = true) -> {
                                responseText.ifBlank { com.example.domain.model.DefaultRulesTemplate.ENTRAR_NW_DEFAULT_TEMPLATE }
                            }
                            responseType.equals("AI", ignoreCase = true) -> {
                                val hint = responseText.trim()
                                if (hint.isNotBlank()) {
                                    "✨ A IA responderá dinamicamente ao gatilho seguindo estas instruções:\n\"$hint\""
                                } else {
                                    "✨ A IA responderá dinamicamente ao gatilho usando suas instruções gerais e contexto da conversa."
                                }
                            }
                            else -> {
                                responseText.ifBlank { "Digite uma mensagem de resposta..." }
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "📱 Pré-visualização no WhatsApp:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = livePreviewText,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

            // Delay Config
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Atraso da Resposta",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Simula o tempo de digitação humana antes de enviar.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = delayMin.toString(),
                            onValueChange = { delayMin = it.toIntOrNull() ?: 0 },
                            label = { Text("Mínimo (seg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("delay_min_input")
                        )
                        OutlinedTextField(
                            value = delayMax.toString(),
                            onValueChange = { delayMax = it.toIntOrNull() ?: 0 },
                            label = { Text("Máximo (seg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("delay_max_input")
                        )
                    }
                }
            }

            // 1. Responder a (Indivíduos, Grupos, Ambos)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Responder a",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { recipientTarget = "INDIVIDUALS" }
                                .padding(end = 8.dp)
                        ) {
                            RadioButton(
                                selected = recipientTarget == "INDIVIDUALS",
                                onClick = { recipientTarget = "INDIVIDUALS" }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Indivíduos", fontSize = 14.sp)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { recipientTarget = "GROUPS" }
                                .padding(end = 8.dp)
                        ) {
                            RadioButton(
                                selected = recipientTarget == "GROUPS",
                                onClick = { recipientTarget = "GROUPS" }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Grupos", fontSize = 14.sp)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { recipientTarget = "BOTH" }
                        ) {
                            RadioButton(
                                selected = recipientTarget == "BOTH",
                                onClick = { recipientTarget = "BOTH" }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Ambos", fontSize = 14.sp)
                        }
                    }
                }
            }

            // 2. Nome de contatos ou grupos específicos
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Nome de contatos ou grupos específicos",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { specificContactsType = "CONTAINS" }
                                .padding(end = 16.dp)
                        ) {
                            RadioButton(
                                selected = specificContactsType == "CONTAINS",
                                onClick = { specificContactsType = "CONTAINS" }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Contém", fontSize = 14.sp)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { specificContactsType = "EQUALS" }
                        ) {
                            RadioButton(
                                selected = specificContactsType == "EQUALS",
                                onClick = { specificContactsType = "EQUALS" }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Igual a", fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = specificContacts,
                        onValueChange = { specificContacts = it },
                        placeholder = { Text("Separados por vírgulas (,)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("specific_contacts_input"),
                        singleLine = true
                    )
                }
            }

            // 3. Ignorar nomes de contatos ou grupos
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Ignorar nomes de contatos ou grupos",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { ignoredContactsType = "CONTAINS" }
                                .padding(end = 16.dp)
                        ) {
                            RadioButton(
                                selected = ignoredContactsType == "CONTAINS",
                                onClick = { ignoredContactsType = "CONTAINS" }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Contém", fontSize = 14.sp)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { ignoredContactsType = "EQUALS" }
                        ) {
                            RadioButton(
                                selected = ignoredContactsType == "EQUALS",
                                onClick = { ignoredContactsType = "EQUALS" }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Igual a", fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = ignoredContacts,
                        onValueChange = { ignoredContacts = it },
                        placeholder = { Text("Separados por vírgulas (,)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ignored_contacts_input"),
                        singleLine = true
                    )
                }
            }

            // 4. Resposta com planilha (Conectar à planilha)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Resposta com planilha",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { connectToSpreadsheet = !connectToSpreadsheet },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = connectToSpreadsheet,
                            onCheckedChange = { connectToSpreadsheet = it }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Conectar à planilha",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (connectToSpreadsheet) {
                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "📊 Como conectar sua Planilha Google",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "1. No Google Sheets, clique em Compartilhar e mude o acesso para 'Qualquer pessoa com o link pode ver'.\n2. Cole o link da planilha no campo abaixo.\n3. Certifique-se de que a planilha possui as colunas de 'Sobrenome', 'Primeiro nome' e 'PIN'.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = spreadsheetUrl,
                            onValueChange = { spreadsheetUrl = it },
                            label = { Text("URL da Planilha Google ou CSV") },
                            placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("spreadsheet_url_input"),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mapeamento de Busca e Respostas:",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "✨ Detectar Automático",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { autoDetectColumns(availableHeaders) }
                            )
                        }

                        Text(
                            text = "Configure uma ou mais colunas de busca com suas respectivas colunas de resultado.",
                            fontSize = 11.sp,
                            color = Color(0xFF667781)
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Dynamic List of Search & Result Mappings
                        spreadsheetMappings.forEachIndexed { index, mapping ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Opção de Busca #${index + 1}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (spreadsheetMappings.size > 1) {
                                            IconButton(
                                                onClick = {
                                                    val updated = spreadsheetMappings.toMutableList()
                                                    updated.removeAt(index)
                                                    spreadsheetMappings = updated
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remover opção de busca",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = mapping.searchColumn,
                                            onValueChange = { newVal ->
                                                val updated = spreadsheetMappings.toMutableList()
                                                updated[index] = mapping.copy(searchColumn = newVal)
                                                spreadsheetMappings = updated
                                            },
                                            label = { Text("Coluna de Busca", fontSize = 11.sp) },
                                            placeholder = { Text("Ex: B ou A, Nome") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = mapping.resultColumns,
                                            onValueChange = { newVal ->
                                                val updated = spreadsheetMappings.toMutableList()
                                                updated[index] = mapping.copy(resultColumns = newVal)
                                                spreadsheetMappings = updated
                                            },
                                            label = { Text("Coluna(s) Resultado", fontSize = 11.sp) },
                                            placeholder = { Text("Ex: C e B ou B") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1.3f)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Button to add another lookup option
                        OutlinedButton(
                            onClick = {
                                spreadsheetMappings = spreadsheetMappings + com.example.domain.spreadsheet.SpreadsheetMapping("A", "B")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+ Adicionar Outra Opção de Busca e Resposta", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Quick preset button matching the user's example
                        AssistChip(
                            onClick = {
                                spreadsheetMappings = listOf(
                                    com.example.domain.spreadsheet.SpreadsheetMapping("B", "C, B"),
                                    com.example.domain.spreadsheet.SpreadsheetMapping("A", "B")
                                )
                            },
                            label = { Text("💡 Exemplo: Busca B (Res: C e B) + Busca A (Res: B)", fontSize = 11.sp) }
                        )

                        if (availableHeaders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Colunas detectadas: ${availableHeaders.joinToString(", ")}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Variáveis disponíveis da planilha para a resposta:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "#Resultado" to "Resultado da Busca",
                                "#Resultado_1" to "1º Resultado",
                                "#Resultado_2" to "2º Resultado",
                                "#Coluna_A" to "Coluna A",
                                "#Coluna_B" to "Coluna B",
                                "#Coluna_C" to "Coluna C",
                                "#PIN" to "PIN Individual",
                                "#Congregacao_ID" to "ID Congregação",
                                "#PIN_Congregacao" to "PIN Congregação",
                                "#Primeiro_Nome" to "Primeiro Nome",
                                "#Sobrenome" to "Sobrenome"
                            ).forEach { (tag, label) ->
                                AssistChip(
                                    onClick = {
                                        insertVariableAtCursor(tag)
                                    },
                                    label = { Text(label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            // Priority
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Prioridade",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${priority.roundToInt()}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Quanto maior o número, antes a regra é avaliada.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = priority,
                        onValueChange = { priority = it },
                        valueRange = 1f..100f,
                        steps = 98,
                        modifier = Modifier.testTag("priority_slider")
                    )
                }
            }

            // Specific Schedule
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Horário de Funcionamento",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Limitar resposta a uma faixa de horário",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = scheduleEnabled,
                            onCheckedChange = { scheduleEnabled = it }
                        )
                    }

                    if (scheduleEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = startTime,
                                onValueChange = { startTime = it },
                                label = { Text("Início (HH:mm)") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endTime,
                                onValueChange = { endTime = it },
                                label = { Text("Fim (HH:mm)") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Save Button
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMessage = "Por favor, insira um nome para a regra."
                        return@Button
                    }
                    if (matchType.requiresPatterns && patterns.isEmpty()) {
                        errorMessage = "Por favor, adicione ao menos um padrão de correspondência."
                        return@Button
                    }

                    if (responseType == "MENU") {
                        if (menuDefinition.options.isEmpty()) {
                            errorMessage = "Por favor, adicione ao menos uma opção ao menu."
                            return@Button
                        }
                    } else if (responseType != "AI") {
                        if (responseText.isBlank() && !connectToSpreadsheet) {
                            errorMessage = "Por favor, insira o texto de resposta."
                            return@Button
                        }
                    }

                    fun sanitizeMenuDefinition(def: MenuDefinition): MenuDefinition {
                        val sanitizedOptions = def.options.mapIndexed { idx, opt ->
                            val effectiveTitle = opt.title.trim().ifBlank {
                                opt.description.trim().ifBlank { "Opção ${idx + 1}" }
                            }
                            val effectiveDesc = opt.description.trim()
                            val sanitizedSubMenu = if (opt.subMenu != null) {
                                sanitizeMenuDefinition(opt.subMenu)
                            } else {
                                null
                            }
                            val effectiveResponse = if (sanitizedSubMenu != null && opt.responseText.isBlank()) {
                                ""
                            } else {
                                opt.responseText.trim().ifBlank {
                                    if (effectiveDesc.isNotBlank()) effectiveDesc else "Você selecionou: $effectiveTitle"
                                }
                            }
                            val effectiveNumber = when {
                                opt.isBackOption() -> "0"
                                opt.number.isNotBlank() -> opt.number.trim()
                                else -> (idx + 1).toString()
                            }
                            opt.copy(
                                number = effectiveNumber,
                                title = effectiveTitle,
                                description = effectiveDesc,
                                responseText = effectiveResponse,
                                subMenu = sanitizedSubMenu
                            )
                        }
                        return def.copy(
                            header = def.header.trim().ifBlank { "Menu de Opções" },
                            footer = def.footer.trim().ifBlank { "Escolha uma opção digitando o número:" },
                            invalidOptionMessage = def.invalidOptionMessage.trim().ifBlank { "⚠️ Opção inválida! Por favor, digite o número da opção." },
                            options = sanitizedOptions
                        )
                    }

                    val (finalResponseText, finalMenuData) = if (responseType == "MENU") {
                        val sanitized = sanitizeMenuDefinition(menuDefinition)
                        Pair(sanitized.formatForWhatsApp(), sanitized.toJson())
                    } else {
                        Pair(responseText.trim(), "")
                    }

                    val applyToPriv = recipientTarget == "INDIVIDUALS" || recipientTarget == "BOTH"
                    val applyToGrp = recipientTarget == "GROUPS" || recipientTarget == "BOTH"

                    val updatedRule = (editingRule ?: AutomationRule(name = name, responseText = finalResponseText)).copy(
                        name = name.trim(),
                        matchType = matchType,
                        patterns = patterns,
                        responseType = responseType,
                        responseText = finalResponseText,
                        menuData = finalMenuData,
                        delayMin = delayMin.coerceAtLeast(0),
                        delayMax = delayMax.coerceAtLeast(delayMin),
                        recipientTarget = recipientTarget,
                        applyToPrivate = applyToPriv,
                        applyToGroups = applyToGrp,
                        specificContactsType = specificContactsType,
                        specificContacts = specificContacts.trim(),
                        ignoredContactsType = ignoredContactsType,
                        ignoredContacts = ignoredContacts.trim(),
                        connectToSpreadsheet = connectToSpreadsheet,
                        spreadsheetUrl = spreadsheetUrl.trim(),
                        spreadsheetIdColumn = if (connectToSpreadsheet) com.example.domain.spreadsheet.SpreadsheetLookupService.encodeMappings(spreadsheetMappings) else "",
                        spreadsheetResultColumn = if (connectToSpreadsheet) spreadsheetMappings.joinToString(" | ") { it.resultColumns } else "",
                        priority = priority.roundToInt(),
                        scheduleEnabled = scheduleEnabled,
                        startTime = if (scheduleEnabled) startTime.trim() else null,
                        endTime = if (scheduleEnabled) endTime.trim() else null,
                        updatedAt = System.currentTimeMillis()
                    )

                    viewModel.saveRule(updatedRule) {
                        onNavigateBack()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_rule_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "SALVAR REGRA",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        if (showAiAssistDialog) {
            com.example.ui.components.AiRuleAssistDialog(
                ruleName = name,
                currentResponseText = responseText,
                patterns = patterns,
                aiState = aiAssistState,
                onGenerate = { action, instruction ->
                    viewModel.assistRuleReply(
                        action = action,
                        userInstruction = instruction,
                        currentResponseText = responseText,
                        ruleName = name,
                        patterns = patterns
                    )
                },
                onApplyText = { generated ->
                    responseText = generated
                    responseTextFieldValue = TextFieldValue(
                        text = generated,
                        selection = TextRange(generated.length)
                    )
                    errorMessage = null
                    showAiAssistDialog = false
                    viewModel.resetAiAssistState()
                },
                onDismiss = {
                    showAiAssistDialog = false
                    viewModel.resetAiAssistState()
                }
            )
        }
    }
}
