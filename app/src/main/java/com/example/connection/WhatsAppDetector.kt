package com.example.connection

import com.example.utils.Constants

object WhatsAppDetector {

    fun isWhatsAppNotification(packageName: String?): Boolean {
        if (packageName == null) return false
        return Constants.SUPPORTED_PACKAGES.contains(packageName)
    }
}
