package com.example.ui.multidevice

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.connection.multidevice.MultiDeviceStatus
import com.example.domain.model.ConnectionMode
import com.example.ui.theme.LabCyanAccent
import com.example.ui.theme.LabTealPrimary
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusYellow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiDeviceScreen(
    viewModel: MultiDeviceViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val connectionMode by viewModel.connectionMode.collectAsStateWithLifecycle()
    val apiUrl by viewModel.apiUrlInput.collectAsStateWithLifecycle()
    val apiKey by viewModel.apiKeyInput.collectAsStateWithLifecycle()
    val instanceName by viewModel.instanceNameInput.collectAsStateWithLifecycle()
    val phoneNumberInput by viewModel.phoneNumberInput.collectAsStateWithLifecycle()
    val testPhoneInput by viewModel.testPhoneInput.collectAsStateWithLifecycle()
    val testMessageInput by viewModel.testMessageInput.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Pareamento & QR", "Teste de Envio", "Configurações & Modo")

    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Multi-Device • Evolution API",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Conexão oficial Baileys direta e ultrarrápida",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("multi_device_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.refreshStatus()
                            scope.launch { snackbarHostState.showSnackbar("Atualizando status da Evolution API...") }
                        },
                        modifier = Modifier.testTag("multi_device_refresh_button")
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Atualizar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Header: Status Card permanente
            ConnectionStatusHeader(
                state = state,
                onRefresh = { viewModel.refreshStatus() },
                onDisconnect = {
                    viewModel.disconnect()
                    scope.launch { snackbarHostState.showSnackbar("Instância desconectada.") }
                }
            )

            // Primary Tabs
            PrimaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        }
                    )
                }
            }

            // Tab Content
            when (selectedTabIndex) {
                0 -> PairingTabContent(
                    state = state,
                    apiUrl = apiUrl,
                    apiKey = apiKey,
                    instanceName = instanceName,
                    phoneNumber = phoneNumberInput,
                    onApiUrlChanged = viewModel::onApiUrlChanged,
                    onApiKeyChanged = viewModel::onApiKeyChanged,
                    onInstanceNameChanged = viewModel::onInstanceNameChanged,
                    onPhoneNumberChanged = viewModel::onPhoneNumberChanged,
                    onSaveSettings = {
                        viewModel.saveEvolutionSettings()
                        scope.launch { snackbarHostState.showSnackbar("Configurações salvas e conexão verificada!") }
                    },
                    onRequestQrCode = {
                        viewModel.requestQrCode()
                        scope.launch { snackbarHostState.showSnackbar("Gerando QR Code na Evolution API...") }
                    },
                    onRequestPairingCode = {
                        viewModel.requestPairingCode()
                        scope.launch { snackbarHostState.showSnackbar("Solicitando código de pareamento de 8 dígitos...") }
                    },
                    onCopyCode = { code ->
                        clipboardManager.setText(AnnotatedString(code))
                        scope.launch { snackbarHostState.showSnackbar("Código $code copiado para a área de transferência!") }
                    }
                )

                1 -> TestSendTabContent(
                    state = state,
                    testPhone = testPhoneInput,
                    testMessage = testMessageInput,
                    onTestPhoneChanged = viewModel::onTestPhoneChanged,
                    onTestMessageChanged = viewModel::onTestMessageChanged,
                    onSendTest = {
                        viewModel.sendTestMessage { success, msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    }
                )

                2 -> SettingsAndModeTabContent(
                    currentMode = connectionMode,
                    apiUrl = apiUrl,
                    apiKey = apiKey,
                    instanceName = instanceName,
                    onApiUrlChanged = viewModel::onApiUrlChanged,
                    onApiKeyChanged = viewModel::onApiKeyChanged,
                    onInstanceNameChanged = viewModel::onInstanceNameChanged,
                    onSaveSettings = {
                        viewModel.saveEvolutionSettings()
                        scope.launch { snackbarHostState.showSnackbar("Configurações salvas!") }
                    },
                    onModeSelected = { mode ->
                        viewModel.setConnectionMode(mode)
                        val modeName = when (mode) {
                            ConnectionMode.EVOLUTION_API -> "Evolution API (Multi-Device)"
                            ConnectionMode.NOTIFICATION -> "Notificações do Android"
                            ConnectionMode.HYBRID_BOTH -> "Modo Híbrido (Ambos)"
                            ConnectionMode.MULTI_DEVICE_WEB -> "Multi-Device"
                        }
                        scope.launch { snackbarHostState.showSnackbar("Modo alterado para $modeName") }
                    },
                    onCopyDockerCommand = { cmd ->
                        clipboardManager.setText(AnnotatedString(cmd))
                        scope.launch { snackbarHostState.showSnackbar("Comando Docker copiado!") }
                    }
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusHeader(
    state: com.example.connection.multidevice.MultiDeviceState,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit
) {
    val statusColor = when (state.status) {
        MultiDeviceStatus.CONNECTED -> StatusGreen
        MultiDeviceStatus.CONNECTING -> StatusYellow
        MultiDeviceStatus.WAITING_PAIRING_CODE -> LabCyanAccent
        MultiDeviceStatus.ERROR -> StatusRed
        MultiDeviceStatus.DISCONNECTED -> MaterialTheme.colorScheme.outline
    }

    val statusTitle = when (state.status) {
        MultiDeviceStatus.CONNECTED -> "CONECTADO AO WHATSAPP"
        MultiDeviceStatus.CONNECTING -> "CONECTANDO..."
        MultiDeviceStatus.WAITING_PAIRING_CODE -> "AGUARDANDO PAREAMENTO"
        MultiDeviceStatus.ERROR -> "ERRO NA CONEXÃO"
        MultiDeviceStatus.DISCONNECTED -> "DESCONECTADO"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = statusColor.copy(alpha = 0.1f)
        ),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(statusColor.copy(alpha = 0.4f))
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = statusTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = statusColor
                        )
                        if (state.instanceName.isNotBlank()) {
                            Text(
                                text = " • Instância: ${state.instanceName}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = state.statusMessage,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2
                    )
                    if (!state.connectedPhoneNumber.isNullOrBlank()) {
                        Text(
                            text = "WhatsApp: ${state.connectedPhoneNumber}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (state.isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRed),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Desconectar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Checar conexão",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun PairingTabContent(
    state: com.example.connection.multidevice.MultiDeviceState,
    apiUrl: String,
    apiKey: String,
    instanceName: String,
    phoneNumber: String,
    onApiUrlChanged: (String) -> Unit,
    onApiKeyChanged: (String) -> Unit,
    onInstanceNameChanged: (String) -> Unit,
    onPhoneNumberChanged: (String) -> Unit,
    onSaveSettings: () -> Unit,
    onRequestQrCode: () -> Unit,
    onRequestPairingCode: () -> Unit,
    onCopyCode: (String) -> Unit
) {
    var showApiKey by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
    ) {
        // Bloco 1: Conexão da Evolution API (Servidor)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Servidor Evolution API",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = apiUrl,
                        onValueChange = onApiUrlChanged,
                        label = { Text("URL da Evolution API") },
                        placeholder = { Text("https://seu-link-localtunnel.loca.lt ou https://api.seuservidor.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("evolution_url_input")
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "💡 Como conectar com o Docker do seu PC:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Como este emulador roda na nuvem, execute no seu PowerShell para gerar um link público gratuito:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "npx localtunnel --port 8085",
                                    color = Color(0xFF4ADE80),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                IconButton(
                                    onClick = { onCopyCode("npx localtunnel --port 8085") },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copiar comando",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = onApiKeyChanged,
                            label = { Text("API Key") },
                            placeholder = { Text("AUTHENTICATION_API_KEY") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Revelar chave"
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("evolution_key_input")
                        )

                        OutlinedTextField(
                            value = instanceName,
                            onValueChange = onInstanceNameChanged,
                            label = { Text("Instância") },
                            placeholder = { Text("WhatsBot") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("evolution_instance_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onSaveSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("save_evolution_settings_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SALVAR E TESTAR CONEXÃO", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Bloco 2: Conectar com QR Code
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.QrCode,
                                contentDescription = null,
                                tint = StatusGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Opção 1: Conectar via QR Code",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        Button(
                            onClick = onRequestQrCode,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusGreen),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("request_qr_button")
                        ) {
                            Text("GERAR QR CODE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val qrBitmap = rememberQrBitmap(state.qrCodeBase64)
                    if (qrBitmap != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White, shape = RoundedCornerShape(12.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "QR Code WhatsApp",
                                modifier = Modifier
                                    .size(220.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Abra o WhatsApp > Aparelhos Conectados > Conectar um aparelho e aponte para este QR Code.",
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                color = Color.Black,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        Text(
                            text = "Toque em 'GERAR QR CODE' para criar o QR Code oficial da Evolution API e escanear com a câmera do seu WhatsApp.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Bloco 3: Conectar com Número de Telefone (Código de 8 Dígitos)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = LabCyanAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Opção 2: Conectar com Número (Código)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Não quer ou não pode escanear o QR Code? Digite o seu número com DDI e DDD (ex: 5511999999999) para receber o código de 8 dígitos.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = onPhoneNumberChanged,
                            label = { Text("Número com DDD") },
                            placeholder = { Text("5511999999999") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("evolution_phone_input")
                        )

                        Button(
                            onClick = onRequestPairingCode,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LabCyanAccent),
                            enabled = !state.isRequestingPairingCode && phoneNumber.isNotBlank(),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("request_code_button")
                        ) {
                            if (state.isRequestingPairingCode) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("GERAR CÓDIGO", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                            }
                        }
                    }

                    val code = state.activePairingCode
                    if (!code.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = LabCyanAccent.copy(alpha = 0.12f)
                            ),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = androidx.compose.ui.graphics.SolidColor(LabCyanAccent)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "SEU CÓDIGO DE PAREAMENTO WHATSAPP:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = code,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    IconButton(
                                        onClick = { onCopyCode(code) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copiar",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "No WhatsApp: Configurações > Aparelhos Conectados > Conectar com número de telefone > Digite o código acima.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TestSendTabContent(
    state: com.example.connection.multidevice.MultiDeviceState,
    testPhone: String,
    testMessage: String,
    onTestPhoneChanged: (String) -> Unit,
    onTestMessageChanged: (String) -> Unit,
    onSendTest: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Estatísticas Rápidas
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${state.messagesReceivedCount}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Recebidas",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${state.repliesSentCount}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = StatusGreen
                        )
                        Text(
                            text = "Respostas Enviadas",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (state.isConnected) "Ativo" else "Parado",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.isConnected) StatusGreen else StatusRed
                        )
                        Text(
                            text = "Status Disparo",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Formulário de Disparo de Teste
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Disparo de Teste Imediato",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Envie uma mensagem real pelo seu WhatsApp através da Evolution API para comprovar a velocidade do envio.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = testPhone,
                        onValueChange = onTestPhoneChanged,
                        label = { Text("Telefone de Destino (DDI + DDD)") },
                        placeholder = { Text("ex: 5511999998888") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_phone_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = testMessage,
                        onValueChange = onTestMessageChanged,
                        label = { Text("Texto da Mensagem de Teste") },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_message_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onSendTest,
                        enabled = !state.isTestingSend && testPhone.isNotBlank() && testMessage.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_test_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LabTealPrimary)
                    ) {
                        if (state.isTestingSend) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ENVIANDO VIA EVOLUTION API...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ENVIAR MENSAGEM DE TESTE AGORA", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!state.lastTestSendResult.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (state.lastTestSendResult!!.contains("sucesso", ignoreCase = true)) {
                                    StatusGreen.copy(alpha = 0.12f)
                                } else {
                                    StatusRed.copy(alpha = 0.12f)
                                }
                            )
                        ) {
                            Text(
                                text = state.lastTestSendResult!!,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsAndModeTabContent(
    currentMode: ConnectionMode,
    apiUrl: String,
    apiKey: String,
    instanceName: String,
    onApiUrlChanged: (String) -> Unit,
    onApiKeyChanged: (String) -> Unit,
    onInstanceNameChanged: (String) -> Unit,
    onSaveSettings: () -> Unit,
    onModeSelected: (ConnectionMode) -> Unit,
    onCopyDockerCommand: (String) -> Unit
) {
    val dockerCommand = """
        docker run -d \
          --name evolution-api \
          -p 8080:8080 \
          -e AUTHENTICATION_API_KEY="Verton@10" \
          -e SERVER_PORT=8080 \
          evoapicloud/evolution-api:latest
    """.trimIndent()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Seleção do Modo de Conexão
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Modo de Conexão do Robô",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Defina como o robô receberá as mensagens e disparará as respostas:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ModeOptionCard(
                        title = "Evolution API (Multi-Device)",
                        subtitle = "Conexão oficial Baileys. Estável, ultrarrápida e não precisa de WebView aberto.",
                        isSelected = currentMode == ConnectionMode.EVOLUTION_API || currentMode == ConnectionMode.MULTI_DEVICE_WEB,
                        badge = "RECOMENDADO",
                        onClick = { onModeSelected(ConnectionMode.EVOLUTION_API) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ModeOptionCard(
                        title = "Notificações do Android",
                        subtitle = "Monitora mensagens via barra de notificações do Android e responde nativamente.",
                        isSelected = currentMode == ConnectionMode.NOTIFICATION,
                        badge = "LOCAL",
                        onClick = { onModeSelected(ConnectionMode.NOTIFICATION) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ModeOptionCard(
                        title = "Modo Híbrido (Ambos)",
                        subtitle = "Tenta enviar pela Evolution API primeiro e usa notificações como plano de contingência.",
                        isSelected = currentMode == ConnectionMode.HYBRID_BOTH,
                        badge = "DUPLO",
                        onClick = { onModeSelected(ConnectionMode.HYBRID_BOTH) }
                    )
                }
            }
        }

        // Guia Rápido de Instalação Docker
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Comando Docker (1 Minuto)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        IconButton(onClick = { onCopyDockerCommand(dockerCommand) }) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copiar comando Docker")
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Rode em seu computador ou servidor VPS para ter sua própria Evolution API rodando:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black, shape = RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = dockerCommand,
                            color = Color(0xFF4ADE80),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    badge: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) LabTealPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(
                if (isSelected) LabTealPrimary else Color.Transparent
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isSelected) LabTealPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSelected) LabTealPrimary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = LabTealPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun rememberQrBitmap(base64Str: String?): ImageBitmap? {
    return remember(base64Str) {
        if (base64Str.isNullOrBlank()) null
        else {
            try {
                val clean = base64Str.removePrefix("data:image/png;base64,").trim()
                val bytes = android.util.Base64.decode(clean, android.util.Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
}
