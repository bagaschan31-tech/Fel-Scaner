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

data class ScannerUiState(
    val permissionStatus: CameraPermissionStatus = CameraPermissionStatus.UNKNOWN,
    val isScanningActive: Boolean = false,
    val isCameraBound: Boolean = false,
    val isCameraBusy: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val isDecodingImage: Boolean = false,
    val isReadingPaused: Boolean = false,
    val currentResult: ScanResult? = null,
    val error: ScannerError? = null,
)
