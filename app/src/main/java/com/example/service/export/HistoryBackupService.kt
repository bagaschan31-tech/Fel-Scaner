package com.example.service.export

import com.example.model.BackupConflictStrategy
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistoryBackupParseOutcome
import com.example.model.HistoryBackupPreview
import com.example.model.HistoryFolder
import com.example.model.HistorySource
import com.example.model.ScanHistoryItem
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ParsedBackupPayload(
    val schemaVersion: Int,
    val exportedAtIso: String,
    val folders: List<HistoryFolder>,
    val items: List<ScanHistoryItem>,
)

object HistoryBackupService {
    const val CURRENT_SCHEMA_VERSION = 1
    private const val APP_ID = "FelScan"

    fun exportHistoryJson(
        items: List<ScanHistoryItem>,
        folders: List<HistoryFolder>,
        exportEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val root = JSONObject().apply {
            put("app", APP_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAtEpochMs", exportEpochMs)
            put("exportedAtIso", isoFormatter.format(Date(exportEpochMs)))
            put("totalFolders", folders.size)
            put("totalItems", items.size)

            val folderArray = JSONArray()
            folders.forEach { folder ->
                folderArray.put(
                    JSONObject().apply {
                        put("id", folder.id)
                        put("name", folder.name)
                        put("colorArgb", folder.colorArgb)
                        put("createdAtEpochMs", folder.createdAtEpochMs)
                    }
                )
            }
            put("folders", folderArray)

            val itemsArray = JSONArray()
            items.forEach { item ->
                itemsArray.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("content", item.content)
                        put("format", item.format.name)
                        put("categoryLabel", item.categoryLabel)
                        put("detailedFormat", item.detailedFormat?.name ?: "")
                        put("source", item.source.name)
                        put("sessionId", item.sessionId ?: JSONObject.NULL)
                        put("createdAtEpochMs", item.createdAtEpochMs)
                        put("formattedTime", item.formattedTime)
                        put("fieldCount", item.fieldCount)
                        put("parsingSummary", item.parsingSummary)
                        put("isFavorite", item.isFavorite)
                        put("folderId", item.folderId ?: JSONObject.NULL)
                        put("notes", item.notes)
                    }
                )
            }
            put("items", itemsArray)
        }
        return root.toString(2)
    }

    fun exportHistoryCsv(
        items: List<ScanHistoryItem>,
        folders: List<HistoryFolder>,
    ): String {
        if (items.isEmpty()) return ""
        val folderNames = folders.associate { it.id to it.name }
        val header = "id,content,category,detailed_format,source,session_id,is_favorite,folder_name,notes,created_at_epoch_ms,formatted_time"
        val rows = items.joinToString("\n") { item ->
            listOf(
                csvEscape(item.id),
                csvEscape(item.content),
                csvEscape(item.format.label),
                csvEscape(item.detailedFormat?.displayName ?: item.categoryLabel),
                csvEscape(item.source.label),
                csvEscape(item.sessionId.orEmpty()),
                item.isFavorite.toString(),
                csvEscape(item.folderId?.let { folderNames[it] }.orEmpty()),
                csvEscape(item.notes),
                item.createdAtEpochMs.toString(),
                csvEscape(item.formattedTime),
            ).joinToString(",")
        }
        return "$header\n$rows"
    }

    fun exportHistoryTxt(
        items: List<ScanHistoryItem>,
        folders: List<HistoryFolder>,
    ): String {
        if (items.isEmpty()) return ""
        val folderNames = folders.associate { it.id to it.name }
        val header = buildString {
            appendLine("FelScan - Riwayat Scan Export")
            appendLine("Total Item: ${items.size}")
            appendLine("Total Folder: ${folders.size}")
            appendLine("----------------------------------------")
        }
        val body = items.joinToString("\n\n") { item ->
            val favMark = if (item.isFavorite) "★ " else ""
            val folderLabel = item.folderId?.let { folderNames[it] } ?: "Tanpa Folder"
            val noteLine = if (item.notes.isNotBlank()) "\nCatatan: ${item.notes}" else ""
            val sessionPart = item.sessionId?.let { " | Sesi: $it" }.orEmpty()
            "$favMark[${item.detailedFormat?.displayName ?: item.categoryLabel}] ${item.formattedTime} | ${item.source.label}$sessionPart | Folder: $folderLabel\n${item.content}$noteLine"
        }
        return header + body
    }

    fun parseBackupForPreview(
        rawJson: String,
        existingItemIds: Set<String>,
        existingFolderIds: Set<String>,
    ): HistoryBackupParseOutcome {
        val parsed = parseBackupPayload(rawJson).getOrElse { err ->
            return HistoryBackupParseOutcome.Invalid(
                err.message ?: "File backup tidak valid atau rusak."
            )
        }
        val duplicateCount = parsed.items.count { it.id in existingItemIds }
        val newItemsCount = parsed.items.size - duplicateCount
        val newFoldersCount = parsed.folders.count { it.id !in existingFolderIds }

        return HistoryBackupParseOutcome.Valid(
            HistoryBackupPreview(
                schemaVersion = parsed.schemaVersion,
                exportedAtIso = parsed.exportedAtIso,
                totalItems = parsed.items.size,
                totalFolders = parsed.folders.size,
                newItemsCount = newItemsCount,
                duplicateItemsCount = duplicateCount,
                newFoldersCount = newFoldersCount,
                payloadJson = rawJson,
            )
        )
    }

    fun parseBackupPayload(rawJson: String): Result<ParsedBackupPayload> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("File backup kosong."))
        }
        return runCatching {
            val root = JSONObject(rawJson)
            val appName = root.optString("app", "")
            if (appName.isNotBlank() && !appName.equals(APP_ID, ignoreCase = true)) {
                throw IllegalArgumentException("File ini bukan backup resmi FelScan.")
            }
            if (!root.has("items") || root.opt("items") !is JSONArray) {
                throw IllegalArgumentException("Struktur backup tidak valid: daftar 'items' tidak ditemukan.")
            }
            val schemaVersion = root.optInt("schemaVersion", 1)
            if (schemaVersion < 1 || schemaVersion > CURRENT_SCHEMA_VERSION) {
                throw IllegalArgumentException("Versi schema backup ($schemaVersion) tidak didukung.")
            }
            val exportedAtIso = root.optString("exportedAtIso", "-")

            val foldersArray = root.optJSONArray("folders") ?: JSONArray()
            val folders = buildList {
                for (i in 0 until foldersArray.length()) {
                    val obj = foldersArray.optJSONObject(i)
                        ?: throw IllegalArgumentException("Data folder ke-${i + 1} rusak.")
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id.isEmpty() || name.isEmpty()) {
                        throw IllegalArgumentException("Data folder ke-${i + 1} tidak memiliki ID atau nama.")
                    }
                    add(
                        HistoryFolder(
                            id = id,
                            name = name,
                            colorArgb = obj.optInt("colorArgb", 0xFF174D3D.toInt()),
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis()),
                        )
                    )
                }
            }

            val itemsArray = root.getJSONArray("items")
            val items = buildList {
                for (i in 0 until itemsArray.length()) {
                    val obj = itemsArray.optJSONObject(i)
                        ?: throw IllegalArgumentException("Item riwayat ke-${i + 1} rusak.")
                    val id = obj.optString("id", "").trim()
                    if (!obj.has("content") || obj.isNull("content")) {
                        throw IllegalArgumentException("Item riwayat ke-${i + 1} kehilangan field 'content'.")
                    }
                    val content = obj.getString("content")
                    if (id.isEmpty()) {
                        throw IllegalArgumentException("Item riwayat ke-${i + 1} memiliki ID kosong.")
                    }
                    val formatName = obj.optString("format", CodeFormat.QR_CODE.name)
                    val format = runCatching { CodeFormat.valueOf(formatName) }
                        .getOrDefault(CodeFormat.QR_CODE)
                    val detailedName = obj.optString("detailedFormat", "")
                    val detailedFormat = detailedName.takeIf { it.isNotBlank() }?.let {
                        runCatching { DetectedBarcodeFormat.valueOf(it) }.getOrNull()
                    }
                    val sourceName = obj.optString("source", HistorySource.RESTORED.name)
                    val source = runCatching { HistorySource.valueOf(sourceName) }
                        .getOrDefault(HistorySource.RESTORED)

                    val rawSessionId = obj.opt("sessionId")
                    val sessionId = if (rawSessionId == null || rawSessionId == JSONObject.NULL) {
                        null
                    } else {
                        rawSessionId.toString().takeIf { it.isNotBlank() }
                    }
                    val rawFolderId = obj.opt("folderId")
                    val folderId = if (rawFolderId == null || rawFolderId == JSONObject.NULL) {
                        null
                    } else {
                        rawFolderId.toString().takeIf { it.isNotBlank() }
                    }

                    add(
                        ScanHistoryItem(
                            id = id,
                            content = content,
                            format = format,
                            categoryLabel = obj.optString("categoryLabel", detailedFormat?.displayName ?: format.label),
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
                            formattedTime = obj.optString("formattedTime", "-"),
                            fieldCount = obj.optInt("fieldCount", 0),
                            parsingSummary = obj.optString("parsingSummary", "Raw teks"),
                            detailedFormat = detailedFormat,
                            source = source,
                            sessionId = sessionId,
                            isFavorite = obj.optBoolean("isFavorite", false),
                            folderId = folderId,
                            notes = obj.optString("notes", ""),
                        )
                    )
                }
            }

            ParsedBackupPayload(
                schemaVersion = schemaVersion,
                exportedAtIso = exportedAtIso,
                folders = folders,
                items = items,
            )
        }
    }

    fun resolveRestorePlan(
        payload: ParsedBackupPayload,
        existingItemsById: Map<String, ScanHistoryItem>,
        existingFoldersById: Map<String, HistoryFolder>,
        strategy: BackupConflictStrategy,
    ): Triple<List<HistoryFolder>, List<ScanHistoryItem>, Triple<Int, Int, Int>> {
        // Returns (foldersToUpsert, itemsToUpsert, Triple(restoredNew, skipped, overwrittenOrMerged))
        val foldersToUpsert = when (strategy) {
            BackupConflictStrategy.SKIP_DUPLICATES -> payload.folders.filter { it.id !in existingFoldersById }
            BackupConflictStrategy.OVERWRITE,
            BackupConflictStrategy.MERGE -> payload.folders
        }

        val itemsToUpsert = mutableListOf<ScanHistoryItem>()
        var addedNew = 0
        var skipped = 0
        var updatedExisting = 0

        payload.items.forEach { incoming ->
            val current = existingItemsById[incoming.id]
            if (current == null) {
                itemsToUpsert += incoming
                addedNew++
            } else {
                when (strategy) {
                    BackupConflictStrategy.SKIP_DUPLICATES -> {
                        skipped++
                    }
                    BackupConflictStrategy.OVERWRITE -> {
                        itemsToUpsert += incoming
                        updatedExisting++
                    }
                    BackupConflictStrategy.MERGE -> {
                        val mergedNotes = when {
                            current.notes.isBlank() -> incoming.notes
                            incoming.notes.isBlank() || current.notes == incoming.notes -> current.notes
                            else -> "${current.notes}\n---\n${incoming.notes}"
                        }
                        itemsToUpsert += current.copy(
                            isFavorite = current.isFavorite || incoming.isFavorite,
                            folderId = current.folderId ?: incoming.folderId,
                            notes = mergedNotes,
                            detailedFormat = current.detailedFormat ?: incoming.detailedFormat,
                            sessionId = current.sessionId ?: incoming.sessionId,
                        )
                        updatedExisting++
                    }
                }
            }
        }

        return Triple(
            foldersToUpsert,
            itemsToUpsert,
            Triple(addedNew, skipped, updatedExisting),
        )
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
