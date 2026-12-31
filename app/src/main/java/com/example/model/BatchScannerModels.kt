package com.example.model

import android.net.Uri

enum class BatchScanEntryMode(val label: String) {
    CAMERA("Kamera Batch"),
    IMAGE("Gambar Batch"),
}

enum class BatchExportFormat(
    val extension: String,
    val mimeType: String,
    val label: String,
) {
    TXT("txt", "text/plain", "TXT"),
    CSV("csv", "text/csv", "CSV"),
    JSON("json", "application/json", "JSON"),
}

enum class BatchDuplicatePolicy(
    val label: String,
    val description: String,
) {
    REMOVE_DUPLICATES(
        label = "Hapus Duplikat",
        description = "Hanya menyimpan satu entri untuk setiap format & nilai yang sama",
    ),
    KEEP_ALL(
        label = "Simpan Semua",
        description = "Mempertahankan semua kemunculan kode yang terbaca",
    ),
}

enum class BatchSourceType(val label: String) {
    CAMERA("Kamera"),
    IMAGE("Gambar"),
}

enum class BatchProcessingStatus(val label: String) {
    IDLE("Siap"),
    CAMERA_SCANNING("Memindai Kamera"),
    CAMERA_PAUSED("Kamera Dijeda"),
    PROCESSING_IMAGES("Memproses Gambar"),
    COMPLETED("Selesai"),
    CANCELLED("Dibatalkan"),
}

data class BoundingBoxRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerY: Float get() = (top + bottom) / 2f
}

data class CameraFrameMeta(
    val uprightWidth: Int,
    val uprightHeight: Int,
    val rotationDegrees: Int,
)

data class LiveCameraDetectionBox(
    val key: String,
    val rawValue: String,
    val format: DetectedBarcodeFormat,
    val boundingBox: BoundingBoxRect,
    val isNew: Boolean,
    val detectedAtMs: Long,
)

data class RawCameraBarcodeDetection(
    val rawValue: String,
    val format: DetectedBarcodeFormat,
    val boundingBox: BoundingBoxRect?,
    val timestampEpochMs: Long,
)

data class RawImageBarcodeDetection(
    val rawValue: String,
    val format: DetectedBarcodeFormat,
    val boundingBox: BoundingBoxRect?,
)

data class SelectedBatchImage(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val width: Int = 0,
    val height: Int = 0,
)

data class BatchDetectedItem(
    val id: String,
    val batchId: String,
    val sequenceNumber: Int,
    val rawValue: String,
    val format: DetectedBarcodeFormat,
    val sourceType: BatchSourceType,
    val sourceImageName: String? = null,
    val sourceImageUriString: String? = null,
    val boundingBox: BoundingBoxRect? = null,
    val timestampEpochMs: Long,
    val formattedTime: String,
    val fieldCount: Int = 0,
    val parsingSummary: String = "Raw teks",
    val statusLabel: String = "Terbaca",
) {
    fun toScanResult(): ScanResult = ScanResult(
        id = id,
        rawValue = rawValue,
        format = format,
        source = if (sourceType == BatchSourceType.CAMERA) ScanSource.CAMERA else ScanSource.GALLERY,
        timestampEpochMs = timestampEpochMs,
        formattedTime = formattedTime,
    )
}

data class BatchScannerSessionState(
    val isOpen: Boolean = false,
    val batchId: String? = null,
    val entryMode: BatchScanEntryMode? = null,
    val status: BatchProcessingStatus = BatchProcessingStatus.IDLE,
    val duplicatePolicy: BatchDuplicatePolicy = BatchDuplicatePolicy.REMOVE_DUPLICATES,
    val startedAtEpochMs: Long? = null,
    val finishedAtEpochMs: Long? = null,
    val formattedStartTime: String? = null,
    val formattedFinishTime: String? = null,
    val selectedImages: List<SelectedBatchImage> = emptyList(),
    val processedImagesCount: Int = 0,
    val totalImagesToProcess: Int = 0,
    val currentProcessingImageName: String? = null,
    val failedImagesCount: Int = 0,
    val failedImageNames: List<String> = emptyList(),
    val duplicatesRemovedCount: Int = 0,
    val items: List<BatchDetectedItem> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val expandedIds: Set<String> = emptySet(),
    val inspectedItem: BatchDetectedItem? = null,
    val liveOverlayBoxes: List<LiveCameraDetectionBox> = emptyList(),
    val liveFrameMeta: CameraFrameMeta? = null,
    val savedToHistoryCount: Int = 0,
    val isShowingResults: Boolean = false,
) {
    val totalCount: Int get() = items.size
    val qrCount: Int get() = items.count { it.format.codeFormat == CodeFormat.QR_CODE }
    val barcodeCount: Int get() = items.count { it.format.codeFormat == CodeFormat.BARCODE }
    val processingProgress: Float
        get() = if (totalImagesToProcess > 0) {
            (processedImagesCount.toFloat() / totalImagesToProcess.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
