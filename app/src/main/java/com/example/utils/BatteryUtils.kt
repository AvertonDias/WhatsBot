package com.example.utils

import android.content.Context
import android.os.BatteryManager

object BatteryUtils {

    /**
     * Retrieves current battery percentage (0-100) or a fallback string if unavailable.
     */
    fun getBatteryLevel(context: Context?): String {
        if (context == null) return "100%"
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            if (level in 0..100) {
                "$level%"
            } else {
                "100%"
            }
        } catch (_: Exception) {
            "100%"
        }
    }
}
