package com.example.service.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.BatchDetectedItem
import com.example.model.BatchScannerSessionState
import com.example.model.ContinuousSessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SavedFileInfo(
    val uri: Uri,
    val fileName: String,
    val displayLocation: String,
)

object LocalFileExportService {

    suspend fun savePngToDownloads(
        context: Context,
        pngBytes: ByteArray,
        fileName: String,
    ): Result<SavedFileInfo> = saveBytesToDownloads(
        context = context,
        bytes = pngBytes,
        fileName = fileName,
        mimeType = "image/png",
    )

    suspend fun saveZipToDownloads(
        context: Context,
        zipBytes: ByteArray,
        fileName: String,
    ): Result<SavedFileInfo> = saveBytesToDownloads(
        context = context,
        bytes = zipBytes,
        fileName = fileName,
        mimeType = "application/zip",
    )

    suspend fun saveTextToDownloads(
        context: Context,
        text: String,
        fileName: String,
        mimeType: String = "text/plain",
    ): Result<SavedFileInfo> {
        if (text.isBlank()) {
            return Result.failure(IllegalArgumentException("Tidak ada data untuk diekspor."))
        }
        return saveBytesToDownloads(
            context = context,
            bytes = text.toByteArray(Charsets.UTF_8),
            fileName = fileName,
            mimeType = mimeType,
        )
    }

    suspend fun writeTextToUri(
        context: Context,
        uri: Uri,
        text: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (text.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Tidak ada data untuk diekspor."))
        }
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Lokasi file tujuan tidak dapat ditulis.")
        }
    }

    fun formatContinuousResultsTxt(session: ContinuousSessionState): String {
        if (session.items.isEmpty()) return ""
        val header = buildString {
            appendLine("FelScan - Continuous Scan Export")
            appendLine("Session ID: ${session.sessionId ?: "-"}")
            appendLine("Mulai: ${session.formattedStartTime ?: "-"}")
            appendLine("Selesai: ${session.formattedFinishTime ?: "-"}")
            appendLine("Total: ${session.totalCount} (QR: ${session.qrCount}, Barcode: ${session.barcodeCount})")
            appendLine("----------------------------------------")
        }
        val body = session.items.joinToString("\n") { item ->
            "[#${item.sequenceNumber}] ${item.format.displayName} | ${item.formattedTime} | ${item.parsingSummary}\n${item.rawValue}"
        }
        return header + body
    }

    fun formatContinuousResultsCsv(session: ContinuousSessionState): String {
        if (session.items.isEmpty()) return ""
        val header = "sequence,session_id,format,category,timestamp,epoch_ms,summary,raw_value"
        val rows = session.items.joinToString("\n") { item ->
            listOf(
                item.sequenceNumber.toString(),
                csvEscape(item.sessionId),
                csvEscape(item.format.displayName),
                csvEscape(item.format.codeFormat.label),
                csvEscape(item.formattedTime),
                item.timestampEpochMs.toString(),
                csvEscape(item.parsingSummary),
                csvEscape(item.rawValue),
            ).joinToString(",")
        }
        return "$header\n$rows"
    }

    fun formatBatchResultsTxt(
        session: BatchScannerSessionState,
        items: List<BatchDetectedItem> = session.items,
    ): String {
        if (items.isEmpty()) return ""
        val qrCount = items.count { it.format.codeFormat == com.example.model.CodeFormat.QR_CODE }
        val barcodeCount = items.size - qrCount
        val header = buildString {
            appendLine("FelScan - Batch Scan Export")
            appendLine("Batch ID: ${session.batchId ?: "-"}")
            appendLine("Mode: ${session.entryMode?.label ?: "Batch"}")
            appendLine("Kebijakan Duplikat: ${session.duplicatePolicy.label}")
            appendLine("Total: ${items.size} (QR: $qrCount, Barcode: $barcodeCount)")
            appendLine("----------------------------------------")
        }
        val body = items.joinToString("\n") { item ->
            val src = if (item.sourceImageName != null) {
                "${item.sourceType.label} (${item.sourceImageName})"
            } else {
                item.sourceType.label
            }
            "[#${item.sequenceNumber}] ${item.format.displayName} | $src | ${item.formattedTime} | ${item.parsingSummary}\n${item.rawValue}"
        }
        return header + body
    }

    fun formatBatchResultsCsv(items: List<BatchDetectedItem>): String {
        if (items.isEmpty()) return ""
        val header = "sequence_number,batch_id,raw_value,format,category,source_type,source_image_name,timestamp_epoch_ms,formatted_time"
        val rows = items.joinToString("\n") { item ->
            listOf(
                item.sequenceNumber.toString(),
                csvEscape(item.batchId),
                csvEscape(item.rawValue),
                csvEscape(item.format.displayName),
                csvEscape(item.format.codeFormat.label),
                csvEscape(item.sourceType.label),
                csvEscape(item.sourceImageName.orEmpty()),
                item.timestampEpochMs.toString(),
                csvEscape(item.formattedTime),
            ).joinToString(",")
        }
        return "$header\n$rows"
    }

    fun formatBatchResultsJson(
        session: BatchScannerSessionState,
        items: List<BatchDetectedItem> = session.items,
        exportTimestampEpochMs: Long = System.currentTimeMillis(),
    ): String {
        if (items.isEmpty()) return ""
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val root = JSONObject().apply {
            put("batchId", session.batchId ?: "-")
            put("exportTimestampEpochMs", exportTimestampEpochMs)
            put("exportTimestampIso", isoFormatter.format(Date(exportTimestampEpochMs)))
            put("totalCount", items.size)
            val arr = JSONArray()
            for (item in items) {
                val obj = JSONObject().apply {
                    put("sequenceNumber", item.sequenceNumber)
                    put("rawValue", item.rawValue)
                    put("format", item.format.displayName)
                    put("category", item.format.codeFormat.label)
                    put("sourceType", item.sourceType.label)
                    put("sourceImageName", item.sourceImageName ?: JSONObject.NULL)
                    put("timestampEpochMs", item.timestampEpochMs)
                    put("formattedTime", item.formattedTime)
                }
                arr.put(obj)
            }
            put("results", arr)
        }
        return root.toString(2)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private suspend fun saveBytesToDownloads(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): Result<SavedFileInfo> = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Data file kosong."))
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/FelScan",
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }

                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Gagal membuat entri file di Downloads.")

                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("Gagal menulis isi file.")

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)

                SavedFileInfo(
                    uri = uri,
                    fileName = fileName,
                    displayLocation = "Downloads/FelScan/$fileName",
                )
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                val targetDir = File(baseDir, "FelScan").apply { mkdirs() }
                val targetFile = File(targetDir, fileName)
                targetFile.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    targetFile,
                )
                SavedFileInfo(
                    uri = uri,
                    fileName = fileName,
                    displayLocation = targetFile.absolutePath,
                )
            }
        }
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: throw IllegalStateException("File tidak dapat dibaca.")
            }
        }

    fun sharePlainText(context: Context, text: String, title: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareFileBytes(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        title: String,
    ) {
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(shareDir, fileName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
