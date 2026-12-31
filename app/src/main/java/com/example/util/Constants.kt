package com.example.util

object Constants {
    const val APP_NAME = "FelScan"
    const val APP_DESCRIPTION = "Smart QR & Barcode"
    const val APP_TAGLINE = "Smart QR & Barcode"
    const val APP_VERSION = "2.0.0"
    const val LEGACY_MAX_HISTORY_ITEMS = 7
    const val DEFAULT_HISTORY_PAGE_SIZE = 30
    const val TOAST_DURATION_MS = 2800L
    const val SCAN_DEDUP_WINDOW_MS = 1800L
    const val DEFAULT_CONTINUOUS_COOLDOWN_MS = 2500L
    const val CONTINUOUS_ABSENT_REARM_MS = 800L
    const val BATCH_CAMERA_COOLDOWN_MS = 1800L
    const val BATCH_CAMERA_REARM_MS = 700L
    const val BATCH_MAX_IMAGE_DIMENSION = 2048
    const val BATCH_MAX_MULTI_IMAGES = 25
}

object NavRoute {
    const val SCAN = "scan"
    const val GENERATOR = "generator"
    const val BATCH = "batch"
    const val HISTORY = "history"
}
