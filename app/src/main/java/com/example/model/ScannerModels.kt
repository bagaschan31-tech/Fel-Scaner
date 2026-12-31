package com.example.model

enum class DetectedBarcodeFormat(
    val displayName: String,
    val codeFormat: CodeFormat,
    val isSupported: Boolean = true,
) {
    QR_CODE("QR Code", CodeFormat.QR_CODE),
    EAN_13("EAN-13", CodeFormat.BARCODE),
    EAN_8("EAN-8", CodeFormat.BARCODE),
    UPC_A("UPC-A", CodeFormat.BARCODE),
    UPC_E("UPC-E", CodeFormat.BARCODE),
    CODE_128("Code 128", CodeFormat.BARCODE),
    CODE_39("Code 39", CodeFormat.BARCODE),
    CODE_93("Code 93", CodeFormat.BARCODE),
    ITF("ITF", CodeFormat.BARCODE),
    CODABAR("Codabar", CodeFormat.BARCODE),
    PDF417("PDF417", CodeFormat.BARCODE),
    DATA_MATRIX("Data Matrix", CodeFormat.BARCODE),
    AZTEC("Aztec", CodeFormat.BARCODE),
    UNKNOWN("Format Tidak Dikenal", CodeFormat.BARCODE, isSupported = false),
}

enum class ScanSource(val label: String) {
    CAMERA("Kamera"),
    GALLERY("Galeri"),
}

data class ScanResult(
    val id: String,
    val rawValue: String,
    val format: DetectedBarcodeFormat,
    val source: ScanSource,
    val timestampEpochMs: Long,
    val formattedTime: String,
)

sealed class ScannerError(val userMessage: String) {
    data object PermissionDenied : ScannerError(
        "Izin kamera ditolak. Aktifkan izin kamera pada perangkat untuk mulai memindai."
    )
    data object CameraUnavailable : ScannerError(
        "Kamera belakang tidak tersedia pada perangkat ini."
    )
    data object CameraActivationFailed : ScannerError(
        "Kamera gagal diaktifkan atau sedang digunakan oleh aplikasi lain."
    )
    data object TorchUnavailable : ScannerError(
        "Flashlight tidak tersedia pada kamera perangkat ini."
    )
    data object CodeNotFound : ScannerError(
        "QR Code atau Barcode tidak terbaca pada gambar yang dipilih."
    )
    data object UnsupportedFormat : ScannerError(
        "Format kode belum didukung oleh pemindai FelScan."
    )
    data object InvalidImage : ScannerError(
        "Gambar tidak valid atau format file tidak dapat dibuka."
    )
    data object ScanCancelled : ScannerError(
        "Pemilihan gambar dibatalkan."
    )
}

enum class CameraPermissionStatus {
    UNKNOWN,
    GRANTED,
    DENIED,
}

enum class ScanMode(val label: String) {
    SINGLE("Single"),
    CONTINUOUS("Continuous"),
    BATCH("Batch"),
}

enum class ContinuousSessionStatus(val label: String) {
    IDLE("Siap"),
    SCANNING("Memindai"),
    PAUSED("Dijeda"),
    FINISHED("Selesai"),
}

enum class DuplicateCooldownPreset(
    val label: String,
    val durationMs: Long,
) {
    FAST("Cepat (1,5 dtk)", 1500L),
    BALANCED("Normal (2,5 dtk)", 2500L),
    RELAXED("Longgar (4,0 dtk)", 4000L),
    SESSION_UNIQUE("Sekali/Sesi", Long.MAX_VALUE),
}

data class ContinuousScanItem(
    val id: String,
    val sessionId: String,
    val sequenceNumber: Int,
    val rawValue: String,
    val format: DetectedBarcodeFormat,
    val timestampEpochMs: Long,
    val formattedTime: String,
    val fieldCount: Int = 0,
    val parsingSummary: String = "Raw teks",
) {
    fun toScanResult(): ScanResult = ScanResult(
        id = id,
        rawValue = rawValue,
        format = format,
        source = ScanSource.CAMERA,
        timestampEpochMs = timestampEpochMs,
        formattedTime = formattedTime,
    )
}

data class ContinuousSessionState(
    val sessionId: String? = null,
    val status: ContinuousSessionStatus = ContinuousSessionStatus.IDLE,
    val startedAtEpochMs: Long? = null,
    val finishedAtEpochMs: Long? = null,
    val formattedStartTime: String? = null,
    val formattedFinishTime: String? = null,
    val items: List<ContinuousScanItem> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val inspectedItem: ContinuousScanItem? = null,
    val savedToHistoryCount: Int = 0,
) {
    val totalCount: Int get() = items.size
    val qrCount: Int get() = items.count { it.format.codeFormat == CodeFormat.QR_CODE }
    val barcodeCount: Int get() = items.count { it.format.codeFormat == CodeFormat.BARCODE }
}

data class ScannerUiState(
    val scanMode: ScanMode = ScanMode.SINGLE,
    val permissionStatus: CameraPermissionStatus = CameraPermissionStatus.UNKNOWN,
    val isScanningActive: Boolean = false,
    val isCameraBound: Boolean = false,
    val isCameraBusy: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val isDecodingImage: Boolean = false,
    val isReadingPaused: Boolean = false,
    val currentResult: ScanResult? = null,
    val continuousSession: ContinuousSessionState = ContinuousSessionState(),
    val batchScanner: BatchScannerSessionState = BatchScannerSessionState(),
    val error: ScannerError? = null,
)
