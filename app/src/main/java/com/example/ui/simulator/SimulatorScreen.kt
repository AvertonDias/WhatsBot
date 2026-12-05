package com.example.ui.simulator

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LabCyanAccent
import com.example.ui.theme.StatusRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorScreen(
    viewModel: SimulatorViewModel,
    onNavigateBack: () -> Unit
) {
    val isChatActive by viewModel.isChatActive.collectAsStateWithLifecycle()
    val contactName by viewModel.contactName.collectAsStateWithLifecycle()
    val isGroup by viewModel.isGroup.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isSimulating by viewModel.isSimulating.collectAsStateWithLifecycle()
    val isTranscribingAudio by viewModel.isTranscribingAudio.collectAsStateWithLifecycle()
    val isRecordingRealAudio by viewModel.voiceRecorder.isRecording.collectAsStateWithLifecycle()
    val recordingDurationSecs by viewModel.voiceRecorder.recordingDurationSecs.collectAsStateWithLifecycle()
    val currentPlayingAudioId by viewModel.currentPlayingAudioId.collectAsStateWithLifecycle()
    val isAudioPlaying by viewModel.isAudioPlaying.collectAsStateWithLifecycle()
    val audioPlaybackProgress by viewModel.audioPlaybackProgress.collectAsStateWithLifecycle()
    val liveRecognizedSpeech by viewModel.liveRecognizedSpeech.collectAsStateWithLifecycle()
    val aiAssistantSettings by viewModel.aiAssistantSettings.collectAsStateWithLifecycle()

    if (!isChatActive) {
        SimulatorSetupScreen(
            contactName = contactName,
            isGroup = isGroup,
            onContactNameChange = { viewModel.setContactName(it) },
            onGenerateNewDigits = { viewModel.generateNewRandomDigits() },
            onIsGroupChange = { viewModel.setIsGroup(it) },
            onStartChat = { viewModel.startChatSession() },
            onNavigateBack = onNavigateBack
        )
    } else {
        SimulatorChatScreen(
            contactName = contactName,
            isGroup = isGroup,
            chatMessages = chatMessages,
            isSimulating = isSimulating || isTranscribingAudio,
            isAiFallbackEnabled = aiAssistantSettings.aiTriggersEnabled,
            onToggleAiFallback = { viewModel.setAiTriggersEnabled(it) },
            isRecordingAudio = isRecordingRealAudio,
            recordingDurationSecs = recordingDurationSecs,
            liveRecognizedSpeech = liveRecognizedSpeech,
            currentPlayingAudioId = currentPlayingAudioId,
            isAudioPlaying = isAudioPlaying,
            audioPlaybackProgress = audioPlaybackProgress,
            onPlayAudio = { viewModel.playAudio(it) },
            onSendMessage = { viewModel.sendChatMessage(it) },
            onStartRecording = { viewModel.startRecording() },
            onStopAndSendRecording = { customText -> viewModel.stopAndProcessRealAudio(customText) },
            onCancelRecording = { viewModel.cancelRecording() },
            onSendVoicePreset = { text, duration -> viewModel.sendVoicePreset(text, duration) },
            onNavigateBack = { viewModel.closeChatSession() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimulatorSetupScreen(
    contactName: String,
    isGroup: Boolean,
    onContactNameChange: (String) -> Unit,
    onGenerateNewDigits: () -> Unit,
    onIsGroupChange: (Boolean) -> Unit,
    onStartChat: () -> Unit,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Simulador de Automação",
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Configurar Bate-papo de Teste",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "A cada inicialização são gerados 3 números aleatórios para simular um novo contato ou grupo.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = contactName,
                        onValueChange = onContactNameChange,
                        label = { Text("Nome ou Telefone do Remetente") },
                        placeholder = { Text("Ex: 5535984110008, João Silva, ou 123") },
                        supportingText = {
                            Text("Digite o telefone (coluna D da planilha) ou selecione um membro abaixo.")
                        },
                        trailingIcon = {
                            IconButton(onClick = onGenerateNewDigits) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Gerar novos números",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("simulator_contact_input"),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Membros da Congregação (Planilha):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Averton Dias" to "35991210466",
                            "Alexandre de Jesus" to "11 98524-2190",
                            "Aline Bandeira" to "35 9155-1209",
                            "Ana Paula Avelar" to "35 9157-5199",
                            "Antônio Carlos" to "35 9108-9435",
                            "Arlete Putini" to "11 97731-5219",
                            "Micaela Dias" to "35991416521"
                        ).forEach { (sampleDisplay, sampleValue) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (contactName == sampleValue || contactName == sampleDisplay)
                                    MaterialTheme.colorScheme.primaryContainer
                                else
                                    MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { onContactNameChange(sampleValue) }
                            ) {
                                Text(
                                    text = sampleDisplay,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (contactName == sampleValue || contactName == sampleDisplay)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Tipo de Destinatário",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Option: Indivíduos
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onIsGroupChange(false) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = !isGroup,
                            onClick = { onIsGroupChange(false) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (!isGroup) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Indivíduos (Contato direto)",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (!isGroup) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }

                    // Option: Grupos
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onIsGroupChange(true) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isGroup,
                            onClick = { onIsGroupChange(true) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (isGroup) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Grupos (Conversa em grupo)",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isGroup) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onStartChat,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("simulator_start_chat_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ABRIR CONVERSA DE TESTE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimulatorChatScreen(
    contactName: String,
    isGroup: Boolean,
    chatMessages: List<SimChatMessage>,
    isSimulating: Boolean,
    isAiFallbackEnabled: Boolean,
    onToggleAiFallback: (Boolean) -> Unit,
    isRecordingAudio: Boolean,
    recordingDurationSecs: Int,
    liveRecognizedSpeech: String,
    currentPlayingAudioId: String?,
    isAudioPlaying: Boolean,
    audioPlaybackProgress: Float,
    onPlayAudio: (SimChatMessage) -> Unit,
    onSendMessage: (String) -> Unit,
    onStartRecording: () -> Unit,
    onStopAndSendRecording: (customText: String?) -> Unit,
    onCancelRecording: () -> Unit,
    onSendVoicePreset: (String, Int) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onStartRecording()
        }
    }

    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    LaunchedEffect(imeBottom) {
        if (imeBottom > 0 && chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = contactName.ifBlank { "123" },
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = if (isGroup) "Simulação (Grupo)" else "Simulação (Contato)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    FilterChip(
                        selected = isAiFallbackEnabled,
                        onClick = { onToggleAiFallback(!isAiFallbackEnabled) },
                        label = {
                            Text(
                                text = if (isAiFallbackEnabled) "IA Gatilhos" else "IA Off",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Alternar IA nas respostas",
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("simulator_ai_toggle_chip")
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
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (!isRecordingAudio) {
                    // Quick suggestion chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SuggestionChip(
                            label = "codigo",
                            onClick = { inputText = "codigo" }
                        )
                        SuggestionChip(
                            label = "1 (Para mim)",
                            onClick = { inputText = "1" }
                        )
                        SuggestionChip(
                            label = "2 (Outra pessoa)",
                            onClick = { inputText = "2" }
                        )
                        SuggestionChip(
                            label = "João",
                            onClick = { inputText = "João" }
                        )
                        SuggestionChip(
                            label = "cancelar",
                            onClick = { inputText = "cancelar" }
                        )
                        SuggestionChip(
                            label = "menu",
                            onClick = { inputText = "menu" }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = "Digite uma mensagem",
                                    fontSize = 14.sp
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("simulator_chat_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        if (inputText.isNotBlank()) {
                            // Send Text Button
                            IconButton(
                                onClick = {
                                    val textToSend = inputText
                                    inputText = ""
                                    onSendMessage(textToSend)
                                },
                                enabled = !isSimulating,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("simulator_chat_send_button")
                            ) {
                                if (isSimulating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Enviar Mensagem",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else {
                            // Real Microphone Recording Button (Starts real recording + AI transcription)
                            IconButton(
                                onClick = {
                                    val hasPermission = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED

                                    if (hasPermission) {
                                        onStartRecording()
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                enabled = !isSimulating,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("simulator_chat_mic_button")
                            ) {
                                if (isSimulating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Gravar Áudio Real",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Live Real Audio Recording Bar
                    RealAudioRecordingBar(
                        durationSecs = recordingDurationSecs,
                        liveRecognizedSpeech = liveRecognizedSpeech,
                        onCancel = onCancelRecording,
                        onSend = { customText -> onStopAndSendRecording(customText) }
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(chatMessages, key = { it.id }) { message ->
                if (message.isUser) {
                    val isThisPlaying = isAudioPlaying && currentPlayingAudioId == message.id
                    UserMessageBubble(
                        message = message,
                        isPlaying = isThisPlaying,
                        playbackProgress = if (isThisPlaying) audioPlaybackProgress else 0f,
                        onPlayAudio = { onPlayAudio(message) }
                    )
                } else {
                    BotMessageBubble(message = message)
                }
            }
        }
    }
}

@Composable
private fun RealAudioRecordingBar(
    durationSecs: Int,
    liveRecognizedSpeech: String,
    onCancel: () -> Unit,
    onSend: (customText: String?) -> Unit
) {
    var customTranscriptionText by remember { mutableStateOf("") }

    LaunchedEffect(liveRecognizedSpeech) {
        if (liveRecognizedSpeech.isNotBlank()) {
            customTranscriptionText = liveRecognizedSpeech
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "recording_pulse")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("real_audio_recording_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Duration, Live status, and Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Red Blinking Dot
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .alpha(alphaAnim)
                            .background(StatusRed)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = String.format("0:%02d", durationSecs),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Gravando microfone...",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Cancel recording
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .testTag("cancel_recording_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Cancelar Gravação",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Send audio to transcription & message engine
                    IconButton(
                        onClick = { onSend(customTranscriptionText.ifBlank { null }) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("send_recording_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar e Transcrever Áudio",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Real-time voice speech feedback banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (customTranscriptionText.isNotBlank()) {
                        Text(
                            text = "Voz detectada: \"$customTranscriptionText\"",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            text = "Fale agora no microfone ou selecione/edite o assunto abaixo...",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick speech topics / scenario chips
            Text(
                text = "💡 Sugestões rápidas de fala:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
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
                    "Link da reunião",
                    "Zoom da reunião",
                    "Link do congresso",
                    "Zoom do congresso",
                    "Link da assembleia",
                    "Zoom da assembleia",
                    "Aplicativos para o salão",
                    "Entrar NW",
                    "Meu PIN"
                ).forEach { topic ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (customTranscriptionText == topic)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surface,
                        modifier = Modifier.clickable {
                            customTranscriptionText = topic
                        }
                    ) {
                        Text(
                            text = topic,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (customTranscriptionText == topic)
                                MaterialTheme.colorScheme.onPrimaryContainer
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Editable transcription field
            OutlinedTextField(
                value = customTranscriptionText,
                onValueChange = { customTranscriptionText = it },
                placeholder = {
                    Text(
                        text = "Editar o que foi falado (opcional)...",
                        fontSize = 12.sp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audio_transcription_input"),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    }
}

@Composable
private fun SuggestionChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun UserMessageBubble(
    message: SimChatMessage,
    isPlaying: Boolean = false,
    playbackProgress: Float = 0f,
    onPlayAudio: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 4.dp,
                bottomStart = 14.dp,
                bottomEnd = 14.dp
            ),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(min = 120.dp, max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (message.isVoiceNote) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        // Play / Pause / Transcribing Button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPlaying)
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)
                                    else
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                                )
                                .clickable(
                                    enabled = !message.isTranscribing,
                                    onClick = onPlayAudio
                                )
                                .testTag("audio_play_button_${message.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (message.isTranscribing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else if (isPlaying) {
                                Icon(
                                    imageVector = Icons.Default.Pause,
                                    contentDescription = "Pausar Áudio",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Ouvir Áudio",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            // Audio Waveform Visualizer
                            val waveformBars = remember { listOf(8, 16, 12, 20, 14, 18, 10, 16, 12, 8) }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                waveformBars.forEachIndexed { index, barHeight ->
                                    val barProgressThreshold = index.toFloat() / waveformBars.size
                                    val isBarPlayed = isPlaying && (playbackProgress >= barProgressThreshold)
                                    val barAlpha = if (!isPlaying || isBarPlayed) 1.0f else 0.45f

                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(barHeight.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .alpha(barAlpha)
                                            .background(MaterialTheme.colorScheme.onPrimary)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            val displayTime = if (isPlaying) {
                                val currentSec = (playbackProgress * message.voiceDurationSecs).toInt()
                                String.format("0:%02d", currentSec)
                            } else {
                                String.format("0:%02d", message.voiceDurationSecs)
                            }

                            Text(
                                text = displayTime,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = if (message.isTranscribing)
                            "Transcrevendo com a IA..."
                        else
                            message.text.removePrefix("🎤 Mensagem de voz: ").removePrefix("[Áudio: ").removeSuffix("]"),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 12.5.sp,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        lineHeight = 16.sp
                    )
                } else {
                    Text(
                        text = message.text,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = message.timestamp,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    fontSize = 10.5.sp,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun BotMessageBubble(message: SimChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 14.dp,
                bottomStart = 14.dp,
                bottomEnd = 14.dp
            ),
            color = when {
                message.isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                message.isAiGenerated -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.surface
            },
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(min = 120.dp, max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (message.matchedRuleName != null || message.isAiGenerated) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (message.isAiGenerated) Icons.Default.AutoAwesome else Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (message.isAiGenerated) "Resposta assistida por IA (Gemini)" else "Regra: ${message.matchedRuleName}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                FormattedMessageText(text = message.text)

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = message.timestamp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun FormattedMessageText(text: String) {
    val lines = text.split("\n")
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lines.forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.contains("zoom.us")) {
                Text(
                    text = line,
                    color = LabCyanAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp
                )
            } else if (trimmed.startsWith("*") && trimmed.endsWith("*") && trimmed.length > 2) {
                Text(
                    text = trimmed.removeSurrounding("*"),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 19.sp
                )
            } else {
                Text(
                    text = line,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}
