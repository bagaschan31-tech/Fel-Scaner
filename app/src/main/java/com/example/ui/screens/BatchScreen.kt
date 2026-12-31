package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BatchEntry
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.model.ToastTone
import com.example.service.batch.BatchProcessor
import com.example.service.export.LocalFileExportService
import com.example.service.generator.BarcodeGenerationResult
import com.example.service.generator.BarcodeGeneratorService
import com.example.service.generator.QrErrorCorrection
import com.example.ui.components.ColorPresetRow
import com.example.ui.components.FelScanEmptyState
import com.example.ui.components.FormatSegmentedSelector
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.batch.BatchEditEntryDialog
import com.example.ui.components.batch.BatchItemPreviewDialog
import com.example.ui.components.batch.CsvImportPreviewDialog
import com.example.ui.components.batch.TxtImportPreviewDialog
import com.example.ui.components.subtlePressScale
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGlassTokens
import com.example.viewmodel.BatchUiState
import kotlinx.coroutines.launch

@Composable
fun BatchScreen(
    state: BatchUiState,
    onSelectFormat: (DetectedBarcodeFormat) -> Unit,
    onInputChange: (String) -> Unit,
    onAddLines: () -> Unit,
    onAddImportedLines: (List<String>) -> Unit,
    onAddSingleManual: (String) -> Unit,
    onEditEntry: (id: String, newPayload: String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onRequestClearAll: () -> Unit,
    onSelectResolution: (Int) -> Unit,
    onSelectMargin: (Int) -> Unit,
    onSelectCodeColor: (Int) -> Unit,
    onSelectBackgroundColor: (Int) -> Unit,
    onSelectErrorCorrection: (QrErrorCorrection) -> Unit,
    onGenerateBatch: () -> Unit,
    onDownloadSinglePng: (BatchEntry) -> Unit,
    onDownloadZip: () -> Unit,
    onShareZip: () -> Unit,
    onShowToast: (String, ToastTone) -> Unit,
    contentPadding: PaddingValues,
    onOpenBatchScanner: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val glass = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    var showManualAddDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<BatchEntry?>(null) }
    var previewDialogEntry by remember { mutableStateOf<Pair<BatchEntry, Bitmap?>?>(null) }
    var txtImportPending by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var csvImportPending by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showAppearanceSettings by remember { mutableStateOf(false) }

    val selectedGroup = state.config.format.codeFormat
    val groupFormats = remember(selectedGroup) {
        BarcodeGeneratorService.generatableFormats.filter { it.codeFormat == selectedGroup }
    }

    val txtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) {
            onShowToast("Impor TXT dibatalkan", ToastTone.INFO)
            return@rememberLauncherForActivityResult
        }
        val fileName = resolveFileName(context, uri) ?: "data.txt"
        coroutineScope.launch {
            LocalFileExportService.readTextFromUri(context, uri).fold(
                onSuccess = { text ->
                    val lines = BatchProcessor.parseTxtLines(text)
                    if (lines.isEmpty()) {
                        onShowToast("File TXT kosong", ToastTone.WARNING)
                    } else {
                        txtImportPending = fileName to lines
                    }
                },
                onFailure = {
                    onShowToast("Gagal membaca file TXT", ToastTone.WARNING)
                },
            )
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) {
            onShowToast("Impor CSV dibatalkan", ToastTone.INFO)
            return@rememberLauncherForActivityResult
        }
        val fileName = resolveFileName(context, uri) ?: "data.csv"
        coroutineScope.launch {
            LocalFileExportService.readTextFromUri(context, uri).fold(
                onSuccess = { text ->
                    if (text.isBlank()) {
                        onShowToast("File CSV kosong", ToastTone.WARNING)
                    } else {
                        csvImportPending = fileName to text
                    }
                },
                onFailure = {
                    onShowToast("Gagal membaca file CSV", ToastTone.WARNING)
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Batch Generator",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Buat kode massal dari teks, tabel manual, atau impor TXT & CSV lalu ekspor PNG atau ZIP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onOpenBatchScanner != null) {
                    TextButton(
                        onClick = onOpenBatchScanner,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("batch_gen_to_batch_scanner_button"),
                    ) {
                        Text("Batch Scan")
                    }
                }
            }

            // 1. Input & Import Card
            LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
                FormatSegmentedSelector(
                    selectedFormat = selectedGroup,
                    onSelectFormat = { group ->
                        val defaultFormat = if (group == CodeFormat.QR_CODE) {
                            DetectedBarcodeFormat.QR_CODE
                        } else {
                            DetectedBarcodeFormat.CODE_128
                        }
                        if (state.config.format.codeFormat != group) {
                            onSelectFormat(defaultFormat)
                        }
                    },
                    testTagPrefix = "batch_group",
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(groupFormats) { format ->
                        FilterChip(
                            selected = state.config.format == format,
                            onClick = { onSelectFormat(format) },
                            label = { Text(format.displayName) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("batch_format_${format.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.multilineInput,
                    onValueChange = onInputChange,
                    label = { Text("Input Multi-Baris (1 data per baris)") },
                    placeholder = {
                        Text("8993137013789\n4000006711\nLM04A")
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = glass.inputFill,
                        unfocusedContainerColor = glass.inputFill,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_multiline_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddLines()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_add_data_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Tambah Baris", modifier = Modifier.padding(start = 6.dp))
                    }

                    OutlinedButton(
                        onClick = { showManualAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_add_manual_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Input Manual", modifier = Modifier.padding(start = 6.dp))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { txtLauncher.launch(arrayOf("text/plain", "text/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_upload_txt_button"),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Import TXT", modifier = Modifier.padding(start = 6.dp))
                    }

                    OutlinedButton(
                        onClick = {
                            csvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_upload_csv_button"),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Import CSV", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }

            // 2. Expandable Advanced Settings Panel
            LiquidGlassCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showAppearanceSettings = !showAppearanceSettings }
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                        Column {
                            Text("Pengaturan Lanjutan", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${state.config.resolutionPx}px PNG • Margin ${state.config.marginModules}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showAppearanceSettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showAppearanceSettings) "Tutup" else "Buka",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = showAppearanceSettings) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Resolusi PNG", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BarcodeGeneratorService.resolutionOptions) { res ->
                                FilterChip(
                                    selected = state.config.resolutionPx == res,
                                    onClick = { onSelectResolution(res) },
                                    label = { Text("${res}px") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }

                        Text("Margin Quiet Zone", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BarcodeGeneratorService.marginOptions) { m ->
                                FilterChip(
                                    selected = state.config.marginModules == m,
                                    onClick = { onSelectMargin(m) },
                                    label = { Text("$m modul") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }

                        if (state.config.format == DetectedBarcodeFormat.QR_CODE) {
                            Text("Koreksi Error QR", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(QrErrorCorrection.entries) { lvl ->
                                    FilterChip(
                                        selected = state.config.qrErrorCorrection == lvl,
                                        onClick = { onSelectErrorCorrection(lvl) },
                                        label = { Text(lvl.label) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        Text("Warna Kode", style = MaterialTheme.typography.labelMedium)
                        ColorPresetRow(
                            selectedColorArgb = state.config.codeColorArgb,
                            onSelectColor = onSelectCodeColor,
                            presets = BarcodeGeneratorService.codeColorPresets,
                        )

                        Text("Warna Background", style = MaterialTheme.typography.labelMedium)
                        ColorPresetRow(
                            selectedColorArgb = state.config.backgroundColorArgb,
                            onSelectColor = onSelectBackgroundColor,
                            presets = BarcodeGeneratorService.backgroundColorPresets,
                        )
                    }
                }
            }

            // 3. Batch Data Table & Export Actions
            LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Daftar Data Batch", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(label = "${state.totalCount} Item", highlight = true)
                            if (state.hasProcessed) {
                                StatusBadge(label = "Valid: ${state.successCount}")
                                if (state.failedCount > 0) {
                                    StatusBadge(label = "Gagal: ${state.failedCount}")
                                }
                            }
                        }
                    }

                    if (state.stagedItems.isNotEmpty()) {
                        TextButton(
                            onClick = onRequestClearAll,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("batch_clear_all_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Kosongkan", modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (state.stagedItems.isEmpty()) {
                    FelScanEmptyState(
                        icon = Icons.Rounded.Layers,
                        title = "Belum Ada Data Batch",
                        description = "Tambahkan beberapa baris teks, input manual, atau unggah file TXT/CSV.",
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.inputFill)
                            .border(1.dp, glass.dividerColor, RoundedCornerShape(14.dp))
                            .testTag("batch_items_list"),
                    ) {
                        state.stagedItems.forEachIndexed { index, entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${index + 1}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = entry.payload,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (entry.isValid == true) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Valid",
                                            tint = EmeraldAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else if (entry.isValid == false) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = "Tidak valid",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (entry.outputFileName != null) {
                                    Text(
                                        text = entry.outputFileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                if (entry.errorReason != null) {
                                    Text(
                                        text = entry.errorReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    if (entry.isValid == true) {
                                        IconButton(
                                            onClick = {
                                                val itemConfig = state.config.copy(
                                                    format = entry.format,
                                                    resolutionPx = 512,
                                                )
                                                val previewBmp = when (
                                                    val res = BarcodeGeneratorService.generateBitmap(entry.payload, itemConfig)
                                                ) {
                                                    is BarcodeGenerationResult.Success -> res.bitmap
                                                    is BarcodeGenerationResult.Failure -> null
                                                }
                                                previewDialogEntry = entry to previewBmp
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Visibility,
                                                contentDescription = "Preview kode",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { onDownloadSinglePng(entry) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = "Download PNG",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(onClick = { editingEntry = entry }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit data",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { onRemoveItem(entry.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus item",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            if (index < state.stagedItems.lastIndex) {
                                HorizontalDivider(
                                    color = glass.dividerColor,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (state.isZipInProgress) {
                    Text(
                        text = "Menyusun arsip ZIP... ${(state.zipProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { state.zipProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                val genBatchInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onGenerateBatch()
                    },
                    enabled = state.stagedItems.isNotEmpty() && !state.isZipInProgress,
                    interactionSource = genBatchInteraction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .subtlePressScale(genBatchInteraction)
                        .testTag("batch_generate_button"),
                ) {
                    Icon(Icons.Rounded.DynamicFeed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (state.hasProcessed) "Validasi & Generate Ulang" else "Generate Semua (${state.stagedItems.size})",
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDownloadZip,
                        enabled = state.successCount > 0 && !state.isZipInProgress,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_download_zip_button"),
                    ) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Download ZIP", modifier = Modifier.padding(start = 6.dp))
                    }

                    OutlinedButton(
                        onClick = onShareZip,
                        enabled = state.successCount > 0 && !state.isZipInProgress,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_share_zip_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Bagikan ZIP", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
    }

    if (showManualAddDialog) {
        BatchEditEntryDialog(
            initialPayload = "",
            isNew = true,
            format = state.config.format,
            onConfirm = onAddSingleManual,
            onDismiss = { showManualAddDialog = false },
        )
    }

    editingEntry?.let { entry ->
        BatchEditEntryDialog(
            initialPayload = entry.payload,
            isNew = false,
            format = entry.format,
            onConfirm = { updated -> onEditEntry(entry.id, updated) },
            onDismiss = { editingEntry = null },
        )
    }

    txtImportPending?.let { (fileName, lines) ->
        TxtImportPreviewDialog(
            fileName = fileName,
            lines = lines,
            onConfirmImport = onAddImportedLines,
            onDismiss = { txtImportPending = null },
        )
    }

    csvImportPending?.let { (fileName, rawCsv) ->
        CsvImportPreviewDialog(
            fileName = fileName,
            rawCsvText = rawCsv,
            onConfirmImport = onAddImportedLines,
            onDismiss = { csvImportPending = null },
        )
    }

    previewDialogEntry?.let { (entry, bmp) ->
        BatchItemPreviewDialog(
            entry = entry,
            bitmap = bmp,
            onDownloadSingle = { onDownloadSinglePng(entry) },
            onDismiss = {
                bmp?.recycle()
                previewDialogEntry = null
            },
        )
    }
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
        }
    }.getOrNull()
}
