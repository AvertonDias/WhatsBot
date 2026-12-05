package com.example.domain.model

import com.example.domain.spreadsheet.SpreadsheetLookupResult

data class Reply(
    val text: String,
    val delayMs: Long,
    val followUpText: String? = null,
    val followUpDelayMs: Long = 2000L,
    val pendingDisambiguationCandidates: List<SpreadsheetLookupResult> = emptyList()
)
