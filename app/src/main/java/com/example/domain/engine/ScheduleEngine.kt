package com.example.domain.engine

import com.example.domain.model.AutomationRule
import com.example.utils.DateUtils

class ScheduleEngine {

    /**
     * Checks if the rule is allowed to run at the given timestamp based on its schedule.
     */
    fun isRuleWithinSchedule(
        rule: AutomationRule,
        nowTimestamp: Long = System.currentTimeMillis()
    ): Boolean {
        if (!rule.scheduleEnabled) return true

        val start = rule.startTime
        val end = rule.endTime
        if (start.isNullOrBlank() || end.isNullOrBlank()) return true

        val currentTime = DateUtils.formatTime(nowTimestamp)
        return DateUtils.isTimeBetween(currentTime, start, end)
    }
}
