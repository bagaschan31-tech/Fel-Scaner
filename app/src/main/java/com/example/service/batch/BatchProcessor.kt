package com.example.service.batch

import com.example.model.BatchEntry
import com.example.service.generator.BarcodeGeneratorService
import com.example.service.generator.BarcodeValidationResult
import com.example.service.generator.GeneratorConfig
import com.example.service.parser.SmartParser
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class CsvImportPreview(
    val rows: List<List<String>>,
    val maxColumns: Int,
    val extractedValues: List<String>,
    val error: String? = null,
)

data class BatchZipResult(
    val zipFileName: String,
    val zipBytes: ByteArray,
    val includedCount: Int,
    val skippedCount: Int,
    val entryFileNames: List<String>,
)

object BatchProcessor {

    fun parseTxtLines(rawText: String): List<String> {
        return rawText
            .lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
    }

    fun parseCsvPreview(
        rawText: String,
        delimiter: Char,
        columnIndex: Int = 0,
        skipHeader: Boolean = false,
    ): CsvImportPreview {
        if (rawText.isBlank()) {
            return CsvImportPreview(
                rows = emptyList(),
                maxColumns = 0,
                extractedValues = emptyList(),
                error = "File kosong atau tidak memiliki baris data.",
            )
        }

        val rawLines = rawText
            .lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()

        if (rawLines.isEmpty()) {
            return CsvImportPreview(
                rows = emptyList(),
                maxColumns = 0,
                extractedValues = emptyList(),
                error = "Tidak ada baris data yang terbaca.",
            )
        }

        val parsedRows = rawLines.map { line ->
            SmartParser.splitRespectingQuotes(line, delimiter)
        }
        val maxCols = parsedRows.maxOfOrNull { it.size } ?: 0
        val dataRows = if (skipHeader && parsedRows.size > 1) parsedRows.drop(1) else parsedRows

        val safeCol = columnIndex.coerceIn(0, (maxCols - 1).coerceAtLeast(0))
        val extracted = dataRows
            .mapNotNull { row -> row.getOrNull(safeCol)?.takeIf { it.isNotEmpty() } }

        return CsvImportPreview(
            rows = parsedRows,
            maxColumns = maxCols,
            extractedValues = extracted,
            error = if (extracted.isEmpty()) "Kolom yang dipilih tidak memiliki nilai." else null,
        )
    }

    fun processBatchEntries(entries: List<BatchEntry>): List<BatchEntry> {
        val usedFileNames = mutableSetOf<String>()
        var validSequence = 1

        return entries.map { entry ->
            when (val validation = BarcodeGeneratorService.validate(entry.payload, entry.format)) {
                is BarcodeValidationResult.Valid -> {
                    val fileName = allocateUniqueFileName(
                        sequenceNumber = validSequence++,
                        usedNames = usedFileNames,
                    )
                    entry.copy(
                        isValid = true,
                        errorReason = null,
                        outputFileName = fileName,
                        isGenerated = true,
                    )
                }

                is BarcodeValidationResult.Invalid -> {
                    entry.copy(
                        isValid = false,
                        errorReason = validation.reason,
                        outputFileName = null,
                        isGenerated = false,
                    )
                }
            }
        }
    }

    fun allocateUniqueFileName(
        sequenceNumber: Int,
        usedNames: MutableSet<String>,
        basePrefix: String = "FelScan",
    ): String {
        var counter = sequenceNumber
        while (true) {
            val candidate = String.format(Locale.US, "%s_%03d.png", basePrefix, counter)
            if (usedNames.add(candidate)) {
                return candidate
            }
            counter++
        }
    }

    fun defaultZipFileName(epochMs: Long = System.currentTimeMillis()): String {
        val dateStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(epochMs))
        return "FelScan_Batch_$dateStr.zip"
    }

    fun buildBatchZipBytes(
        entries: List<BatchEntry>,
        baseConfig: GeneratorConfig,
        epochMs: Long = System.currentTimeMillis(),
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<BatchZipResult> {
        val validated = processBatchEntries(entries)
        val validEntries = validated.filter { it.isValid == true }
        if (validEntries.isEmpty()) {
            return Result.failure(
                IllegalStateException("Tidak ada data valid yang dapat dimasukkan ke dalam ZIP.")
            )
        }

        val usedNames = mutableSetOf<String>()
        val writtenNames = mutableListOf<String>()
        val zipOutBuffer = ByteArrayOutputStream()
        var skippedCount = validated.size - validEntries.size

        ZipOutputStream(zipOutBuffer).use { zos ->
            validEntries.forEachIndexed { idx, entry ->
                val itemConfig = baseConfig.copy(format = entry.format)
                val pngResult = BarcodeGeneratorService.encodePngBytes(entry.payload, itemConfig)
                val pngBytes = pngResult.getOrNull()

                if (pngBytes != null && pngBytes.isNotEmpty()) {
                    val fileName = allocateUniqueFileName(
                        sequenceNumber = idx + 1,
                        usedNames = usedNames,
                    )
                    zos.putNextEntry(ZipEntry(fileName))
                    zos.write(pngBytes)
                    zos.closeEntry()
                    writtenNames.add(fileName)
                } else {
                    skippedCount++
                }
                onProgress(idx + 1, validEntries.size)
            }
        }

        if (writtenNames.isEmpty()) {
            return Result.failure(
                IllegalStateException("Seluruh item gagal dibuat menjadi file PNG.")
            )
        }

        return Result.success(
            BatchZipResult(
                zipFileName = defaultZipFileName(epochMs),
                zipBytes = zipOutBuffer.toByteArray(),
                includedCount = writtenNames.size,
                skippedCount = skippedCount,
                entryFileNames = writtenNames,
            )
        )
    }
}
