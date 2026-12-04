package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject

data class MenuOption(
    val number: String = "1",
    val title: String = "",
    val description: String = "",
    val responseText: String = "",
    val subMenu: MenuDefinition? = null,
    val action: String = "DEFAULT" // "DEFAULT", "BACK", "CANCEL"
) {
    fun isBackOption(): Boolean = action.equals("BACK", ignoreCase = true) ||
            title.contains("voltar", ignoreCase = true) ||
            description.contains("voltar", ignoreCase = true) ||
            number.trim() == "0"

    fun isCancelOption(): Boolean = action.equals("CANCEL", ignoreCase = true) ||
            action.equals("EXIT", ignoreCase = true) ||
            title.contains("cancelar", ignoreCase = true) ||
            title.contains("encerrar", ignoreCase = true) ||
            title.contains("finalizar", ignoreCase = true) ||
            title.contains("sair", ignoreCase = true)

    fun matches(input: String): Boolean {
        val cleanInput = input.trim().lowercase()
            .replace("️⃣", "")
            .replace("opcao", "")
            .replace("opção", "")
            .replace("#", "")
            .trim()

        val cleanNum = number.trim().lowercase()
        if (cleanInput == cleanNum) return true

        if (isBackOption()) {
            val backWords = listOf("0", "zero", "voltar", "retornar", "anterior", "menu anterior")
            if (cleanInput in backWords) return true
        }

        if (isCancelOption()) {
            val cancelWords = listOf("cancelar", "cancela", "sair", "finalizar", "fim", "encerrar", "cancel")
            if (cleanInput in cancelWords) return true
        }

        // Match common words for numbers in Portuguese
        val numberWord = when (cleanNum) {
            "1" -> listOf("um", "primeiro", "primeira", "1")
            "2" -> listOf("dois", "segundo", "segunda", "2")
            "3" -> listOf("tres", "três", "terceiro", "terceira", "3")
            "4" -> listOf("quatro", "quarto", "quarta", "4")
            "5" -> listOf("cinco", "quinto", "quinta", "5")
            "6" -> listOf("seis", "sexto", "sexta", "6")
            "7" -> listOf("sete", "setimo", "sétimo", "7")
            "8" -> listOf("oito", "oitavo", "oitava", "8")
            "9" -> listOf("nove", "nono", "nona", "9")
            "0" -> listOf("zero", "inicio", "início", "voltar", "0")
            else -> emptyList()
        }
        if (numberWord.contains(cleanInput)) return true

        if (title.isNotBlank() && cleanInput.equals(title.trim(), ignoreCase = true)) {
            return true
        }

        if (description.isNotBlank() && cleanInput.equals(description.trim(), ignoreCase = true)) {
            return true
        }

        return false
    }
}

data class MenuDefinition(
    val header: String = "Aplicativos usados no salão",
    val options: List<MenuOption> = listOf(
        MenuOption(
            number = "1",
            title = "Nw Publisher",
            description = "Para enviar o relatório e ver as designações da reunião",
            subMenu = MenuDefinition(
                header = "Escolha o sistema do seu celular",
                options = listOf(
                    MenuOption(
                        number = "1",
                        title = "Para IOS",
                        description = "https://apps.apple.com/au/app/jws-publisher/id1561127070",
                        responseText = "https://apps.apple.com/au/app/jws-publisher/id1561127070"
                    ),
                    MenuOption(
                        number = "2",
                        title = "Para Android",
                        description = "https://play.google.com/store/apps/details?id=com.jwscheduler.jws",
                        responseText = "https://play.google.com/store/apps/details?id=com.jwscheduler.jws"
                    )
                ),
                footer = "Escolha um número"
            )
        ),
        MenuOption(
            number = "2",
            title = "De Casa em Casa",
            description = "Usado na pregação de casa em casa",
            responseText = "Acesse o aplicativo De Casa em Casa para suas atividades no ministério!"
        )
    ),
    val footer: String = "Escolha um número",
    val invalidOptionMessage: String = "⚠️ Opção inválida! Por favor, escolha um número válido.",
    val autoCloseOnSelection: Boolean = false
) {
    fun formatForWhatsApp(): String {
        val sb = StringBuilder()
        if (header.isNotBlank()) {
            sb.append(header.trim())
            sb.append("\n")
        }

        if (footer.isNotBlank()) {
            sb.append(footer.trim())
            sb.append("\n\n")
        } else {
            sb.append("\n")
        }

        options.forEach { opt ->
            val numStr = opt.number.trim().ifBlank { "1" }
            sb.append("$numStr. ${opt.title.trim()}\n")
            if (opt.description.isNotBlank()) {
                sb.append("${opt.description.trim()}\n")
            }
            sb.append("\n")
        }

        return sb.toString().trim()
    }

    fun findMatchingOption(input: String): MenuOption? {
        return options.firstOrNull { it.matches(input) }
    }

    fun toJson(): String {
        val root = JSONObject()
        root.put("header", header)
        root.put("footer", footer)
        root.put("invalidOptionMessage", invalidOptionMessage)
        root.put("autoCloseOnSelection", autoCloseOnSelection)

        val arr = JSONArray()
        options.forEach { opt ->
            val obj = JSONObject()
            obj.put("number", opt.number)
            obj.put("title", opt.title)
            obj.put("description", opt.description)
            obj.put("responseText", opt.responseText)
            obj.put("action", opt.action)
            if (opt.subMenu != null) {
                obj.put("subMenu", JSONObject(opt.subMenu.toJson()))
            }
            arr.put(obj)
        }
        root.put("options", arr)
        return root.toString()
    }

    companion object {
        fun fromJson(jsonStr: String?): MenuDefinition {
            if (jsonStr.isNullOrBlank()) return MenuDefinition()
            return try {
                val root = JSONObject(jsonStr)
                val header = root.optString("header", root.optString("headerText", "Menu de Opções"))
                val footer = root.optString("footer", root.optString("footerText", "Escolha um número"))
                val invalidMessage = root.optString(
                    "invalidOptionMessage",
                    root.optString("invalidMessage", "⚠️ Opção inválida! Por favor, escolha um número válido.")
                )
                val autoClose = root.optBoolean("autoCloseOnSelection", false)

                val optionsList = mutableListOf<MenuOption>()
                val arr = root.optJSONArray("options")
                    ?: root.optJSONArray("menuOptions")
                    ?: root.optJSONArray("items")

                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)

                        // Recursively resolve subMenu supporting nested objects, strings, and alternative keys
                        val subMenuDef = when {
                            obj.optJSONObject("subMenu") != null -> fromJson(obj.getJSONObject("subMenu").toString())
                            obj.optJSONObject("submenu") != null -> fromJson(obj.getJSONObject("submenu").toString())
                            obj.optJSONObject("sub_menu") != null -> fromJson(obj.getJSONObject("sub_menu").toString())
                            obj.optJSONObject("subMenuDef") != null -> fromJson(obj.getJSONObject("subMenuDef").toString())
                            obj.optString("subMenu", "").isNotBlank() -> try { fromJson(obj.optString("subMenu")) } catch (_: Exception) { null }
                            obj.optString("submenu", "").isNotBlank() -> try { fromJson(obj.optString("submenu")) } catch (_: Exception) { null }
                            obj.optString("sub_menu", "").isNotBlank() -> try { fromJson(obj.optString("sub_menu")) } catch (_: Exception) { null }
                            else -> null
                        }

                        val optNum = when {
                            obj.has("number") && obj.optString("number").isNotBlank() -> obj.optString("number")
                            obj.has("key") && obj.optString("key").isNotBlank() -> obj.optString("key")
                            obj.has("option") && obj.optString("option").isNotBlank() -> obj.optString("option")
                            else -> "${i + 1}"
                        }

                        val optTitle = when {
                            obj.has("title") -> obj.optString("title")
                            obj.has("name") -> obj.optString("name")
                            obj.has("text") -> obj.optString("text")
                            obj.has("label") -> obj.optString("label")
                            else -> ""
                        }

                        val optDesc = when {
                            obj.has("description") -> obj.optString("description")
                            obj.has("desc") -> obj.optString("desc")
                            else -> ""
                        }

                        val optResp = when {
                            obj.has("responseText") -> obj.optString("responseText")
                            obj.has("response") -> obj.optString("response")
                            obj.has("reply") -> obj.optString("reply")
                            else -> ""
                        }

                        val optAction = when {
                            obj.has("action") && obj.optString("action").isNotBlank() -> obj.optString("action")
                            optTitle.contains("voltar", ignoreCase = true) || optDesc.contains("voltar", ignoreCase = true) || optNum.trim() == "0" -> "BACK"
                            optTitle.contains("cancelar", ignoreCase = true) || optTitle.contains("encerrar", ignoreCase = true) || optTitle.contains("sair", ignoreCase = true) -> "CANCEL"
                            else -> "DEFAULT"
                        }

                        optionsList.add(
                            MenuOption(
                                number = optNum,
                                title = optTitle,
                                description = optDesc,
                                responseText = optResp,
                                subMenu = subMenuDef,
                                action = optAction
                            )
                        )
                    }
                }
                MenuDefinition(
                    header = header,
                    options = optionsList,
                    footer = footer,
                    invalidOptionMessage = invalidMessage,
                    autoCloseOnSelection = autoClose
                )
            } catch (_: Exception) {
                MenuDefinition()
            }
        }
    }
}
