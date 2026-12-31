package com.example.ui.components.scanner

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.BatchDetectedItem
import com.example.model.BatchDuplicatePolicy
import com.example.model.BatchExportFormat
import com.example.model.BatchProcessingStatus
import com.example.model.BatchScanEntryMode
import com.example.model.BatchScannerSessionState
import com.example.model.SelectedBatchImage
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberGlassWarning
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGlassTokens

@Composable
fun BatchCameraLivePanel(
    session: BatchScannerSessionState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onToggleDuplicatePolicy: () -> Unit,
    onInspectItem: (BatchDetectedItem) -> Unit,
    onOpenResults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    val isPaused = session.status == BatchProcessingStatus.CAMERA_PAUSED
    val panelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.cardSpecularTop, glass.cardSpecularBottom),
    )
    val activeBoxCount = session.liveOverlayBoxes.size

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = panelShape,
                ambientColor = glass.shadowColor,
                spotColor = glass.shadowColor,
            )
            .clip(panelShape)
            .background(glass.cardFillElevated.copy(alpha = 0.94f))
            .border(width = 1.dp, brush = borderBrush, shape = panelShape)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("batch_camera_live_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isPaused) {
                        AmberGlassWarning.copy(alpha = 0.18f)
                    } else {
                        EmeraldAccent.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isPaused) AmberGlassWarning else EmeraldAccent,
                    ),
                ) {
                    Text(
                        text = if (isPaused) "Dijeda" else "Multi-Kode",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPaused) AmberGlassWarning else EmeraldAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                StatusBadge(
                    label = "${session.totalCount} total",
                    highlight = session.totalCount > 0,
                    modifier = Modifier.testTag("batch_camera_total_badge"),
                )
                if (activeBoxCount > 0) {
                    StatusBadge(
                        label = "$activeBoxCount di layar",
                        modifier = Modifier.testTag("batch_camera_frame_count_badge"),
                    )
                }
            }

            Surface(
                onClick = onToggleDuplicatePolicy,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("batch_camera_policy_toggle"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = session.duplicatePolicy.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        val guidance = when {
            isPaused -> "Kamera batch dijeda. Tekan Lanjut untuk menambah atau Selesai untuk kelola hasil."
            activeBoxCount > 1 -> "$activeBoxCount kode terdeteksi bersamaan dalam frame."
            session.items.isEmpty() -> "Arahkan kamera ke beberapa QR atau Barcode sekaligus dalam satu tampilan."
            else -> "Terakhir: #${session.items.last().sequenceNumber} ${session.items.last().format.displayName}"
        }
        Text(
            text = guidance,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (session.items.isNotEmpty()) {
            val recent = session.items.takeLast(3).reversed()
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(recent, key = { it.id }) { item ->
                    Surface(
                        onClick = { onInspectItem(item) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 120.dp, max = 210.dp)
                            .testTag("batch_camera_preview_chip_${item.sequenceNumber}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "#${item.sequenceNumber} • ${item.format.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = item.rawValue,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = if (isPaused) onResume else onPause,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("batch_camera_pause_resume_button"),
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isPaused) "Lanjut" else "Jeda")
            }

            if (session.items.isNotEmpty()) {
                OutlinedButton(
                    onClick = onOpenResults,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("batch_camera_results_button"),
                ) {
                    Text("Hasil (${session.totalCount})")
                }
            }

            Button(
                onClick = onFinish,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("batch_camera_finish_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Selesai")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchScannerEntrySheet(
    duplicatePolicy: BatchDuplicatePolicy,
    onSelectPolicy: (BatchDuplicatePolicy) -> Unit,
    onSelectEntryMode: (BatchScanEntryMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = glass.cardFillElevated.copy(alpha = 0.98f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("batch_scanner_entry_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Batch Scanner Multi-Kode",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Pindai banyak QR & Barcode sekaligus dari kamera atau gambar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("batch_entry_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup Batch Scanner",
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Penanganan Duplikat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BatchDuplicatePolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = duplicatePolicy == policy,
                            onClick = { onSelectPolicy(policy) },
                            label = { Text(policy.label) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("batch_entry_policy_${policy.name.lowercase()}"),
                        )
                    }
                }
            }

            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                contentPadding = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelectEntryMode(BatchScanEntryMode.CAMERA) }
                    .testTag("batch_entry_camera_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Kamera Batch (Real-Time)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Deteksi multi-QR & barcode sekaligus dalam satu frame dengan penanda kotak live.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                contentPadding = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelectEntryMode(BatchScanEntryMode.IMAGE) }
                    .testTag("batch_entry_image_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Collections,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Gambar Batch (1 atau Banyak Foto)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Pilih satu gambar berisi banyak kode atau beberapa foto sekaligus secara aman.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
fun BatchImageScannerScreen(
    session: BatchScannerSessionState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSwitchToCameraBatch: () -> Unit,
    onPickSingleImage: () -> Unit,
    onPickMultipleImages: () -> Unit,
    onRemoveSelectedImage: (String) -> Unit,
    onClearSelectedImages: () -> Unit,
    onSelectPolicy: (BatchDuplicatePolicy) -> Unit,
    onStartProcessing: () -> Unit,
    onCancelProcessing: () -> Unit,
    onOpenResults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isProcessing = session.status == BatchProcessingStatus.PROCESSING_IMAGES

    BackHandler {
        if (isProcessing) {
            onCancelProcessing()
        } else {
            onBack()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("batch_image_scanner_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = !isProcessing,
                    modifier = Modifier.testTag("batch_image_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gambar Batch Scanner",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Deteksi multi-QR & barcode dari foto galeri",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onSwitchToCameraBatch,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("batch_switch_to_camera_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kamera")
                }
            }

            // Pickers Card
            LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pilih Gambar",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Mendukung 1 gambar dengan banyak QR/Barcode atau hingga 25 gambar dalam satu batch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onPickMultipleImages,
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("batch_pick_multiple_images_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Multi Gambar")
                        }

                        OutlinedButton(
                            onClick = onPickSingleImage,
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("batch_pick_single_image_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("1 Gambar")
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Kebijakan Duplikat",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BatchDuplicatePolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = session.duplicatePolicy == policy,
                                onClick = { if (!isProcessing) onSelectPolicy(policy) },
                                enabled = !isProcessing,
                                label = { Text(policy.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_policy_${policy.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Selected images preview list
            LiquidGlassCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Antrean Gambar",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            StatusBadge(
                                label = "${session.selectedImages.size} foto",
                                highlight = session.selectedImages.isNotEmpty(),
                                modifier = Modifier.testTag("batch_selected_images_count"),
                            )
                        }

                        if (session.selectedImages.isNotEmpty() && !isProcessing) {
                            TextButton(
                                onClick = onClearSelectedImages,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_clear_selected_images_button"),
                            ) {
                                Text("Kosongkan")
                            }
                        }
                    }

                    if (session.selectedImages.isEmpty()) {
                        Text(
                            text = "Belum ada gambar dipilih. Pilih satu atau beberapa foto dari galeri perangkat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("batch_selected_images_strip"),
                        ) {
                            items(session.selectedImages, key = { it.id }) { img ->
                                SelectedBatchImageCard(
                                    image = img,
                                    canRemove = !isProcessing,
                                    onRemove = { onRemoveSelectedImage(img.id) },
                                )
                            }
                        }
                    }
                }
            }

            // Processing Progress Card
            AnimatedVisibility(
                visible = isProcessing || session.status == BatchProcessingStatus.CANCELLED,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val currentStep = (session.processedImagesCount + if (isProcessing) 1 else 0)
                            .coerceAtMost(session.totalImagesToProcess)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isProcessing) {
                                    "Memindai gambar $currentStep dari ${session.totalImagesToProcess}"
                                } else {
                                    "Pemindaian Dibatalkan"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isProcessing) MaterialTheme.colorScheme.primary else AmberGlassWarning,
                            )
                            StatusBadge(label = "${session.totalCount} kode")
                        }

                        if (!session.currentProcessingImageName.isNullOrBlank()) {
                            Text(
                                text = session.currentProcessingImageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { session.processingProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )

                        if (isProcessing) {
                            OutlinedButton(
                                onClick = onCancelProcessing,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_cancel_processing_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Batalkan Pemindaian")
                            }
                        }
                    }
                }
            }

            // Primary Process CTA
            Button(
                onClick = onStartProcessing,
                enabled = session.selectedImages.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("batch_start_image_process_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) {
                        "Sedang Memindai..."
                    } else {
                        "Mulai Pindai (${session.selectedImages.size} Gambar)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            if (session.items.isNotEmpty() || session.status == BatchProcessingStatus.COMPLETED) {
                FilledTonalButton(
                    onClick = onOpenResults,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("batch_open_results_button"),
                ) {
                    Text("Lihat Hasil Batch (${session.totalCount} kode)")
                }
            }
        }
    }
}

@Composable
private fun SelectedBatchImageCard(
    image: SelectedBatchImage,
    canRemove: Boolean,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .width(116.dp)
            .testTag("batch_selected_image_${image.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                AsyncImage(
                    model = image.uri,
                    contentDescription = image.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("batch_remove_image_${image.id}"),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus gambar ${image.displayName}",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(16.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = image.displayName,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchResultsModalSheet(
    session: BatchScannerSessionState,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onToggleExpand: (String) -> Unit,
    onDeleteSelected: () -> Unit,
    onRemoveDuplicates: () -> Unit,
    onCopySingle: (BatchDetectedItem) -> Unit,
    onCopySelectedOrAll: () -> Unit,
    onInspectItem: (BatchDetectedItem) -> Unit,
    onSaveToHistory: () -> Unit,
    onExportFormat: (BatchExportFormat, useSafPicker: Boolean) -> Unit,
    onShareFormat: (BatchExportFormat) -> Unit,
    onStartNewScan: () -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasItems = session.items.isNotEmpty()
    val allSelected = hasItems && session.selectedIds.size == session.items.size
    var useSafPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = glass.cardFillElevated.copy(alpha = 0.98f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .testTag("batch_results_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hasil Batch Scanner",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${session.entryMode?.label ?: "Batch"} • ID ${session.batchId ?: "-"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("batch_results_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup hasil batch",
                    )
                }
            }

            // Summary Stats Card
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                contentPadding = 14.dp,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        BatchStatCell(
                            label = "Total Kode",
                            value = "${session.totalCount}",
                            modifier = Modifier.testTag("batch_stat_total"),
                        )
                        BatchStatCell(
                            label = "QR Code",
                            value = "${session.qrCount}",
                            modifier = Modifier.testTag("batch_stat_qr"),
                        )
                        BatchStatCell(
                            label = "Barcode",
                            value = "${session.barcodeCount}",
                            modifier = Modifier.testTag("batch_stat_barcode"),
                        )
                    }
                    HorizontalDivider(color = glass.dividerColor)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        BatchStatCell(
                            label = "Gambar",
                            value = "${session.processedImagesCount}",
                            modifier = Modifier.testTag("batch_stat_images"),
                        )
                        BatchStatCell(
                            label = "Duplikat Dihapus",
                            value = "${session.duplicatesRemovedCount}",
                            modifier = Modifier.testTag("batch_stat_duplicates"),
                        )
                        BatchStatCell(
                            label = "Gagal",
                            value = "${session.failedImagesCount}",
                            modifier = Modifier.testTag("batch_stat_failed"),
                        )
                    }
                }
            }

            if (session.failedImageNames.isNotEmpty()) {
                LiquidGlassCard(contentPadding = 12.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AmberGlassWarning,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "${session.failedImageNames.size} gambar tanpa kode/gagal dibaca: ${session.failedImageNames.take(3).joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (hasItems) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item {
                        FilterChip(
                            selected = allSelected,
                            onClick = if (allSelected) onDeselectAll else onSelectAll,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.CheckBox,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = {
                                Text(if (allSelected) "Batal Pilih" else "Pilih Semua (${session.totalCount})")
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("batch_results_select_all"),
                        )
                    }

                    item {
                        OutlinedButton(
                            onClick = onRemoveDuplicates,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("batch_results_deduplicate"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus Duplikat")
                        }
                    }

                    if (session.selectedIds.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = onDeleteSelected,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_results_delete_selected"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hapus (${session.selectedIds.size})")
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 280.dp)
                        .testTag("batch_results_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = session.items,
                        key = { it.id },
                    ) { item ->
                        val isSelected = item.id in session.selectedIds
                        val isExpanded = item.id in session.expandedIds
                        val isLongText = item.rawValue.length > 72 || item.rawValue.contains('\n')
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInspectItem(item) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleSelection(item.id) },
                                    modifier = Modifier.testTag("batch_result_checkbox_${item.sequenceNumber}"),
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = 6.dp, bottom = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        StatusBadge(
                                            label = "#${item.sequenceNumber} • ${item.format.displayName}",
                                            highlight = true,
                                        )
                                        val sourceText = item.sourceImageName ?: item.sourceType.label
                                        StatusBadge(label = sourceText)
                                    }

                                    Text(
                                        text = item.rawValue,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                        ),
                                        maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "${item.formattedTime} • ${item.parsingSummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isLongText) {
                                            TextButton(
                                                onClick = { onToggleExpand(item.id) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("batch_result_expand_${item.sequenceNumber}"),
                                            ) {
                                                Text(if (isExpanded) "Ringkas" else "Detail")
                                            }
                                        }
                                    }
                                }

                                Column {
                                    IconButton(
                                        onClick = { onCopySingle(item) },
                                        modifier = Modifier.testTag("batch_result_copy_${item.sequenceNumber}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Salin #${item.sequenceNumber}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onInspectItem(item) },
                                        modifier = Modifier.testTag("batch_result_inspect_${item.sequenceNumber}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Visibility,
                                            contentDescription = "SmartParser #${item.sequenceNumber}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Copy & Save History
                val targetLabelCount = if (session.selectedIds.isNotEmpty()) {
                    session.selectedIds.size
                } else {
                    session.totalCount
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCopySelectedOrAll,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_results_copy_all"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin ($targetLabelCount)")
                    }

                    FilledTonalButton(
                        onClick = onSaveToHistory,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("batch_results_save_history"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan Riwayat")
                    }
                }

                // Export Destination + Format Row
                LiquidGlassCard(contentPadding = 12.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ekspor & Bagikan Hasil ($targetLabelCount item)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = !useSafPicker,
                                onClick = { useSafPicker = false },
                                label = { Text("Folder Downloads") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_export_dest_downloads"),
                            )
                            FilterChip(
                                selected = useSafPicker,
                                onClick = { useSafPicker = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Pilih Lokasi") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_export_dest_saf"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onExportFormat(BatchExportFormat.TXT, useSafPicker) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_export_txt_button"),
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("TXT")
                            }
                            OutlinedButton(
                                onClick = { onExportFormat(BatchExportFormat.CSV, useSafPicker) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_export_csv_button"),
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("CSV")
                            }
                            OutlinedButton(
                                onClick = { onExportFormat(BatchExportFormat.JSON, useSafPicker) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_export_json_button"),
                            ) {
                                Icon(Icons.Rounded.DataObject, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("JSON")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BatchExportFormat.entries.forEach { format ->
                                OutlinedButton(
                                    onClick = { onShareFormat(format) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("batch_share_${format.name.lowercase()}_button"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(format.label)
                                }
                            }
                        }
                    }
                }
            } else {
                LiquidGlassCard(contentPadding = 16.dp) {
                    Text(
                        text = "Belum ada QR atau barcode yang terbaca pada sesi batch ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("batch_results_dismiss_button"),
                ) {
                    Text("Tutup")
                }

                Button(
                    onClick = onStartNewScan,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("batch_results_new_scan_button"),
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Baru")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun BatchStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
