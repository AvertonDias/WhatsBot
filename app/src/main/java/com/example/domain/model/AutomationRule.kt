package com.example.domain.model

data class AutomationRule(
    val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 10,
    val matchType: MatchType = MatchType.CONTAINS,
    val patterns: List<String> = emptyList(),
    val responseType: String = "TEXT",
    val responseText: String,
    val menuData: String = "",
    val delayMin: Int = 2,
    val delayMax: Int = 4,
    val applyToGroups: Boolean = false,
    val applyToPrivate: Boolean = true,
    val recipientTarget: String = "INDIVIDUALS", // INDIVIDUALS, GROUPS, BOTH
    val specificContactsType: String = "CONTAINS", // CONTAINS, EQUALS
    val specificContacts: String = "", // Comma-separated list
    val ignoredContactsType: String = "CONTAINS", // CONTAINS, EQUALS
    val ignoredContacts: String = "", // Comma-separated list
    val connectToSpreadsheet: Boolean = false,
    val spreadsheetUrl: String = "",
    val spreadsheetIdColumn: String = "",
    val spreadsheetResultColumn: String = "",
    val scheduleEnabled: Boolean = false,
    val startTime: String? = null,
    val endTime: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
