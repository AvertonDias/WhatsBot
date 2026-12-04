package com.example.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {

    fun formatTime(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatTimeWithSeconds(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatDate(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatFullDate(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatTime12H(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(timestamp))
    }

    fun formatTime24H(timestamp: Long = System.currentTimeMillis()): String {
        return formatTime(timestamp)
    }

    fun formatAmPm(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("a", Locale.ENGLISH)
        return sdf.format(Date(timestamp))
    }

    fun formatHour12(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("hh", Locale.ENGLISH)
        return sdf.format(Date(timestamp))
    }

    fun formatHour24(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("HH", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatMinute(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatDayOfMonth(timestamp: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return calendar.get(Calendar.DAY_OF_MONTH).toString()
    }

    fun formatDayOfYear(timestamp: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return calendar.get(Calendar.DAY_OF_YEAR).toString()
    }

    fun formatMonthName(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("MMMM", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatMonthNumber(timestamp: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return (calendar.get(Calendar.MONTH) + 1).toString()
    }

    fun formatYear(timestamp: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return calendar.get(Calendar.YEAR).toString()
    }

    fun getDayOfWeekName(timestamp: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Segunda-feira"
            Calendar.TUESDAY -> "Terça-feira"
            Calendar.WEDNESDAY -> "Quarta-feira"
            Calendar.THURSDAY -> "Quinta-feira"
            Calendar.FRIDAY -> "Sexta-feira"
            Calendar.SATURDAY -> "Sábado"
            Calendar.SUNDAY -> "Domingo"
            else -> ""
        }
    }

    /**
     * Checks if current time (HH:mm) is between startTime and endTime (e.g. "08:00" and "18:00").
     */
    fun isTimeBetween(currentTime: String, startTime: String, endTime: String): Boolean {
        try {
            val partsCurrent = currentTime.split(":").map { it.toInt() }
            val partsStart = startTime.split(":").map { it.toInt() }
            val partsEnd = endTime.split(":").map { it.toInt() }

            val currentMinutes = partsCurrent[0] * 60 + partsCurrent[1]
            val startMinutes = partsStart[0] * 60 + partsStart[1]
            val endMinutes = partsEnd[0] * 60 + partsEnd[1]

            return if (startMinutes <= endMinutes) {
                currentMinutes in startMinutes..endMinutes
            } else {
                // Overnight schedule, e.g. 22:00 to 06:00
                currentMinutes >= startMinutes || currentMinutes <= endMinutes
            }
        } catch (_: Exception) {
            return true
        }
    }
}
