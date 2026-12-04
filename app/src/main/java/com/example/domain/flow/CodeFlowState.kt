package com.example.domain.flow

import com.example.domain.spreadsheet.MemberRecord

sealed class FlowState {
    object Idle : FlowState()

    data class WaitingDestination(
        val requesterMember: MemberRecord
    ) : FlowState()

    data class WaitingOtherPersonName(
        val requesterMember: MemberRecord
    ) : FlowState()

    data class WaitingPersonChoice(
        val requesterMember: MemberRecord,
        val matchedCandidates: List<MemberRecord>
    ) : FlowState()
}

data class CodeFlowSession(
    val contactIdentifier: String,
    val state: FlowState,
    val customTemplate: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
