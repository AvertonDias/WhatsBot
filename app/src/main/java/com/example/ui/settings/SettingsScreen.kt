package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToAutoReplyWeb: () -> Unit = {},
    onNavigateToMultiDevice: () -> Unit = {},
    onNavigateToAuth: () -> Unit = {},
    onNavigateBack: () -> Unit
) {
    val isAutomationEnabled by viewModel.isAutomationEnabled.collectAsStateWithLifecycle()
    val isLogMessagesEnabled by viewModel.isLogMessagesEnabled.collectAsStateWithLifecycle()
    val isLogRepliesEnabled by viewModel.isLogRepliesEnabled.collectAsStateWithLifecycle()
    val isAudioTranscriptionEnabled by viewModel.isAudioTranscriptionEnabled.collectAsStateWithLifecycle()
    val audioTranscriptionLanguage by viewModel.audioTranscriptionLanguage.collectAsStateWithLifecycle()
    val maxRepliesPerHour by viewModel.maxRepliesPerHour.collectAsStateWithLifecycle()
    val limitWindowMinutes by viewModel.limitWindowMinutes.collectAsStateWithLifecycle()
    val deduplicationSeconds by viewModel.deduplicationSeconds.collectAsStateWithLifecycle()
    val tuyaSettings by viewModel.tuyaSettings.collectAsStateWithLifecycle()
    val batteryStatus by viewModel.batteryStatus.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val inactivitySettings by viewModel.inactivitySettings.collectAsStateWithLifecycle()
    val aiAssistantSettings by viewModel.aiAssistantSettings.collectAsStateWithLifecycle()
    val aiTestState by viewModel.aiTestState.collectAsStateWithLifecycle()
    val spreadsheetStatuses by viewModel.spreadsheetStatuses.collectAsStateWithLifecycle()
    val isVerifyingSpreadsheets by viewModel.isVerifyingSpreadsheets.collectAsStateWithLifecycle()
    var showAiTestDialog by remember { mutableStateOf(false) }
    var draftAiSettingsForTest by remember { mutableStateOf(aiAssistantSettings) }

    var showInactivityConfigDialog by remember { mutableStateOf(false) }
    var inactivityEnabled by remember(inactivitySettings.enabled) { mutableStateOf(inactivitySettings.enabled) }
    var inactivityCheckTime by remember(inactivitySettings.checkTimeMinutes) { mutableStateOf(inactivitySettings.checkTimeMinutes.toString()) }
    var inactivityCheckMsg by remember(inactivitySettings.checkMessage) { mutableStateOf(inactivitySettings.checkMessage) }
    var inactivityCloseTime by remember(inactivitySettings.closeTimeMinutes) { mutableStateOf(inactivitySettings.closeTimeMinutes.toString()) }
    var inactivityCloseMsg by remember(inactivitySettings.closeMessage) { mutableStateOf(inactivitySettings.closeMessage) }

    var tuyaUseBackendProxy by remember(tuyaSettings.useBackendProxy) { mutableStateOf(tuyaSettings.useBackendProxy) }
    var tuyaBackendUrl by remember(tuyaSettings.backendUrl) { mutableStateOf(tuyaSettings.backendUrl) }
    var tuyaBackendAuthToken by remember(tuyaSettings.backendAuthToken) { mutableStateOf(tuyaSettings.backendAuthToken) }
    var tuyaClientId by remember(tuyaSettings.clientId) { mutableStateOf(tuyaSettings.clientId) }
    var tuyaClientSecret by remember(tuyaSettings.clientSecret) { mutableStateOf(tuyaSettings.clientSecret) }
    var tuyaDeviceId by remember(tuyaSettings.deviceId) { mutableStateOf(tuyaSettings.deviceId) }
    var tuyaRegion by remember(tuyaSettings.region) { mutableStateOf(tuyaSettings.region) }
    var tuyaEnableTurnOn by remember(tuyaSettings.enableAutoTurnOn) { mutableStateOf(tuyaSettings.enableAutoTurnOn) }
    var tuyaMinBattery by remember(tuyaSettings.minBatteryLevel) { mutableStateOf(tuyaSettings.minBatteryLevel.toString()) }
    var tuyaEnableTurnOff by remember(tuyaSettings.enableAutoTurnOff) { mutableStateOf(tuyaSettings.enableAutoTurnOff) }
    var tuyaMaxBattery by remember(tuyaSettings.maxBatteryLevel) { mutableStateOf(tuyaSettings.maxBatteryLevel.toString()) }
    var isTestingTuya by remember { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun hasAudioFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    var hasAudioStoragePermission by remember { mutableStateOf(hasAudioFilesPermission()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAudioStoragePermission = hasAudioFilesPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioStoragePermission = granted || hasAudioFilesPermission()
        scope.launch {
            snackbarHostState.showSnackbar(
                if (hasAudioStoragePermission) {
                    "Permissão de leitura dos áudios concedida!"
                } else {
                    "Permissão negada. A transcrição de áudios ficará indisponível."
                }
            )
        }
    }

    fun requestAudioStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appSettingsIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            try {
                context.startActivity(appSettingsIntent)
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (_: Exception) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Não foi possível abrir as configurações de armazenamento do sistema.")
                    }
                }
            }
        } else {
            legacyStoragePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    val exportGoogleDriveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = viewModel.exportBackupToUri(uri)
                if (result.isSuccess) {
                    snackbarHostState.showSnackbar("Backup salvo com sucesso no Google Drive / Arquivo!")
                } else {
                    snackbarHostState.showSnackbar("Erro ao salvar no Google Drive: ${result.exceptionOrNull()?.message}")
                }
            }
        }
    }

    val importGoogleDriveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = viewModel.importBackupFromUri(uri)
                result.onSuccess { count ->
                    snackbarHostState.showSnackbar("$count regras importadas com sucesso do Google Drive!")
                }.onFailure { e ->
                    snackbarHostState.showSnackbar("Erro ao importar do Google Drive: ${e.message ?: "Arquivo inválido"}")
                }
            }
        }
    }

    var showExportDialog by remember { mutableStateOf(false) }
    var exportedJsonText by remember { mutableStateOf("") }

    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var isFirebaseSyncing by remember { mutableStateOf(false) }
    var firebaseSyncFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Configurações",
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
            // Section 0: Conta & Autenticação (Email & Google)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (currentUser != null) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (currentUser?.provider == "google") Color(0xFF4285F4) else Color(0xFF10B981)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = currentUser?.initials ?: "U",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                            }

                            Column {
                                if (currentUser != null) {
                                    Text(
                                        text = currentUser?.displayName ?: "Usuário Conectado",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = currentUser?.email ?: "Sem e-mail",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = if (currentUser?.provider == "google") "🔵 Google" else "✉️ E-mail & Senha",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (currentUser?.provider == "google") Color(0xFF2563EB) else StatusGreen
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Conta do Usuário",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "Não autenticado (Modo Local)",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (currentUser != null) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.signOut()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Desconectado da conta.")
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Sair", fontSize = 12.sp)
                            }
                        } else {
                            Button(
                                onClick = onNavigateToAuth,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("Entrar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (currentUser == null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Cadastre-se ou faça login com Google ou E-mail para sincronizar dados e manter backups seguros na nuvem.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 1: Geral
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Geral",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Automação do Bot", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(text = "Ativa ou pausa o envio de todas as respostas.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isAutomationEnabled,
                            onCheckedChange = { viewModel.setAutomationEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = StatusGreen
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Registrar Mensagens", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(text = "Salva histórico de mensagens recebidas localmente.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isLogMessagesEnabled,
                            onCheckedChange = { viewModel.setLogMessagesEnabled(it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Registrar Respostas", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(text = "Salva respostas disparadas no histórico de conversa.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isLogRepliesEnabled,
                            onCheckedChange = { viewModel.setLogRepliesEnabled(it) }
                        )
                    }
                }
            }

            // Section: Conexão Multi-Device (WhatsApp Web)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Devices,
                            contentDescription = null,
                            tint = Color(0xFF58B763),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Conexão Multi-Device (WhatsApp Web)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Conecte sua conta do WhatsApp por QR Code ou pelo número de telefone (Pairing Code). Transcreva áudios reais de contatos com a IA Gemini e envie respostas automáticas.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onNavigateToMultiDevice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF58B763),
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "GERENCIAR CONEXÃO MULTI-DEVICE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Section: WhatsBot Web (Acesso via Computador)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Computer,
                            contentDescription = null,
                            tint = Color(0xFF58B763),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "WhatsBot Web (Acesso no PC)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Conecte seu computador na mesma rede Wi-Fi para gerenciar regras, criar respostas e testar mensagens diretamente do navegador.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onNavigateToAutoReplyWeb,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF58B763),
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "ABRIR WHATSBOT WEB",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Section: Assistente IA para Respostas (Gemini)
            AiAssistantSettingsCard(
                settings = aiAssistantSettings,
                spreadsheetStatuses = spreadsheetStatuses,
                isVerifyingSpreadsheets = isVerifyingSpreadsheets,
                onVerifySpreadsheets = { urls ->
                    viewModel.verifyAiKnowledgeSpreadsheets(urls)
                },
                onSaveSettings = { triggersEnabled, enhanceText, autoReply, includeRules, replyGroups, tone, prompt, signature, spreadsheetUrls ->
                    viewModel.saveAiAssistantSettings(
                        aiTriggersEnabled = triggersEnabled,
                        enhanceTextRulesWithAi = enhanceText,
                        autoReplyOnNoMatch = autoReply,
                        includeRulesContext = includeRules,
                        replyInGroups = replyGroups,
                        tone = tone,
                        systemPrompt = prompt,
                        addAiSignature = signature,
                        knowledgeSpreadsheetUrls = spreadsheetUrls
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar("Configurações da IA salvas!")
                    }
                },
                onOpenTestDialog = { draft ->
                    draftAiSettingsForTest = draft
                    viewModel.resetAiTestState()
                    showAiTestDialog = true
                }
            )

            // Section 2: Transcrição e Processamento de Áudio (IA)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Transcrição de Áudios e Mensagens de Voz (IA)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Converte automaticamente áudios recebidos em texto para que suas regras de automação (como palavras-chave e RegEx) possam responder com precisão.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Transcrever Áudios Automaticamente", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                text = "Processa mensagens de voz recebidas para fazer correspondência de regras.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isAudioTranscriptionEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.setAudioTranscriptionEnabled(enabled)
                                if (enabled && !hasAudioStoragePermission) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Conceda o acesso aos arquivos abaixo para ler os áudios do WhatsApp.")
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = StatusGreen
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Permissão para leitura local dos áudios (.opus) do WhatsApp
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (hasAudioStoragePermission) {
                                StatusGreen.copy(alpha = 0.12f)
                            } else {
                                Color(0xFFF59E0B).copy(alpha = 0.14f)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasAudioStoragePermission) Icons.Default.CheckCircle else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (hasAudioStoragePermission) StatusGreen else Color(0xFFD97706),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (hasAudioStoragePermission) {
                                        "Acesso aos áudios do WhatsApp concedido"
                                    } else {
                                        "Permissão necessária para ler os áudios"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Text(
                                text = "Usada exclusivamente para ler os arquivos de voz (.opus) recebidos no WhatsApp e transcrevê-los em texto. Se recusar, a transcrição de áudios fica indisponível, mas o bot continua respondendo textos normalmente.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )

                            if (hasAudioStoragePermission) {
                                OutlinedButton(
                                    onClick = { requestAudioStoragePermission() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("grant_all_files_permission_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Gerenciar Permissão de Arquivos",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { requestAudioStoragePermission() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("grant_all_files_permission_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFD97706),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(
                                        text = "Permitir Acesso aos Áudios",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = audioTranscriptionLanguage,
                        onValueChange = { viewModel.setAudioTranscriptionLanguage(it) },
                        label = { Text("Idioma Principal de Transcrição") },
                        supportingText = { Text("Ex: Português (Brasil), Inglês, Espanhol") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Modelo Gemini Multimodal ativo para reconhecimento de fala e transcrição rápida em português.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Section 3: Proteção Anti-Loop & Taxa
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Proteção Anti-Loop e Limites",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Evita loops infinitos de resposta entre bots e spam repetitivo.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = deduplicationSeconds.toString(),
                        onValueChange = { viewModel.setDeduplicationSeconds(it.toIntOrNull() ?: 30) },
                        label = { Text("Janela de Deduplicação (segundos)") },
                        supportingText = { Text("Mensagens idênticas recebidas nesse intervalo são ignoradas.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = maxRepliesPerHour.toString(),
                            onValueChange = { viewModel.setMaxRepliesPerHour(it.toIntOrNull() ?: 5) },
                            label = { Text("Máx. Respostas") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = limitWindowMinutes.toString(),
                            onValueChange = { viewModel.setLimitWindowMinutes(it.toIntOrNull() ?: 60) },
                            label = { Text("Janela (min)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Section: Mensagens de Inatividade do Atendimento
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassBottom,
                            contentDescription = null,
                            tint = Color(0xFF6366F1),
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mensagens por Inatividade",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Lembrete quando a pessoa parar de responder e encerramento automático.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = inactivitySettings.enabled,
                            onCheckedChange = { isChecked ->
                                inactivityEnabled = isChecked
                                viewModel.saveInactivitySettings(
                                    enabled = isChecked,
                                    checkTimeMinutes = inactivityCheckTime.toIntOrNull() ?: 2,
                                    checkMessage = inactivityCheckMsg,
                                    closeTimeMinutes = inactivityCloseTime.toIntOrNull() ?: 3,
                                    closeMessage = inactivityCloseMsg
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF6366F1)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Resumo das configurações atuais de inatividade
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = Color(0xFF6366F1),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "1º Aviso (Ainda está aí?):",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "${inactivitySettings.checkTimeMinutes} min sem resposta",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6366F1)
                                )
                            }
                            Text(
                                text = "\"${inactivitySettings.checkMessage.replace("\n", " ").take(65)}${if (inactivitySettings.checkMessage.length > 65) "..." else ""}\"",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 22.dp, top = 2.dp, bottom = 8.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.HourglassTop,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "2º Aviso (Chat Encerrado):",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "+${inactivitySettings.closeTimeMinutes} min (${inactivitySettings.totalCloseMinutes} min total)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444)
                                )
                            }
                            Text(
                                text = "\"${inactivitySettings.closeMessage.replace("\n", " ").take(65)}${if (inactivitySettings.closeMessage.length > 65) "..." else ""}\"",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 22.dp, top = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            inactivityEnabled = inactivitySettings.enabled
                            inactivityCheckTime = inactivitySettings.checkTimeMinutes.toString()
                            inactivityCheckMsg = inactivitySettings.checkMessage
                            inactivityCloseTime = inactivitySettings.closeTimeMinutes.toString()
                            inactivityCloseMsg = inactivitySettings.closeMessage
                            showInactivityConfigDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF6366F1)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CONFIGURAR MENSAGENS DE INATIVIDADE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Section: Tomada Inteligente Tuya & Bateria
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ElectricalServices,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tomada Tuya (Carregamento Inteligente)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Liga a tomada quando a bateria cair e desliga ao atingir o limite.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = tuyaSettings.enabled,
                            onCheckedChange = { isChecked ->
                                viewModel.saveTuyaSettings(
                                    enabled = isChecked,
                                    clientId = tuyaClientId,
                                    clientSecret = tuyaClientSecret,
                                    deviceId = tuyaDeviceId,
                                    region = tuyaRegion,
                                    enableAutoTurnOn = tuyaEnableTurnOn,
                                    minBattery = tuyaMinBattery.toIntOrNull() ?: 20,
                                    enableAutoTurnOff = tuyaEnableTurnOff,
                                    maxBattery = tuyaMaxBattery.toIntOrNull() ?: 85,
                                    useBackendProxy = tuyaUseBackendProxy,
                                    backendUrl = tuyaBackendUrl,
                                    backendAuthToken = tuyaBackendAuthToken
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFF59E0B)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bateria atual indicator
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = if (batteryStatus.isCharging) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (batteryStatus.level >= 0) "Bateria: ${batteryStatus.level}%" else "Bateria: Monitorando...",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = if (batteryStatus.isCharging) "⚡ Carregando (${batteryStatus.plugType})" else "🔋 Desconectado",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (batteryStatus.isCharging) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (tuyaSettings.lastAction != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Última ação: ${tuyaSettings.lastAction}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (tuyaSettings.lastError != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "⚠️ ${tuyaSettings.lastError}",
                            fontSize = 11.sp,
                            color = StatusRed
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Limites e Gatilhos de Bateria (Ligar / Desligar independentes)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Card de Ligar em X%
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (tuyaEnableTurnOn) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Auto Ligar",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (tuyaEnableTurnOn) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = tuyaEnableTurnOn,
                                        onCheckedChange = { tuyaEnableTurnOn = it },
                                        modifier = Modifier.size(36.dp),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = StatusGreen
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = tuyaMinBattery,
                                    onValueChange = { tuyaMinBattery = it },
                                    label = { Text("Ligar em (%)") },
                                    supportingText = { Text(if (tuyaEnableTurnOn) "Ex: 20%" else "Desativado") },
                                    enabled = tuyaEnableTurnOn,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Card de Desligar em X%
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (tuyaEnableTurnOff) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Auto Desligar",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (tuyaEnableTurnOff) StatusRed else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = tuyaEnableTurnOff,
                                        onCheckedChange = { tuyaEnableTurnOff = it },
                                        modifier = Modifier.size(36.dp),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = StatusRed
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = tuyaMaxBattery,
                                    onValueChange = { tuyaMaxBattery = it },
                                    label = { Text("Desligar em (%)") },
                                    supportingText = { Text(if (tuyaEnableTurnOff) "Ex: 85%" else "Desativado") },
                                    enabled = tuyaEnableTurnOff,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // SELETOR DE MODO: Backend Seguro vs Conexão Direta
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (tuyaUseBackendProxy) Color(0xFF10B981).copy(alpha = 0.12f) else Color(0xFFF59E0B).copy(alpha = 0.12f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (tuyaUseBackendProxy) Icons.Default.Shield else Icons.Default.Security,
                                        contentDescription = null,
                                        tint = if (tuyaUseBackendProxy) Color(0xFF10B981) else Color(0xFFF59E0B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (tuyaUseBackendProxy) "Modo Seguro (Backend Proxy)" else "Modo Direto (Com Secret no App)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (tuyaUseBackendProxy) Color(0xFF047857) else Color(0xFFB45309)
                                        )
                                        Text(
                                            text = if (tuyaUseBackendProxy)
                                                "O Client Secret fica no servidor. 100% seguro contra engenharia reversa!"
                                            else
                                                "O Client Secret fica gravado no app. Recomendado apenas para testes.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = tuyaUseBackendProxy,
                                    onCheckedChange = { tuyaUseBackendProxy = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Color(0xFF10B981)
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (tuyaUseBackendProxy) {
                        // CAMPOS DO MODO SEGURO (Zero segredos no APK)
                        OutlinedTextField(
                            value = tuyaBackendUrl,
                            onValueChange = { tuyaBackendUrl = it },
                            label = { Text("URL do Backend Seguro / Cloud Function") },
                            placeholder = { Text("https://us-central1-meu-projeto.cloudfunctions.net/tuyaPowerToggle") },
                            supportingText = { Text("Endpoint HTTPS do seu backend que recebe o comando e controla a Tuya.") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = tuyaBackendAuthToken,
                            onValueChange = { tuyaBackendAuthToken = it },
                            label = { Text("Token de Autorização (Opcional)") },
                            placeholder = { Text("Ex: Bearer seu-token-secreto ou API-Key") },
                            supportingText = { Text("Enviado no header Authorization para autenticar seu app.") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = tuyaDeviceId,
                            onValueChange = { tuyaDeviceId = it },
                            label = { Text("Device ID da Tomada Inteligente") },
                            placeholder = { Text("Ex: eb12345678abcdef...") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = tuyaRegion,
                            onValueChange = { tuyaRegion = it },
                            label = { Text("Data Center da Tuya (us, eu, cn, in)") },
                            supportingText = { Text("Padrão: us") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        // CAMPOS DO MODO DIRETO (Desenvolvimento / Pessoal)
                        OutlinedTextField(
                            value = tuyaClientId,
                            onValueChange = { tuyaClientId = it },
                            label = { Text("Access ID / Client ID da Tuya") },
                            placeholder = { Text("Ex: tuya_client_id_...") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = tuyaClientSecret,
                            onValueChange = { tuyaClientSecret = it },
                            label = { Text("Access Secret da Tuya") },
                            placeholder = { Text("Ex: tuya_secret_key_...") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = tuyaDeviceId,
                            onValueChange = { tuyaDeviceId = it },
                            label = { Text("Device ID da Tomada Inteligente") },
                            placeholder = { Text("Ex: eb12345678abcdef...") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = tuyaRegion,
                            onValueChange = { tuyaRegion = it },
                            label = { Text("Data Center da Tuya (us, eu, cn, in)") },
                            supportingText = { Text("Para Brasil/América use: us") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Salvar e Botões de Teste
                    Button(
                        onClick = {
                            viewModel.saveTuyaSettings(
                                enabled = tuyaSettings.enabled,
                                clientId = tuyaClientId,
                                clientSecret = tuyaClientSecret,
                                deviceId = tuyaDeviceId,
                                region = tuyaRegion,
                                enableAutoTurnOn = tuyaEnableTurnOn,
                                minBattery = tuyaMinBattery.toIntOrNull() ?: 20,
                                enableAutoTurnOff = tuyaEnableTurnOff,
                                maxBattery = tuyaMaxBattery.toIntOrNull() ?: 85,
                                useBackendProxy = tuyaUseBackendProxy,
                                backendUrl = tuyaBackendUrl,
                                backendAuthToken = tuyaBackendAuthToken
                            )
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (tuyaUseBackendProxy)
                                        "Configurações da Tomada salvas em Modo Seguro (Backend Proxy)!"
                                    else
                                        "Configurações da Tomada salvas com sucesso!"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tuyaUseBackendProxy) Color(0xFF10B981) else Color(0xFFF59E0B)
                        )
                    ) {
                        Text(
                            text = if (tuyaUseBackendProxy) "Salvar Modo Seguro (Sem Secret no APK)" else "Salvar Configurações da Tomada",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isTestingTuya = true
                                    val res = viewModel.toggleTuyaDevicePower(turnOn = true)
                                    isTestingTuya = false
                                    when (res) {
                                        is com.example.domain.tuya.TuyaResult.Success -> {
                                            snackbarHostState.showSnackbar("⚡ Tomada LIGADA com sucesso!")
                                        }
                                        is com.example.domain.tuya.TuyaResult.Error -> {
                                            snackbarHostState.showSnackbar("Erro: ${res.error}")
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            enabled = !isTestingTuya
                        ) {
                            Text("🔌 Ligar Agora", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isTestingTuya = true
                                    val res = viewModel.toggleTuyaDevicePower(turnOn = false)
                                    isTestingTuya = false
                                    when (res) {
                                        is com.example.domain.tuya.TuyaResult.Success -> {
                                            snackbarHostState.showSnackbar("🔌 Tomada DESLIGADA com sucesso!")
                                        }
                                        is com.example.domain.tuya.TuyaResult.Error -> {
                                            snackbarHostState.showSnackbar("Erro: ${res.error}")
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            enabled = !isTestingTuya
                        ) {
                            Text("🛑 Desligar Agora", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Section 3: Backup no Google Drive & Nuvem
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Backup em Nuvem & Arquivos JSON",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sincronize suas regras e automações no Firebase Cloud ou exporte como arquivo JSON local/Google Drive.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Firebase Cloud Sync Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (currentUser == null) {
                                    firebaseSyncFeedback = Pair(false, "Você precisa estar conectado na sua conta (E-mail ou Google) para salvar na nuvem do Firebase.")
                                    return@Button
                                }
                                scope.launch {
                                    isFirebaseSyncing = true
                                    try {
                                        val res = viewModel.syncBackupToCloud()
                                        when (res) {
                                            is com.example.data.repository.SyncResult.Success -> {
                                                firebaseSyncFeedback = Pair(true, res.message)
                                                snackbarHostState.showSnackbar("☁️ ${res.message}")
                                            }
                                            is com.example.data.repository.SyncResult.Error -> {
                                                firebaseSyncFeedback = Pair(false, res.message)
                                                snackbarHostState.showSnackbar("⚠️ ${res.message}")
                                            }
                                        }
                                    } catch (e: Exception) {
                                        firebaseSyncFeedback = Pair(false, "Erro ao salvar: ${e.localizedMessage ?: e.message}")
                                    } finally {
                                        isFirebaseSyncing = false
                                    }
                                }
                            },
                            enabled = !isFirebaseSyncing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0284C7)
                            )
                        ) {
                            if (isFirebaseSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SALVANDO...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SALVAR NO FIREBASE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = {
                                if (currentUser == null) {
                                    firebaseSyncFeedback = Pair(false, "Você precisa estar conectado na sua conta (E-mail ou Google) para baixar seu backup da nuvem.")
                                    return@Button
                                }
                                scope.launch {
                                    isFirebaseSyncing = true
                                    try {
                                        val res = viewModel.restoreBackupFromCloud()
                                        when (res) {
                                            is com.example.data.repository.SyncResult.Success -> {
                                                firebaseSyncFeedback = Pair(true, res.message)
                                                snackbarHostState.showSnackbar("☁️ ${res.message}")
                                            }
                                            is com.example.data.repository.SyncResult.Error -> {
                                                firebaseSyncFeedback = Pair(false, res.message)
                                                snackbarHostState.showSnackbar("⚠️ ${res.message}")
                                            }
                                        }
                                    } catch (e: Exception) {
                                        firebaseSyncFeedback = Pair(false, "Erro ao baixar: ${e.localizedMessage ?: e.message}")
                                    } finally {
                                        isFirebaseSyncing = false
                                    }
                                }
                            },
                            enabled = !isFirebaseSyncing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0F766E)
                            )
                        ) {
                            if (isFirebaseSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("BAIXANDO...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("BAIXAR DO FIREBASE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Primary Local / Google Drive JSON Actions (Export and Import via Storage Access Framework)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.getDefault()).format(java.util.Date())
                                exportGoogleDriveLauncher.launch("whatsbot_backup_$timestamp.json")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SALVAR JSON LOCAL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                importGoogleDriveLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("IMPORTAR JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Secondary options: Share directly to Google Drive ("Salvar no Drive") or JSON dialog
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        val intent = viewModel.createShareBackupIntent()
                                        val chooser = android.content.Intent.createChooser(intent, "Salvar no Google Drive ou Compartilhar")
                                        context.startActivity(chooser)
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar("Erro ao compartilhar: ${e.message}")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SALVAR NO DRIVE", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    exportedJsonText = viewModel.exportRulesToJson()
                                    showExportDialog = true
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("VER / COPIAR JSON", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Section 4: Gerenciamento de Dados
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Dados e Armazenamento",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { showClearHistoryDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, tint = StatusRed)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("LIMPAR HISTÓRICO DE MENSAGENS E LOGS", color = StatusRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // Section 5: Política de Privacidade e Execução Local
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Privacidade e Segurança",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "O WhatsBot opera 100% no seu dispositivo. Nenhuma mensagem ou regra é enviada para servidores externos.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Export Dialog
        if (showExportDialog) {
            AlertDialog(
                onDismissRequest = { showExportDialog = false },
                title = { Text("Exportar Regras & Backup") },
                text = {
                    Column {
                        Text("Copie o código JSON abaixo ou salve diretamente no Google Drive:")
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = exportedJsonText,
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                showExportDialog = false
                                val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.getDefault()).format(java.util.Date())
                                exportGoogleDriveLauncher.launch("whatsbot_backup_$timestamp.json")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SALVAR NO GOOGLE DRIVE / ARQUIVO")
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(exportedJsonText))
                            showExportDialog = false
                            scope.launch { snackbarHostState.showSnackbar("JSON copiado para a área de transferência!") }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("COPIAR JSON")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExportDialog = false }) {
                        Text("FECHAR")
                    }
                }
            )
        }

        // Import Dialog
        if (showImportDialog) {
            AlertDialog(
                onDismissRequest = { showImportDialog = false },
                title = { Text("Importar Regras & Backup") },
                text = {
                    Column {
                        Button(
                            onClick = {
                                showImportDialog = false
                                importGoogleDriveLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SELECIONAR DO GOOGLE DRIVE")
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Ou cole o código JSON com as regras:", fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = importJsonText,
                            onValueChange = {
                                importJsonText = it
                                importError = null
                            },
                            placeholder = { Text("{\"rules\": [...]} ou [...]") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        )
                        importError?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = err, color = StatusRed, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = importJsonText.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val result = viewModel.importRulesFromJson(importJsonText)
                                result.onSuccess { count ->
                                    showImportDialog = false
                                    snackbarHostState.showSnackbar("$count regras importadas com sucesso!")
                                }.onFailure { e ->
                                    importError = "Erro na importação: ${e.message ?: "JSON inválido"}"
                                }
                            }
                        }
                    ) {
                        Text("IMPORTAR TEXTO")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showImportDialog = false }) {
                        Text("CANCELAR")
                    }
                }
            )
        }

        // Clear History Confirmation
        if (showClearHistoryDialog) {
            AlertDialog(
                onDismissRequest = { showClearHistoryDialog = false },
                title = { Text("Limpar Mensagens e Logs") },
                text = { Text("Tem certeza que deseja apagar todas as mensagens gravadas e o histórico de logs? As regras configuradas NÃO serão apagadas.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.clearAllHistory()
                            showClearHistoryDialog = false
                            scope.launch { snackbarHostState.showSnackbar("Histórico apagado com sucesso.") }
                        }
                    ) {
                        Text("LIMPAR TUDO", color = StatusRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearHistoryDialog = false }) {
                        Text("CANCELAR")
                    }
                }
            )
        }

        // Firebase Sync Feedback Alert Dialog
        firebaseSyncFeedback?.let { (isSuccess, message) ->
            AlertDialog(
                onDismissRequest = { firebaseSyncFeedback = null },
                icon = {
                    Icon(
                        imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = if (isSuccess) Color(0xFF10B981) else Color(0xFFEF4444),
                        modifier = Modifier.size(36.dp)
                    )
                },
                title = {
                    Text(
                        text = if (isSuccess) "Nuvem Firebase" else "Aviso do Firebase",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = message,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { firebaseSyncFeedback = null },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSuccess) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text("OK, ENTENDI")
                    }
                }
            )
        }

        // Dialog de Configuração de Mensagens de Inatividade
        if (showInactivityConfigDialog) {
            AlertDialog(
                onDismissRequest = { showInactivityConfigDialog = false },
                icon = {
                    Icon(
                        imageVector = Icons.Default.HourglassBottom,
                        contentDescription = null,
                        tint = Color(0xFF6366F1),
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text(
                        text = "Mensagens por Inatividade",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Configure os tempos de espera e os textos das mensagens enviadas quando um usuário não responder ao fluxo do robô.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Toggle Geral
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ativar Lembrete e Encerramento",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Switch(
                                checked = inactivityEnabled,
                                onCheckedChange = { inactivityEnabled = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF6366F1)
                                )
                            )
                        }

                        // Seção 1: Pergunta se a pessoa ainda está aí
                        Text(
                            text = "1. Primeiro Aviso (Pergunta de Checagem)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF6366F1)
                        )

                        OutlinedTextField(
                            value = inactivityCheckTime,
                            onValueChange = { inactivityCheckTime = it },
                            label = { Text("Tempo de espera (minutos)") },
                            supportingText = { Text("Tempo sem resposta após o bot enviar um menu/código.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = inactivityCheckMsg,
                            onValueChange = { inactivityCheckMsg = it },
                            label = { Text("Mensagem de Checagem") },
                            placeholder = { Text("Ex: Você ainda está aí? 🤔") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Seção 2: Encerramento do chat
                        Text(
                            text = "2. Segundo Aviso (Chat Encerrado)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFFEF4444)
                        )

                        OutlinedTextField(
                            value = inactivityCloseTime,
                            onValueChange = { inactivityCloseTime = it },
                            label = { Text("Tempo adicional após o 1º aviso (minutos)") },
                            supportingText = {
                                val c1 = inactivityCheckTime.toIntOrNull() ?: 2
                                val c2 = inactivityCloseTime.toIntOrNull() ?: 3
                                Text("Total de inatividade antes de encerrar: ${c1 + c2} minutos.")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = inactivityCloseMsg,
                            onValueChange = { inactivityCloseMsg = it },
                            label = { Text("Mensagem de Encerramento") },
                            placeholder = { Text("Ex: Atendimento cancelado por inatividade...") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val checkMin = (inactivityCheckTime.toIntOrNull() ?: 2).coerceIn(1, 120)
                            val closeMin = (inactivityCloseTime.toIntOrNull() ?: 3).coerceIn(1, 120)
                            val checkText = inactivityCheckMsg.ifBlank { com.example.domain.model.InactivitySettings.DEFAULT_CHECK_MESSAGE }
                            val closeText = inactivityCloseMsg.ifBlank { com.example.domain.model.InactivitySettings.DEFAULT_CLOSE_MESSAGE }

                            viewModel.saveInactivitySettings(
                                enabled = inactivityEnabled,
                                checkTimeMinutes = checkMin,
                                checkMessage = checkText,
                                closeTimeMinutes = closeMin,
                                closeMessage = closeText
                            )
                            showInactivityConfigDialog = false
                            scope.launch {
                                snackbarHostState.showSnackbar("Configurações de inatividade salvas com sucesso!")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                    ) {
                        Text("SALVAR", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showInactivityConfigDialog = false }) {
                        Text("CANCELAR")
                    }
                }
            )
        }

        if (showAiTestDialog) {
            AiTestDialog(
                aiTestState = aiTestState,
                onRunTest = { sampleMsg, senderName ->
                    viewModel.testAiReply(sampleMsg, draftAiSettingsForTest, senderName)
                },
                onDismiss = {
                    showAiTestDialog = false
                    viewModel.resetAiTestState()
                }
            )
        }
    }
}
