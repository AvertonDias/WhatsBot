package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.MenuDefinition
import com.example.domain.model.MenuOption

val WhatsAppTealHeader = Color(0xFF005C53)
val WhatsAppBubbleGreen = Color(0xFFD9FDD3)
val WhatsAppTextDark = Color(0xFF111B21)
val WhatsAppSubmenuText = Color(0xFF008069)
val TreeLineColor = Color(0xFFCBD5E1)
val ParentBreadcrumbBg = Color(0xFFE9EDEF)

private fun getMenuAt(root: MenuDefinition, path: List<Int>): MenuDefinition {
    var curr = root
    for (idx in path) {
        val opt = curr.options.getOrNull(idx)
        if (opt != null && opt.subMenu != null) {
            curr = opt.subMenu
        } else {
            break
        }
    }
    return curr
}

private fun updateMenuAt(root: MenuDefinition, path: List<Int>, updated: MenuDefinition): MenuDefinition {
    if (path.isEmpty()) return updated
    val head = path.first()
    val tail = path.drop(1)
    val options = root.options.toMutableList()
    if (head in options.indices) {
        val currentOpt = options[head]
        val existingSub = currentOpt.subMenu ?: MenuDefinition(
            header = "Menu: ${currentOpt.title.ifBlank { "Opção ${currentOpt.number}" }}",
            footer = "Escolha um número",
            options = emptyList()
        )
        val newSub = updateMenuAt(existingSub, tail, updated)
        options[head] = currentOpt.copy(subMenu = newSub)
    }
    return root.copy(options = options)
}

private fun getParentInfo(root: MenuDefinition, path: List<Int>): Pair<String, String?>? {
    if (path.isEmpty()) return null
    var curr = root
    var lastTitle = ""
    var lastDesc: String? = null
    for (idx in path) {
        val opt = curr.options.getOrNull(idx) ?: break
        lastTitle = opt.title.ifBlank { "Opção ${opt.number}" }
        lastDesc = opt.description.ifBlank { null }
        curr = opt.subMenu ?: break
    }
    return Pair(lastTitle, lastDesc)
}

@Composable
fun VisualMenuTreeEditor(
    rootMenu: MenuDefinition,
    onMenuChanged: (MenuDefinition) -> Unit,
    modifier: Modifier = Modifier
) {
    // Navigation stack: emptyList() = root menu, [0] = submenu of option 0, [0, 1] = deeper submenu, etc.
    var stackPath by remember { mutableStateOf(listOf<Int>()) }

    val currentMenu = remember(rootMenu, stackPath) {
        getMenuAt(rootMenu, stackPath)
    }
    val isSubmenuLevel = stackPath.isNotEmpty()
    val parentInfo = remember(rootMenu, stackPath) {
        getParentInfo(rootMenu, stackPath)
    }

    // State for editing dialogs
    var editingHeaderFooter by remember { mutableStateOf(false) }
    var editingOptionIndex by remember { mutableStateOf<Int?>(null) }

    fun updateCurrentMenu(updated: MenuDefinition) {
        val newRoot = updateMenuAt(rootMenu, stackPath, updated)
        onMenuChanged(newRoot)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF4F6F8))
    ) {
        // WhatsApp Style Header Bar
        Surface(
            color = WhatsAppTealHeader,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSubmenuLevel) {
                        IconButton(
                            onClick = {
                                if (stackPath.isNotEmpty()) {
                                    stackPath = stackPath.dropLast(1)
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar ao Menu Anterior",
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isSubmenuLevel) "Submenu: ${parentInfo?.first ?: "Opções"}" else "Editor de Menu Interativo",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isSubmenuLevel) {
                    TextButton(
                        onClick = { stackPath = emptyList() }
                    ) {
                        Text("MENU INICIAL", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Main Tree View Scrollable Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // If Submenu level, display Top Parent Breadcrumb Card
            if (isSubmenuLevel && parentInfo != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ParentBreadcrumbBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Submenu da opção: \"${parentInfo.first}\"",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = WhatsAppTextDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Toque em ⬅ acima ou no botão para voltar",
                                fontSize = 11.sp,
                                color = Color(0xFF667781)
                            )
                        }
                        TextButton(
                            onClick = { stackPath = stackPath.dropLast(1) }
                        ) {
                            Text("VOLTAR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WhatsAppSubmenuText)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Root / Header Bubble Card
            var showHeaderMenu by remember { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = WhatsAppBubbleGreen)
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Column(modifier = Modifier.padding(end = 28.dp)) {
                        Text(
                            text = currentMenu.header.ifBlank { "Cabeçalho do Menu (Toque ⋮ para editar)" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WhatsAppTextDark
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currentMenu.footer.ifBlank { "Escolha uma opção digitando o número" },
                            fontSize = 13.sp,
                            color = Color(0xFF54656F)
                        )
                    }

                    Box(modifier = Modifier.align(Alignment.TopEnd)) {
                        IconButton(
                            onClick = { showHeaderMenu = true },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opções do Cabeçalho",
                                tint = Color(0xFF54656F)
                            )
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Editar Cabeçalho e Rodapé") },
                                onClick = {
                                    showHeaderMenu = false
                                    editingHeaderFooter = true
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tree Branch Items
            val options = currentMenu.options
            Box(modifier = Modifier.fillMaxWidth()) {
                // Draw Left Trunk Line
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(start = 20.dp)
                ) {
                    val x = 0f
                    drawLine(
                        color = TreeLineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height - 24.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                Column(modifier = Modifier.padding(start = 20.dp)) {
                    options.forEachIndexed { index, option ->
                        var showOptionMenu by remember { mutableStateOf(false) }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            // Horizontal Branch Line
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawLine(
                                    color = TreeLineColor,
                                    start = Offset(0f, 28.dp.toPx()),
                                    end = Offset(20.dp.toPx(), 28.dp.toPx()),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }

                            // Option Card Bubble
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = WhatsAppBubbleGreen)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "${option.number}. ${option.title.ifBlank { "Opção ${option.number}" }}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = WhatsAppTextDark,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Box {
                                            IconButton(
                                                onClick = { showOptionMenu = true },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = "Mais opções",
                                                    tint = Color(0xFF54656F)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showOptionMenu,
                                                onDismissRequest = { showOptionMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Editar Opção") },
                                                    onClick = {
                                                        showOptionMenu = false
                                                        editingOptionIndex = index
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Excluir Opção", color = MaterialTheme.colorScheme.error) },
                                                    onClick = {
                                                        showOptionMenu = false
                                                        val mutable = options.toMutableList()
                                                        mutable.removeAt(index)
                                                        val renumbered = mutable.mapIndexed { idx, opt ->
                                                            opt.copy(number = (idx + 1).toString())
                                                        }
                                                        updateCurrentMenu(currentMenu.copy(options = renumbered))
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    if (option.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = option.description,
                                            fontSize = 12.sp,
                                            color = Color(0xFF54656F),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    val hasSub = option.subMenu != null && option.subMenu.options.isNotEmpty()

                                    // Status preview: Back/Cancel action badge, Submenu badge, or response text
                                    when {
                                        option.isBackOption() -> {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFFE0F2FE),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "↩️ Ação: Voltar ao menu anterior",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0369A1),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        option.isCancelOption() -> {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFFFEE2E2),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "❌ Ação: Cancelar / Encerrar menu",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFB91C1C),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        option.subMenu != null && option.subMenu.options.isNotEmpty() -> {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = WhatsAppSubmenuText.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        stackPath = stackPath + index
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "📂 Submenu (${option.subMenu!!.options.size} opções) — Toque para ver",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = WhatsAppSubmenuText
                                                    )
                                                }
                                            }
                                        }
                                        else -> {
                                            val displayResp = option.responseText.ifBlank {
                                                option.description.ifBlank { option.title.ifBlank { "Resposta automática" } }
                                            }
                                            Text(
                                                text = "💬 Resposta: $displayResp",
                                                fontSize = 11.sp,
                                                color = Color(0xFF3B4A54),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Action buttons: Submenu & Edit
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (hasSub) "ABRIR SUBMENU ➔" else "+ SUBMENU",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = WhatsAppSubmenuText,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .clickable {
                                                    val existingSub = option.subMenu ?: MenuDefinition(
                                                        header = "Menu: ${option.title.ifBlank { "Opção ${option.number}" }}",
                                                        footer = "Escolha um número",
                                                        options = listOf(
                                                            MenuOption(number = "1", title = "Opção 1", responseText = "Resposta da opção 1"),
                                                            MenuOption(number = "2", title = "Opção 2", responseText = "Resposta da opção 2")
                                                        )
                                                    )
                                                    val updatedOptions = options.toMutableList()
                                                    updatedOptions[index] = option.copy(subMenu = existingSub)
                                                    updateCurrentMenu(currentMenu.copy(options = updatedOptions))
                                                    stackPath = stackPath + index
                                                }
                                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                        )

                                        Text(
                                            text = "EDITAR",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = Color(0xFF54656F),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .clickable {
                                                    editingOptionIndex = index
                                                }
                                                .padding(vertical = 4.dp, horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Empty state hint
                    if (options.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.85f))
                            ) {
                                Text(
                                    text = "Nenhuma opção cadastrada ainda. Toque em '+ ADICIONAR OPÇÃO' abaixo.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF667781),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Quick Action Buttons: ADICIONAR OPÇÃO, VOLTAR, CANCELAR
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawLine(
                                color = TreeLineColor,
                                start = Offset(0f, 24.dp.toPx()),
                                end = Offset(20.dp.toPx(), 24.dp.toPx()),
                                strokeWidth = 2.dp.toPx()
                            )
                        }

                        Column(
                            modifier = Modifier
                                .padding(start = 20.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, TreeLineColor, RoundedCornerShape(8.dp))
                                        .clickable {
                                            val nextNum = (options.size + 1).toString()
                                            val newOpt = MenuOption(
                                                number = nextNum,
                                                title = "Opção $nextNum",
                                                description = "",
                                                responseText = "Você selecionou a opção $nextNum",
                                                action = "DEFAULT"
                                            )
                                            val newOptions = options + newOpt
                                            updateCurrentMenu(currentMenu.copy(options = newOptions))
                                            editingOptionIndex = options.size
                                        }
                                        .testTag("add_tree_option_button"),
                                    color = Color.White
                                ) {
                                    Text(
                                        text = "+ ADICIONAR OPÇÃO",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WhatsAppSubmenuText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, Color(0xFFBAE6FD), RoundedCornerShape(8.dp))
                                        .clickable {
                                            val hasZero = options.any { it.number.trim() == "0" }
                                            val backNum = if (!hasZero) "0" else (options.size + 1).toString()
                                            val newOpt = MenuOption(
                                                number = backNum,
                                                title = "Voltar ao menu anterior",
                                                description = "Retorna para o menu anterior",
                                                responseText = "Retornando ao menu anterior...",
                                                action = "BACK"
                                            )
                                            val newOptions = options + newOpt
                                            updateCurrentMenu(currentMenu.copy(options = newOptions))
                                        }
                                        .testTag("add_tree_back_option_button"),
                                    color = Color(0xFFF0F9FF)
                                ) {
                                    Text(
                                        text = "↩️ + OPÇÃO VOLTAR",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0284C7),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, Color(0xFFFECACA), RoundedCornerShape(8.dp))
                                    .clickable {
                                        val hasZero = options.any { it.number.trim() == "0" }
                                        val hasNine = options.any { it.number.trim() == "9" }
                                        val cancelNum = if (!hasNine) "9" else if (!hasZero) "0" else (options.size + 1).toString()
                                        val newOpt = MenuOption(
                                            number = cancelNum,
                                            title = "Cancelar atendimento",
                                            description = "Encerra o menu interativo",
                                            responseText = "Atendimento finalizado. Se precisar de mais alguma informação, basta enviar uma mensagem! 👋",
                                            action = "CANCEL"
                                        )
                                        val newOptions = options + newOpt
                                        updateCurrentMenu(currentMenu.copy(options = newOptions))
                                    }
                                    .testTag("add_tree_cancel_option_button"),
                                color = Color(0xFFFEF2F2)
                            ) {
                                Text(
                                    text = "❌ + OPÇÃO CANCELAR / ENCERRAR ATENDIMENTO",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog: Edit Header and Footer
    if (editingHeaderFooter) {
        var newHeader by remember(currentMenu.header) { mutableStateOf(currentMenu.header) }
        var newFooter by remember(currentMenu.footer) { mutableStateOf(currentMenu.footer) }

        AlertDialog(
            onDismissRequest = { editingHeaderFooter = false },
            title = { Text("Editar Cabeçalho e Rodapé") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newHeader,
                        onValueChange = { newHeader = it },
                        label = { Text("Cabeçalho / Título do Menu") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newFooter,
                        onValueChange = { newFooter = it },
                        label = { Text("Rodapé / Instrução de escolha") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editingHeaderFooter = false
                        updateCurrentMenu(
                            currentMenu.copy(
                                header = newHeader.trim(),
                                footer = newFooter.trim()
                            )
                        )
                    }
                ) {
                    Text("SALVAR", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingHeaderFooter = false }) {
                    Text("CANCELAR")
                }
            }
        )
    }

    // Dialog: Edit Option
    editingOptionIndex?.let { index ->
        val opt = currentMenu.options.getOrNull(index)
        if (opt != null) {
            val hasSubmenu = opt.subMenu != null && opt.subMenu.options.isNotEmpty()
            var actionInput by remember(index, opt) { mutableStateOf(opt.action) }
            var numberInput by remember(index, opt) { mutableStateOf(opt.number) }
            var titleInput by remember(index, opt) { mutableStateOf(opt.title) }
            var descInput by remember(index, opt) { mutableStateOf(opt.description) }
            var responseInput by remember(index, opt) { mutableStateOf(opt.responseText) }

            AlertDialog(
                onDismissRequest = { editingOptionIndex = null },
                title = { Text("Editar Opção ${opt.number}") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = "Tipo de Opção:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF475569)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (actionInput == "DEFAULT") WhatsAppSubmenuText else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        actionInput = "DEFAULT"
                                    }
                            ) {
                                Text(
                                    text = "💬 Normal",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (actionInput == "DEFAULT") Color.White else Color(0xFF475569),
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (actionInput == "BACK") Color(0xFF0284C7) else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        actionInput = "BACK"
                                        if (numberInput.isBlank() || numberInput.all { it.isDigit() }) {
                                            numberInput = "0"
                                        }
                                        if (titleInput.isBlank() || titleInput.startsWith("Opção")) {
                                            titleInput = "Voltar ao menu anterior"
                                        }
                                        if (descInput.isBlank()) {
                                            descInput = "Retorna para as opções anteriores"
                                        }
                                        if (responseInput.isBlank() || responseInput.startsWith("Você selecionou")) {
                                            responseInput = "Retornando ao menu anterior..."
                                        }
                                    }
                            ) {
                                Text(
                                    text = "↩️ Voltar",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (actionInput == "BACK") Color.White else Color(0xFF475569),
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (actionInput == "CANCEL") Color(0xFFDC2626) else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        actionInput = "CANCEL"
                                        if (numberInput.isBlank() || numberInput.all { it.isDigit() }) {
                                            numberInput = "9"
                                        }
                                        if (titleInput.isBlank() || titleInput.startsWith("Opção")) {
                                            titleInput = "Cancelar atendimento"
                                        }
                                        if (descInput.isBlank()) {
                                            descInput = "Encerra o menu interativo"
                                        }
                                        if (responseInput.isBlank() || responseInput.startsWith("Você selecionou")) {
                                            responseInput = "Atendimento finalizado. Se precisar de mais alguma informação, basta enviar uma mensagem! 👋"
                                        }
                                    }
                            ) {
                                Text(
                                    text = "❌ Cancelar",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (actionInput == "CANCEL") Color.White else Color(0xFF475569),
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = numberInput,
                            onValueChange = { numberInput = it },
                            label = { Text("Número / Tecla da Opção (ex: 1, 2, 0, 9)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text("Título da Opção") },
                            placeholder = { Text("Ex: Falar com Suporte") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = descInput,
                            onValueChange = { descInput = it },
                            label = { Text("Descrição adicional (Opcional)") },
                            placeholder = { Text("Ex: Horário comercial das 8h às 18h") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = responseInput,
                            onValueChange = { responseInput = it },
                            label = {
                                Text(
                                    when {
                                        actionInput == "BACK" -> "Mensagem ao retornar (ou deixe padrão)"
                                        actionInput == "CANCEL" -> "Mensagem de encerramento enviada ao cliente"
                                        hasSubmenu -> "Resposta final (Opcional - esta opção já abre um Submenu)"
                                        else -> "Resposta final enviada ao cliente"
                                    }
                                )
                            },
                            placeholder = { Text("Ex: Um atendente falará com você em instantes!") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            editingOptionIndex = null
                            val effectiveTitle = titleInput.trim().ifBlank { opt.title.ifBlank { "Opção ${opt.number}" } }
                            val effectiveDesc = descInput.trim()
                            val effectiveResponse = if (responseInput.isNotBlank()) {
                                responseInput.trim()
                            } else if (actionInput == "BACK") {
                                "Retornando ao menu anterior..."
                            } else if (actionInput == "CANCEL") {
                                "Atendimento finalizado. Se precisar de mais alguma informação, basta enviar uma mensagem! 👋"
                            } else if (hasSubmenu) {
                                ""
                            } else if (effectiveDesc.isNotBlank()) {
                                effectiveDesc
                            } else {
                                "Você selecionou a opção: $effectiveTitle"
                            }

                            val mutable = currentMenu.options.toMutableList()
                            mutable[index] = opt.copy(
                                number = numberInput.trim().ifBlank { (index + 1).toString() },
                                title = effectiveTitle,
                                description = effectiveDesc,
                                responseText = effectiveResponse,
                                action = actionInput
                            )
                            updateCurrentMenu(currentMenu.copy(options = mutable))
                        }
                    ) {
                        Text("SALVAR", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingOptionIndex = null }) {
                        Text("CANCELAR")
                    }
                }
            )
        }
    }
}
