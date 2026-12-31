package com.example.model

import com.example.util.Constants

enum class HistorySource(val label: String) {
    CAMERA("Kamera"),
    GALLERY("Galeri"),
    CONTINUOUS("Continuous Scan"),
    BATCH_CAMERA("Batch Kamera"),
    BATCH_IMAGE("Batch Gambar"),
    RESTORED("Dipulihkan"),
}

enum class HistorySortOrder(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    ALPHA_ASC("Abjad A–Z"),
    ALPHA_DESC("Abjad Z–A"),
}

enum class HistoryTypeFilter(val label: String) {
    ALL("Semua"),
    QR_ONLY("QR Code"),
    BARCODE_ONLY("Barcode"),
}

enum class HistorySourceFilter(val label: String) {
    ALL("Semua Sumber"),
    CAMERA("Kamera"),
    GALLERY("Galeri"),
    CONTINUOUS("Continuous"),
    BATCH("Batch"),
}

enum class HistoryDateRangeFilter(val label: String) {
    ALL_TIME("Semua Waktu"),
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari"),
    LAST_30_DAYS("30 Hari"),
}

sealed interface HistoryFolderFilter {
    data object All : HistoryFolderFilter
    data object Unfiled : HistoryFolderFilter
    data class Folder(val folderId: String) : HistoryFolderFilter
}

data class HistoryFolder(
    val id: String,
    val name: String,
    val colorArgb: Int,
    val createdAtEpochMs: Long,
)

data class HistoryQuery(
    val searchQuery: String = "",
    val typeFilter: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val specificFormat: DetectedBarcodeFormat? = null,
    val sourceFilter: HistorySourceFilter = HistorySourceFilter.ALL,
    val dateRange: HistoryDateRangeFilter = HistoryDateRangeFilter.ALL_TIME,
    val favoritesOnly: Boolean = false,
    val folderFilter: HistoryFolderFilter = HistoryFolderFilter.All,
    val sortOrder: HistorySortOrder = HistorySortOrder.NEWEST,
    val loadedLimit: Int = Constants.DEFAULT_HISTORY_PAGE_SIZE,
    val referenceNowEpochMs: Long = System.currentTimeMillis(),
)

data class HistoryPagedResult(
    val items: List<ScanHistoryItem> = emptyList(),
    val totalMatchingCount: Int = 0,
    val loadedLimit: Int = Constants.DEFAULT_HISTORY_PAGE_SIZE,
) {
    val hasMore: Boolean get() = items.size < totalMatchingCount
}

data class HistoryStorageStats(
    val totalRecords: Int = 0,
    val favoriteRecords: Int = 0,
    val folderCount: Int = 0,
    val estimatedBytes: Long = 0L,
    val filteredRecords: Int = 0,
) {
    val formattedEstimatedSize: String
        get() = when {
            estimatedBytes < 1024L -> "$estimatedBytes B"
            estimatedBytes < 1024L * 1024L -> "${(estimatedBytes / 1024.0).let { "%.1f".format(it) }} KB"
            else -> "${(estimatedBytes / (1024.0 * 1024.0)).let { "%.2f".format(it) }} MB"
        }
}

enum class HistoryRetentionLimitOption(
    val label: String,
    val maxRecords: Int,
) {
    UNLIMITED("Tanpa Batas", 0),
    LIMIT_250("250 Item", 250),
    LIMIT_1000("1.000 Item", 1000),
    LIMIT_5000("5.000 Item", 5000),
}

enum class HistoryRetentionDaysOption(
    val label: String,
    val days: Int,
) {
    FOREVER("Selamanya", 0),
    DAYS_30("30 Hari", 30),
    DAYS_90("90 Hari", 90),
    DAYS_365("1 Tahun", 365),
}

enum class BackupConflictStrategy(
    val label: String,
    val description: String,
) {
    SKIP_DUPLICATES(
        label = "Lewati Duplikat",
        description = "Pertahankan riwayat lokal yang sudah ada dan tambahkan item baru saja.",
    ),
    OVERWRITE(
        label = "Timpa Duplikat",
        description = "Ganti data riwayat lokal dengan versi dari file backup jika ID cocok.",
    ),
    MERGE(
        label = "Gabungkan Pintar",
        description = "Tambahkan item baru serta gabungkan catatan, status favorit, dan folder.",
    ),
}

data class HistoryBackupPreview(
    val schemaVersion: Int,
    val exportedAtIso: String,
    val totalItems: Int,
    val totalFolders: Int,
    val newItemsCount: Int,
    val duplicateItemsCount: Int,
    val newFoldersCount: Int,
    val payloadJson: String,
)

sealed interface HistoryBackupParseOutcome {
    data class Valid(val preview: HistoryBackupPreview) : HistoryBackupParseOutcome
    data class Invalid(val reason: String) : HistoryBackupParseOutcome
}

data class HistoryRestoreSummary(
    val restoredItems: Int,
    val skippedItems: Int,
    val overwrittenItems: Int,
    val mergedItems: Int,
    val restoredFolders: Int,
)

enum class HistoryExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
) {
    JSON("Backup JSON", "json", "application/json"),
    CSV("Spreadsheet CSV", "csv", "text/csv"),
    TXT("Teks TXT", "txt", "text/plain"),
}
