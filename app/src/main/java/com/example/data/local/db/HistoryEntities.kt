package com.example.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistoryFolder
import com.example.model.HistorySource
import com.example.model.ScanHistoryItem

@Entity(
    tableName = "history_folders",
)
data class FolderEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "color_argb")
    val colorArgb: Int,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
) {
    fun toModel(): HistoryFolder = HistoryFolder(
        id = id,
        name = name,
        colorArgb = colorArgb,
        createdAtEpochMs = createdAtEpochMs,
    )
}

fun HistoryFolder.toEntity(): FolderEntity = FolderEntity(
    id = id,
    name = name,
    colorArgb = colorArgb,
    createdAtEpochMs = createdAtEpochMs,
)

@Entity(
    tableName = "history_items",
    indices = [
        Index(value = ["created_at_epoch_ms"]),
        Index(value = ["format"]),
        Index(value = ["detailed_format"]),
        Index(value = ["source"]),
        Index(value = ["is_favorite"]),
        Index(value = ["folder_id"]),
        Index(value = ["content"]),
    ],
)
data class HistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "format")
    val format: String,
    @ColumnInfo(name = "category_label")
    val categoryLabel: String,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "formatted_time")
    val formattedTime: String,
    @ColumnInfo(name = "field_count")
    val fieldCount: Int = 0,
    @ColumnInfo(name = "parsing_summary")
    val parsingSummary: String = "Raw teks",
    @ColumnInfo(name = "detailed_format")
    val detailedFormat: String = DetectedBarcodeFormat.QR_CODE.name,
    @ColumnInfo(name = "source")
    val source: String = HistorySource.CAMERA.name,
    @ColumnInfo(name = "session_id")
    val sessionId: String? = null,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "folder_id")
    val folderId: String? = null,
    @ColumnInfo(name = "notes")
    val notes: String = "",
) {
    fun toModel(): ScanHistoryItem {
        val codeFmt = runCatching { CodeFormat.valueOf(format) }.getOrDefault(CodeFormat.QR_CODE)
        val detailed = runCatching { DetectedBarcodeFormat.valueOf(detailedFormat) }.getOrNull()
        val histSource = runCatching { HistorySource.valueOf(source) }.getOrDefault(HistorySource.CAMERA)
        return ScanHistoryItem(
            id = id,
            content = content,
            format = codeFmt,
            categoryLabel = categoryLabel,
            createdAtEpochMs = createdAtEpochMs,
            formattedTime = formattedTime,
            fieldCount = fieldCount,
            parsingSummary = parsingSummary,
            detailedFormat = detailed,
            source = histSource,
            sessionId = sessionId,
            isFavorite = isFavorite,
            folderId = folderId,
            notes = notes,
        )
    }
}

fun ScanHistoryItem.toEntity(): HistoryEntity {
    val inferredDetailed = detailedFormat ?: inferDetailedFormat(categoryLabel, format)
    return HistoryEntity(
        id = id,
        content = content,
        format = format.name,
        categoryLabel = categoryLabel,
        createdAtEpochMs = createdAtEpochMs,
        formattedTime = formattedTime,
        fieldCount = fieldCount,
        parsingSummary = parsingSummary,
        detailedFormat = inferredDetailed.name,
        source = source.name,
        sessionId = sessionId,
        isFavorite = isFavorite,
        folderId = folderId,
        notes = notes,
    )
}

fun inferDetailedFormat(categoryLabel: String, fallbackFormat: CodeFormat): DetectedBarcodeFormat {
    val match = DetectedBarcodeFormat.entries.firstOrNull {
        it.displayName.equals(categoryLabel.trim(), ignoreCase = true)
    }
    return match ?: if (fallbackFormat == CodeFormat.QR_CODE) {
        DetectedBarcodeFormat.QR_CODE
    } else {
        DetectedBarcodeFormat.CODE_128
    }
}
