package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 10,
    val matchType: String = "CONTAINS",
    val responseType: String = "TEXT",
    val responseText: String,
    val menuData: String = "",
    val delayMin: Int = 2,
    val delayMax: Int = 4,
    val applyToGroups: Boolean = false,
    val applyToPrivate: Boolean = true,
    val recipientTarget: String = "INDIVIDUALS", // INDIVIDUALS, GROUPS, BOTH
    val specificContactsType: String = "CONTAINS", // CONTAINS, EQUALS
    val specificContacts: String = "",
    val ignoredContactsType: String = "CONTAINS", // CONTAINS, EQUALS
    val ignoredContacts: String = "",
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
