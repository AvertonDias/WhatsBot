package com.example.utils

object Constants {
    const val PACKAGE_WHATSAPP = "com.whatsapp"
    const val PACKAGE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    val SUPPORTED_PACKAGES = setOf(
        PACKAGE_WHATSAPP,
        PACKAGE_WHATSAPP_BUSINESS
    )

    const val DEFAULT_MAX_REPLIES_PER_HOUR = 5
    const val DEFAULT_DEDUPLICATION_WINDOW_SECONDS = 30
    const val DEFAULT_DELAY_MIN_SECONDS = 2
    const val DEFAULT_DELAY_MAX_SECONDS = 4
    const val DEFAULT_RETENTION_DAYS = 30
}
