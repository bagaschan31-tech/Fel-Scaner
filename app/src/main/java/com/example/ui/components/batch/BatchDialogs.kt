package com.example.ui.components.batch

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BatchEntry
import com.example.model.DetectedBarcodeFormat
import com.example.service.batch.BatchProcessor
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGlassTokens

@Composable
fun BatchEditEntryDialog(
    initialPayload: String,
    isNew: Boolean,
    format: DetectedBarcodeFormat,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(initialPayload) { mutableStateOf(initialPayload) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(if (isNew) "Tambah Data Manual" else "Edit Data Batch")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(label = format.displayName, highlight = true)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Isi Data (String Utuh)") },
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_edit_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        onConfirm(text)
                        onDismiss()
                    }
                },
                enabled = text.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (isNew) "Tambah" else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun TxtImportPreviewDialog(
    fileName: String,
    lines: List<String>,
    onConfirmImport: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalGlassTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = { Text("Pratinjau Impor TXT") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "$fileName • ${lines.size} baris terbaca",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.inputFill)
                        .padding(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        lines.take(8).forEachIndexed { idx, line ->
                            Text(
                                text = "${idx + 1}. $line",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (lines.size > 8) {
                            Text(
                                text = "...dan ${lines.size - 8} baris lainnya",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmImport(lines)
                    onDismiss()
                },
                enabled = lines.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Impor (${lines.size})")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun CsvImportPreviewDialog(
    fileName: String,
    rawCsvText: String,
    onConfirmImport: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalGlassTokens.current
    val delimiterOptions = listOf(
        "Koma (,)" to ',',
        "Titik Koma (;)" to ';',
        "Tab" to '\t',
        "Pipe (|)" to '|',
    )
    var selectedDelimiter by remember { mutableStateOf(',') }
    var selectedColumn by remember { mutableIntStateOf(0) }
    var skipHeader by remember { mutableStateOf(false) }

    val preview = remember(rawCsvText, selectedDelimiter, selectedColumn, skipHeader) {
        BatchProcessor.parseCsvPreview(
            rawText = rawCsvText,
            delimiter = selectedDelimiter,
            columnIndex = selectedColumn,
            skipHeader = skipHeader,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = { Text("Pratinjau Impor CSV") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "$fileName • ${preview.rows.size} baris",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text("Pemisah Kolom:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(delimiterOptions) { (label, char) ->
                        FilterChip(
                            selected = selectedDelimiter == char,
                            onClick = {
                                selectedDelimiter = char
                                selectedColumn = 0
                            },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }

                if (preview.maxColumns > 1) {
                    Text("Pilih Kolom Data:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((0 until preview.maxColumns).toList()) { col ->
                            FilterChip(
                                selected = selectedColumn == col,
                                onClick = { selectedColumn = col },
                                label = { Text("Kolom ${col + 1}") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { skipHeader = !skipHeader },
                ) {
                    Checkbox(
                        checked = skipHeader,
                        onCheckedChange = { skipHeader = it },
                    )
                    Text(
                        text = "Lewati baris pertama (Header)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                if (preview.error != null) {
                    Text(
                        text = preview.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.inputFill)
                            .padding(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            preview.extractedValues.take(6).forEachIndexed { idx, value ->
                                Text(
                                    text = "${idx + 1}. $value",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (preview.extractedValues.size > 6) {
                                Text(
                                    text = "...dan ${preview.extractedValues.size - 6} data lainnya",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmImport(preview.extractedValues)
                    onDismiss()
                },
                enabled = preview.extractedValues.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Impor (${preview.extractedValues.size})")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun BatchItemPreviewDialog(
    entry: BatchEntry,
    bitmap: Bitmap?,
    onDownloadSingle: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = { Text(entry.outputFileName ?: entry.format.displayName) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Preview ${entry.payload}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                RoundedCornerShape(16.dp),
                            ),
                    )
                }
                Text(
                    text = entry.payload,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDownloadSingle()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Download PNG")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Tutup")
            }
        },
    )
}
