package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ai.AiAssistantSettings
import com.example.domain.ai.AiTone
import com.example.domain.ai.AiUiState
import com.example.domain.spreadsheet.KnowledgeSpreadsheetStatus
import com.example.domain.spreadsheet.SpreadsheetLookupService
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAssistantSettingsCard(
    settings: AiAssistantSettings,
    spreadsheetStatuses: Map<String, KnowledgeSpreadsheetStatus> = emptyMap(),
    isVerifyingSpreadsheets: Boolean = false,
    onVerifySpreadsheets: (List<String>) -> Unit = {},
    onSaveSettings: (AiAssistantSettings) -> Unit,
    onOpenTestDialog: (draftSettings: AiAssistantSettings) -> Unit
) {
    var aiTriggersEnabled by remember(settings.aiTriggersEnabled) { mutableStateOf(settings.aiTriggersEnabled) }
    var enhanceTextRulesWithAi by remember(settings.enhanceTextRulesWithAi) { mutableStateOf(settings.enhanceTextRulesWithAi) }
    var autoReplyOnNoMatch by remember(settings.autoReplyOnNoMatch) { mutableStateOf(settings.autoReplyOnNoMatch) }
    var includeRulesContext by remember(settings.includeRulesContext) { mutableStateOf(settings.includeRulesContext) }
    var replyInGroups by remember(settings.replyInGroups) { mutableStateOf(settings.replyInGroups) }
    var addAiSignature by remember(settings.addAiSignature) { mutableStateOf(settings.addAiSignature) }
    var selectedTone by remember(settings.tone) { mutableStateOf(settings.tone) }
    var systemPrompt by remember(settings.systemPrompt) { mutableStateOf(settings.systemPrompt) }
    var spreadsheetUrls by remember(settings.knowledgeSpreadsheetUrls) {
        mutableStateOf(settings.knowledgeSpreadsheetUrls)
    }
    var newSpreadsheetInput by remember { mutableStateOf("") }

    // Identidade personalizável
    var assistantName by remember(settings.assistantName) { mutableStateOf(settings.assistantName) }
    var ownerName by remember(settings.ownerName) { mutableStateOf(settings.ownerName) }

    // Saudação no primeiro contato
    var greetingEnabled by remember(settings.greetingEnabled) { mutableStateOf(settings.greetingEnabled) }
    var greetOnlyOnFirstContact by remember(settings.greetOnlyOnFirstContact) { mutableStateOf(settings.greetOnlyOnFirstContact) }
    var greetingInactivityHoursText by remember(settings.greetingInactivityHours) {
        mutableStateOf(settings.greetingInactivityHours.toString())
    }
    var greetingTemplate by remember(settings.greetingTemplate) { mutableStateOf(settings.greetingTemplate) }

    // Transferência para atendimento humano
    var handoffEnabled by remember(settings.handoffEnabled) { mutableStateOf(settings.handoffEnabled) }
    var handoffNotifyOnTransfer by remember(settings.handoffNotifyOnTransfer) { mutableStateOf(settings.handoffNotifyOnTransfer) }
    var handoffAutoResumeHoursText by remember(settings.handoffAutoResumeHours) {
        mutableStateOf(settings.handoffAutoResumeHours.toString())
    }
    var handoffMessage by remember(settings.handoffMessage) { mutableStateOf(settings.handoffMessage) }
    var handoffKeywordsText by remember(settings.handoffHumanKeywords) {
        mutableStateOf(settings.handoffHumanKeywords.joinToString("\n"))
    }

    fun mergePendingSpreadsheets(): List<String> {
        val pending = newSpreadsheetInput
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return (spreadsheetUrls + pending).distinct()
    }

    fun buildCurrentSettings(sheets: List<String> = mergePendingSpreadsheets()): AiAssistantSettings {
        val parsedKeywords = handoffKeywordsText
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        return AiAssistantSettings(
            aiTriggersEnabled = aiTriggersEnabled,
            enhanceTextRulesWithAi = enhanceTextRulesWithAi,
            autoReplyOnNoMatch = autoReplyOnNoMatch,
            includeRulesContext = includeRulesContext,
            replyInGroups = replyInGroups,
            tone = selectedTone,
            systemPrompt = systemPrompt.ifBlank { AiAssistantSettings.DEFAULT_SYSTEM_PROMPT },
            addAiSignature = addAiSignature,
            knowledgeSpreadsheetUrls = sheets,
            assistantName = assistantName.trim().ifBlank { AiAssistantSettings.DEFAULT_ASSISTANT_NAME },
            ownerName = ownerName.trim().ifBlank { AiAssistantSettings.DEFAULT_OWNER_NAME },
            greetingEnabled = greetingEnabled,
            greetingTemplate = greetingTemplate.ifBlank { AiAssistantSettings.DEFAULT_GREETING_TEMPLATE },
            greetOnlyOnFirstContact = greetOnlyOnFirstContact,
            greetingInactivityHours = (greetingInactivityHoursText.toIntOrNull() ?: 24).coerceIn(1, 720),
            handoffEnabled = handoffEnabled,
            handoffMessage = handoffMessage.ifBlank { AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE },
            handoffHumanKeywords = parsedKeywords,
            handoffAutoResumeHours = (handoffAutoResumeHoursText.toIntOrNull() ?: 24).coerceIn(1, 720),
            handoffNotifyOnTransfer = handoffNotifyOnTransfer
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_assistant_settings_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Assistente IA nas Respostas (Gemini)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "A IA responde apenas quando um gatilho configurado for ativado (ou ajuda na redação de regras e conversas).",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ativar IA nas regras com gatilho",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Permite que regras do tipo ✨ IA respondam automaticamente quando o gatilho corresponder.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = aiTriggersEnabled,
                    onCheckedChange = { checked ->
                        aiTriggersEnabled = checked
                        onSaveSettings(buildCurrentSettings().copy(aiTriggersEnabled = checked))
                    },
                    modifier = Modifier.testTag("ai_triggers_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = StatusGreen
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Adaptar respostas de Texto com IA",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Personaliza o texto das regras comuns com IA mantendo dados e links intactos.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enhanceTextRulesWithAi,
                    onCheckedChange = { enhanceTextRulesWithAi = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Responder também mensagens sem gatilho",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Desativado por padrão: ative apenas se quiser respostas da IA mesmo sem regra correspondente.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoReplyOnNoMatch,
                    onCheckedChange = { autoReplyOnNoMatch = it },
                    modifier = Modifier.testTag("ai_auto_reply_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Usar regras ativas como contexto",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Permite que a IA consulte links e informações das suas regras.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = includeRulesContext,
                    onCheckedChange = { includeRulesContext = it }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Responder com IA em grupos",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Por padrão responde apenas em conversas individuais.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = replyInGroups,
                    onCheckedChange = { replyInGroups = it }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Assinatura discreta de IA",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Adiciona \"✨ Resposta assistida por IA\" ao final.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = addAiSignature,
                    onCheckedChange = { addAiSignature = it }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Identidade da Assistente e Responsável
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Identidade e Nomes Personalizáveis",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Usados automaticamente na saudação e nas mensagens de transferência via variáveis #Nome_Assistente e #Nome_Responsavel.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = assistantName,
                            onValueChange = { assistantName = it },
                            label = { Text("Nome da assistente") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_assistant_name_input")
                        )
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text("Nome do responsável") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_owner_name_input")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Saudação no Primeiro Contato
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WavingHand,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Saudação no Primeiro Contato",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enviar saudação automática", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "Adiciona uma apresentação amigável antes da 1ª resposta da IA em chats individuais.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = greetingEnabled,
                            onCheckedChange = { greetingEnabled = it },
                            modifier = Modifier.testTag("ai_greeting_enabled_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Apenas no 1º contato / após inatividade", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "Evita repetir a saudação em mensagens seguidas da mesma conversa.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = greetOnlyOnFirstContact,
                            onCheckedChange = { greetOnlyOnFirstContact = it },
                            modifier = Modifier.testTag("ai_greeting_first_contact_switch")
                        )
                    }

                    OutlinedTextField(
                        value = greetingInactivityHoursText,
                        onValueChange = { greetingInactivityHoursText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Reenviar saudação após (horas sem contato)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_greeting_inactivity_hours_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Texto da saudação:",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        TextButton(
                            onClick = { greetingTemplate = AiAssistantSettings.DEFAULT_GREETING_TEMPLATE }
                        ) {
                            Text("Restaurar padrão", fontSize = 11.sp)
                        }
                    }

                    OutlinedTextField(
                        value = greetingTemplate,
                        onValueChange = { greetingTemplate = it },
                        minLines = 3,
                        maxLines = 5,
                        supportingText = {
                            Text(
                                "Variáveis: #Primeiro_Nome, #Nome_Assistente, #Nome_Responsavel",
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_greeting_template_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Transferência para Atendimento Humano
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SupportAgent,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Transferência para Atendimento Humano",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Transferir quando não souber ou pedirem", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "Avisa a pessoa, pausa o bot nessa conversa e alerta você para assumir.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = handoffEnabled,
                            onCheckedChange = { handoffEnabled = it },
                            modifier = Modifier.testTag("ai_handoff_enabled_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notificar no celular ao transferir", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "Exibe alerta com o nome da pessoa e trecho da mensagem.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = handoffNotifyOnTransfer,
                            onCheckedChange = { handoffNotifyOnTransfer = it },
                            modifier = Modifier.testTag("ai_handoff_notify_switch")
                        )
                    }

                    OutlinedTextField(
                        value = handoffAutoResumeHoursText,
                        onValueChange = { handoffAutoResumeHoursText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Retomar bot automaticamente após (horas)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_handoff_auto_resume_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mensagem ao transferir:",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        TextButton(
                            onClick = { handoffMessage = AiAssistantSettings.DEFAULT_HANDOFF_MESSAGE }
                        ) {
                            Text("Restaurar padrão", fontSize = 11.sp)
                        }
                    }

                    OutlinedTextField(
                        value = handoffMessage,
                        onValueChange = { handoffMessage = it },
                        minLines = 2,
                        maxLines = 4,
                        supportingText = {
                            Text(
                                "Use #Nome_Responsavel para incluir o nome do responsável.",
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_handoff_message_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Frases que acionam atendimento humano (1 por linha):",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                handoffKeywordsText = AiAssistantSettings.DEFAULT_HANDOFF_KEYWORDS.joinToString("\n")
                            }
                        ) {
                            Text("Restaurar padrão", fontSize = 11.sp)
                        }
                    }

                    OutlinedTextField(
                        value = handoffKeywordsText,
                        onValueChange = { handoffKeywordsText = it },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_handoff_keywords_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Planilhas com as Respostas Principais (1 ou mais)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TableChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Planilhas com as Respostas Principais",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Adicione uma ou mais planilhas (Google Sheets público ou CSV) para a IA consultar as respostas principais.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    if (spreadsheetUrls.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            spreadsheetUrls.forEachIndexed { index, url ->
                                val status = spreadsheetStatuses[url]
                                val displayName = status?.name?.takeIf { it.isNotBlank() }
                                    ?: SpreadsheetLookupService.getCachedSpreadsheetName(url)?.takeIf { it.isNotBlank() }
                                    ?: "Planilha ${index + 1}"
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = displayName,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = url,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val updated = spreadsheetUrls.filterIndexed { i, _ -> i != index }
                                                    spreadsheetUrls = updated
                                                    onSaveSettings(buildCurrentSettings(updated))
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("remove_ai_spreadsheet_$index")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remover $displayName",
                                                    tint = StatusRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        if (status != null) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (status.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = if (status.success) StatusGreen else StatusRed,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (status.success) {
                                                        val colsPreview = status.headers.take(4).joinToString(", ")
                                                        "${status.rowCount} linhas carregadas" + if (colsPreview.isNotBlank()) " ($colsPreview)" else ""
                                                    } else {
                                                        status.errorMessage ?: "Erro ao acessar planilha"
                                                    },
                                                    fontSize = 11.sp,
                                                    color = if (status.success) StatusGreen else StatusRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = newSpreadsheetInput,
                        onValueChange = { newSpreadsheetInput = it },
                        label = { Text("Link da planilha (Google Sheets ou CSV)") },
                        placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                        supportingText = {
                            Text(
                                text = "Você pode adicionar várias planilhas (uma por vez ou colando uma por linha). No Google Sheets, deixe como 'Qualquer pessoa com o link pode ver'.",
                                fontSize = 11.sp
                            )
                        },
                        minLines = 1,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_spreadsheet_url_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val updated = mergePendingSpreadsheets()
                                spreadsheetUrls = updated
                                newSpreadsheetInput = ""
                                onSaveSettings(buildCurrentSettings(updated))
                                onVerifySpreadsheets(updated)
                            },
                            enabled = newSpreadsheetInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("add_ai_spreadsheet_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ADICIONAR", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        val effectiveAll = mergePendingSpreadsheets()
                        OutlinedButton(
                            onClick = {
                                if (newSpreadsheetInput.isNotBlank()) {
                                    spreadsheetUrls = effectiveAll
                                    newSpreadsheetInput = ""
                                    onSaveSettings(buildCurrentSettings(effectiveAll))
                                }
                                onVerifySpreadsheets(effectiveAll)
                            },
                            enabled = !isVerifyingSpreadsheets && effectiveAll.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("verify_ai_spreadsheets_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isVerifyingSpreadsheets) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("LENDO...", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("VERIFICAR", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Tom das Respostas:",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AiTone.entries.forEach { tone ->
                    FilterChip(
                        selected = selectedTone == tone,
                        onClick = { selectedTone = tone },
                        label = { Text(tone.label, fontSize = 11.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Instruções / Contexto da IA:",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                TextButton(
                    onClick = { systemPrompt = AiAssistantSettings.DEFAULT_SYSTEM_PROMPT }
                ) {
                    Text("Restaurar padrão", fontSize = 11.sp)
                }
            }

            OutlinedTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                placeholder = { Text("Descreva como a IA deve responder seus contatos...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_system_prompt_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val mergedSheets = mergePendingSpreadsheets()
                        spreadsheetUrls = mergedSheets
                        newSpreadsheetInput = ""
                        onSaveSettings(buildCurrentSettings(mergedSheets))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("save_ai_settings_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("SALVAR IA", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = {
                        val mergedSheets = mergePendingSpreadsheets()
                        onOpenTestDialog(buildCurrentSettings(mergedSheets))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("test_ai_settings_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("TESTAR IA", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun AiTestDialog(
    aiTestState: AiUiState,
    onRunTest: (sampleMessage: String, sampleSenderName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var sampleSenderName by remember { mutableStateOf("Maria Silva") }
    var sampleMessage by remember { mutableStateOf("Olá! Qual o horário da reunião de hoje?") }

    val outputText = when (aiTestState) {
        is AiUiState.Streaming -> aiTestState.text
        is AiUiState.Success -> aiTestState.text
        else -> ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Testar Resposta da IA",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Simule uma mensagem recebida para ver como a IA Gemini responderá usando o nome da pessoa, suas instruções, regras e planilhas:",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = sampleSenderName,
                    onValueChange = { sampleSenderName = it },
                    label = { Text("Nome da pessoa (teste)") },
                    placeholder = { Text("Ex: Maria Silva") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_test_sender_input")
                )

                OutlinedTextField(
                    value = sampleMessage,
                    onValueChange = { sampleMessage = it },
                    label = { Text("Mensagem simulada da pessoa") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_test_message_input")
                )

                Button(
                    onClick = { onRunTest(sampleMessage, sampleSenderName) },
                    enabled = aiTestState !is AiUiState.Loading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (aiTestState is AiUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Consultando Gemini...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GERAR RESPOSTA DE TESTE", fontWeight = FontWeight.Bold)
                    }
                }

                when (aiTestState) {
                    is AiUiState.Streaming, is AiUiState.Success -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (aiTestState is AiUiState.Streaming) "✨ Digitando..." else "✨ Resposta da IA:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = outputText,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }

                    is AiUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = aiTestState.message,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    else -> Unit
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("FECHAR")
            }
        }
    )
}
