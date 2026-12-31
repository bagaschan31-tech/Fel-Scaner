package com.example.model

enum class NavTab(
    val route: String,
    val label: String,
    val contentDescription: String,
) {
    SCAN("scan", "Scan", "Tab Scan"),
    GENERATOR("generator", "Generator", "Tab Generator"),
    BATCH("batch", "Batch", "Tab Batch"),
    HISTORY("history", "Riwayat", "Tab Riwayat"),
}

enum class CodeFormat(
    val label: String,
    val shortLabel: String,
    val hint: String,
) {
    QR_CODE(
        label = "QR Code",
        shortLabel = "QR",
        hint = "Cocok untuk URL, teks, data terstruktur, atau kode 2D",
    ),
    BARCODE(
        label = "Barcode",
        shortLabel = "1D",
        hint = "Cocok untuk SKU produk, EAN-13/8, UPC, atau Code 128",
    ),
}

enum class ThemeMode(val label: String) {
    LIGHT("Terang"),
    DARK("Gelap"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val languageName: String = "Bahasa Indonesia",
    val defaultPngResolution: Int = 1024,
    val defaultQrColorArgb: Int = 0xFF0F172A.toInt(),
    val defaultBarcodeColorArgb: Int = 0xFF0F172A.toInt(),
    val autoFlashlight: Boolean = false,
    val vibrateOnScan: Boolean = true,
    val soundOnScan: Boolean = false,
    val continuousCooldownMs: Long = com.example.util.Constants.DEFAULT_CONTINUOUS_COOLDOWN_MS,
    val batchDuplicatePolicy: BatchDuplicatePolicy = BatchDuplicatePolicy.REMOVE_DUPLICATES,
    val historyMaxRecords: Int = 0, // 0 = Tanpa batas
    val historyRetentionDays: Int = 0, // 0 = Selamanya
    val historyAutoCleanup: Boolean = false,
    val themeCustomization: ThemeCustomizationSettings = ThemeCustomizationSettings(),
) {
    val isDarkEffective: Boolean
        get() = themeCustomization.isDark || themeMode == ThemeMode.DARK
}

data class ScanHistoryItem(
    val id: String,
    val content: String,
    val format: CodeFormat,
    val categoryLabel: String,
    val createdAtEpochMs: Long,
    val formattedTime: String,
    val fieldCount: Int = 0,
    val parsingSummary: String = "Raw teks",
    val detailedFormat: DetectedBarcodeFormat? = null,
    val source: HistorySource = HistorySource.CAMERA,
    val sessionId: String? = null,
    val isFavorite: Boolean = false,
    val folderId: String? = null,
    val notes: String = "",
)

data class BatchEntry(
    val id: String,
    val payload: String,
    val format: DetectedBarcodeFormat = DetectedBarcodeFormat.QR_CODE,
    val isValid: Boolean? = null,
    val errorReason: String? = null,
    val outputFileName: String? = null,
    val isGenerated: Boolean = false,
)

enum class ToastTone {
    INFO,
    SUCCESS,
    WARNING,
}

data class ToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val tone: ToastTone = ToastTone.INFO,
)

data class ConfirmDialogState(
    val title: String,
    val message: String,
    val confirmLabel: String = "Ya, Lanjutkan",
    val dismissLabel: String = "Batal",
    val isDestructive: Boolean = false,
    val onConfirm: () -> Unit,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class HistoryCapacity(
    val count: Int,
    val max: Int = 0, // 0 = Tanpa batas
)
