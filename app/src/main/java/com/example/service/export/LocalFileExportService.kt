package com.example.service.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
