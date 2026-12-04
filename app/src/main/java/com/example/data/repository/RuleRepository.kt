package com.example.data.repository

import com.example.data.database.PatternDao
import com.example.data.database.RuleDao
import com.example.data.entity.RuleEntity
import com.example.data.entity.RulePatternEntity
import com.example.domain.model.AutomationRule
import com.example.domain.model.MatchType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RuleRepository(
    private val ruleDao: RuleDao,
    private val patternDao: PatternDao
) {

    fun getAllRules(): Flow<List<AutomationRule>> {
        return ruleDao.getAllRules().map { rules ->
            rules.map { ruleEntity ->
                val patterns = patternDao.getPatternsForRuleSync(ruleEntity.id).map { it.pattern }
                ruleEntity.toDomain(patterns)
            }
        }
    }

    suspend fun getAllRulesSync(): List<AutomationRule> {
        val rules = ruleDao.getAllRulesSync()
        return rules.map { ruleEntity ->
            val patterns = patternDao.getPatternsForRuleSync(ruleEntity.id).map { it.pattern }
            ruleEntity.toDomain(patterns)
        }
    }

    suspend fun getEnabledRulesSync(): List<AutomationRule> {
        val rules = ruleDao.getEnabledRulesSync()
        return rules.map { ruleEntity ->
            val patterns = patternDao.getPatternsForRuleSync(ruleEntity.id).map { it.pattern }
            ruleEntity.toDomain(patterns)
        }
    }

    suspend fun getRuleById(id: Long): AutomationRule? {
        val ruleEntity = ruleDao.getRuleById(id) ?: return null
        val patterns = patternDao.getPatternsForRuleSync(id).map { it.pattern }
        return ruleEntity.toDomain(patterns)
    }

    fun getActiveRulesCount(): Flow<Int> = ruleDao.getActiveRulesCount()

    suspend fun saveRule(rule: AutomationRule): Long {
        val entity = RuleEntity(
            id = rule.id,
            name = rule.name,
            enabled = rule.enabled,
            priority = rule.priority,
            matchType = rule.matchType.name,
            responseType = rule.responseType,
            responseText = rule.responseText,
            menuData = rule.menuData,
            delayMin = rule.delayMin,
            delayMax = rule.delayMax,
            applyToGroups = rule.applyToGroups,
            applyToPrivate = rule.applyToPrivate,
            recipientTarget = rule.recipientTarget,
            specificContactsType = rule.specificContactsType,
            specificContacts = rule.specificContacts,
            ignoredContactsType = rule.ignoredContactsType,
            ignoredContacts = rule.ignoredContacts,
            connectToSpreadsheet = rule.connectToSpreadsheet,
            spreadsheetUrl = rule.spreadsheetUrl,
            spreadsheetIdColumn = rule.spreadsheetIdColumn,
            spreadsheetResultColumn = rule.spreadsheetResultColumn,
            scheduleEnabled = rule.scheduleEnabled,
            startTime = rule.startTime,
            endTime = rule.endTime,
            createdAt = if (rule.id == 0L) System.currentTimeMillis() else rule.createdAt,
            updatedAt = System.currentTimeMillis()
        )

        val ruleId = if (rule.id == 0L) {
            ruleDao.insertRule(entity)
        } else {
            ruleDao.updateRule(entity)
            rule.id
        }

        // Update patterns
        patternDao.deletePatternsForRule(ruleId)
        val patternEntities = rule.patterns
            .filter { it.isNotBlank() }
            .map { RulePatternEntity(ruleId = ruleId, pattern = it.trim()) }
        if (patternEntities.isNotEmpty()) {
            patternDao.insertPatterns(patternEntities)
        }

        return ruleId
    }

    suspend fun setRuleEnabled(id: Long, enabled: Boolean) {
        ruleDao.setRuleEnabled(id, enabled)
    }

    suspend fun deleteRule(id: Long) {
        patternDao.deletePatternsForRule(id)
        ruleDao.deleteRule(id)
    }

    suspend fun duplicateRule(id: Long): Long? {
        val original = getRuleById(id) ?: return null
        val copy = original.copy(
            id = 0,
            name = "${original.name} (Cópia)",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        return saveRule(copy)
    }

    suspend fun exportRulesToJson(): String {
        val rules = getAllRulesSync()
        val jsonArray = org.json.JSONArray()
        for (rule in rules) {
            val obj = org.json.JSONObject()
            obj.put("name", rule.name)
            obj.put("enabled", rule.enabled)
            obj.put("priority", rule.priority)
            obj.put("matchType", rule.matchType.name)
            obj.put("responseType", rule.responseType)

            // Interactive Menu export handling: guarantee all options, submenus and formatting are fully exported
            val isMenuType = rule.responseType.equals("MENU", ignoreCase = true)
            val rawMenu = if (rule.menuData.isNotBlank()) rule.menuData else if (isMenuType) rule.responseText else ""

            if (isMenuType || rawMenu.isNotBlank()) {
                val menuDef = com.example.domain.model.MenuDefinition.fromJson(rawMenu)
                val menuJsonStr = menuDef.toJson()
                obj.put("menuData", menuJsonStr)

                try {
                    val menuJsonObj = org.json.JSONObject(menuJsonStr)
                    obj.put("interactiveMenu", menuJsonObj)
                    obj.put("menuDefinition", menuJsonObj)
                } catch (_: Exception) {}

                val formattedText = if (rule.responseText.isNotBlank() && !rule.responseText.trim().startsWith("{")) {
                    rule.responseText
                } else {
                    menuDef.formatForWhatsApp()
                }
                obj.put("responseText", formattedText)
            } else {
                obj.put("menuData", "")
                obj.put("responseText", rule.responseText)
            }

            obj.put("delayMin", rule.delayMin)
            obj.put("delayMax", rule.delayMax)
            obj.put("applyToGroups", rule.applyToGroups)
            obj.put("applyToPrivate", rule.applyToPrivate)
            obj.put("recipientTarget", rule.recipientTarget)
            obj.put("specificContactsType", rule.specificContactsType)
            obj.put("specificContacts", rule.specificContacts)
            obj.put("ignoredContactsType", rule.ignoredContactsType)
            obj.put("ignoredContacts", rule.ignoredContacts)
            obj.put("connectToSpreadsheet", rule.connectToSpreadsheet)
            obj.put("spreadsheetUrl", rule.spreadsheetUrl)
            obj.put("spreadsheetIdColumn", rule.spreadsheetIdColumn)
            obj.put("spreadsheetResultColumn", rule.spreadsheetResultColumn)
            obj.put("scheduleEnabled", rule.scheduleEnabled)
            obj.put("startTime", rule.startTime ?: "")
            obj.put("endTime", rule.endTime ?: "")

            val patternsArray = org.json.JSONArray()
            for (p in rule.patterns) {
                patternsArray.put(p)
            }
            obj.put("patterns", patternsArray)
            jsonArray.put(obj)
        }

        val rootObj = org.json.JSONObject()
        rootObj.put("appName", "WhatsBot")
        rootObj.put("backupVersion", 3)
        rootObj.put("exportDate", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date()))
        rootObj.put("totalRules", rules.size)
        rootObj.put("rules", jsonArray)

        return rootObj.toString(2)
    }

    suspend fun importRulesFromJson(json: String): Result<Int> {
        return try {
            val trimmed = json.trim()
            val jsonArray = if (trimmed.startsWith("{")) {
                val rootObj = org.json.JSONObject(trimmed)
                if (rootObj.has("rules")) {
                    rootObj.getJSONArray("rules")
                } else {
                    org.json.JSONArray().put(rootObj)
                }
            } else {
                org.json.JSONArray(trimmed)
            }

            var count = 0
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val patternsList = mutableListOf<String>()
                val patternsArray = obj.optJSONArray("patterns")
                if (patternsArray != null) {
                    for (j in 0 until patternsArray.length()) {
                        val p = patternsArray.optString(j, "").trim()
                        if (p.isNotEmpty()) patternsList.add(p)
                    }
                }

                val matchTypeStr = obj.optString("matchType", "CONTAINS")
                val matchType = MatchType.fromString(matchTypeStr)
                val responseType = obj.optString("responseType", "TEXT")
                val responseText = obj.optString("responseText", obj.optString("reply", ""))

                // Robust extraction of interactive menu and all nested submenus
                var menuData = ""
                when {
                    obj.optJSONObject("menuDefinition") != null -> {
                        menuData = obj.getJSONObject("menuDefinition").toString()
                    }
                    obj.optJSONObject("interactiveMenu") != null -> {
                        menuData = obj.getJSONObject("interactiveMenu").toString()
                    }
                    obj.optJSONObject("menuData") != null -> {
                        menuData = obj.getJSONObject("menuData").toString()
                    }
                    obj.optJSONObject("menu") != null -> {
                        menuData = obj.getJSONObject("menu").toString()
                    }
                    obj.optString("menuData", "").isNotBlank() -> {
                        menuData = obj.optString("menuData", "")
                    }
                    obj.optString("interactiveMenu", "").isNotBlank() -> {
                        menuData = obj.optString("interactiveMenu", "")
                    }
                    obj.optString("menuDefinition", "").isNotBlank() -> {
                        menuData = obj.optString("menuDefinition", "")
                    }
                    responseType.equals("MENU", ignoreCase = true) && responseText.trim().startsWith("{") -> {
                        menuData = responseText.trim()
                    }
                    responseType.equals("MENU", ignoreCase = true) && obj.optJSONArray("options") != null -> {
                        val menuDef = com.example.domain.model.MenuDefinition.fromJson(obj.toString())
                        menuData = menuDef.toJson()
                    }
                }

                var finalResponseText = responseText
                if (responseType.equals("MENU", ignoreCase = true)) {
                    if (menuData.isNotBlank()) {
                        try {
                            val parsedDef = com.example.domain.model.MenuDefinition.fromJson(menuData)
                            menuData = parsedDef.toJson()
                            if (finalResponseText.isBlank() || finalResponseText.trim().startsWith("{")) {
                                finalResponseText = parsedDef.formatForWhatsApp()
                            }
                        } catch (_: Exception) {}
                    }
                }

                val rule = AutomationRule(
                    name = obj.optString("name", "Regra Importada"),
                    enabled = obj.optBoolean("enabled", true),
                    priority = obj.optInt("priority", 10),
                    matchType = matchType,
                    patterns = patternsList,
                    responseType = responseType,
                    responseText = finalResponseText,
                    menuData = menuData,
                    delayMin = obj.optInt("delayMin", 2),
                    delayMax = obj.optInt("delayMax", 4),
                    applyToGroups = obj.optBoolean("applyToGroups", false),
                    applyToPrivate = obj.optBoolean("applyToPrivate", true),
                    recipientTarget = obj.optString("recipientTarget", "INDIVIDUALS"),
                    specificContactsType = obj.optString("specificContactsType", "CONTAINS"),
                    specificContacts = obj.optString("specificContacts", ""),
                    ignoredContactsType = obj.optString("ignoredContactsType", "CONTAINS"),
                    ignoredContacts = obj.optString("ignoredContacts", ""),
                    connectToSpreadsheet = obj.optBoolean("connectToSpreadsheet", false),
                    spreadsheetUrl = obj.optString("spreadsheetUrl", ""),
                    spreadsheetIdColumn = obj.optString("spreadsheetIdColumn", ""),
                    spreadsheetResultColumn = obj.optString("spreadsheetResultColumn", ""),
                    scheduleEnabled = obj.optBoolean("scheduleEnabled", false),
                    startTime = obj.optString("startTime").takeIf { it.isNotBlank() },
                    endTime = obj.optString("endTime").takeIf { it.isNotBlank() }
                )
                saveRule(rule)
                count++
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun RuleEntity.toDomain(patterns: List<String>): AutomationRule {
        val mType = MatchType.fromString(matchType)
        return AutomationRule(
            id = id,
            name = name,
            enabled = enabled,
            priority = priority,
            matchType = mType,
            patterns = patterns,
            responseType = responseType,
            responseText = responseText,
            menuData = menuData,
            delayMin = delayMin,
            delayMax = delayMax,
            applyToGroups = applyToGroups,
            applyToPrivate = applyToPrivate,
            recipientTarget = recipientTarget,
            specificContactsType = specificContactsType,
            specificContacts = specificContacts,
            ignoredContactsType = ignoredContactsType,
            ignoredContacts = ignoredContacts,
            connectToSpreadsheet = connectToSpreadsheet,
            spreadsheetUrl = spreadsheetUrl,
            spreadsheetIdColumn = spreadsheetIdColumn,
            spreadsheetResultColumn = spreadsheetResultColumn,
            scheduleEnabled = scheduleEnabled,
            startTime = startTime,
            endTime = endTime,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}
